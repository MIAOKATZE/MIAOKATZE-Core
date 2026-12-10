// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.runtime;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import com.miaokatze.miaokatzecore.api.io.AtomicFilePublisher;

/**
 * Composable report/receipt writer with bounded tick-based retries and optional single-thread async publishing.
 * <p>
 * Defaults to {@link AtomicFilePublisher#publish(Path, byte[])}, a 5-tick retry interval, and a 200-tick retry
 * ceiling (yielding {@code 1 + maxRetryTicks / retryIntervalTicks} total attempts per failing target).
 * Guarantees per-target idempotency (already-published targets are never overwritten on retry) and emits at most
 * one best-effort {@code ERROR} receipt on exhaustion or fatal error without recursion.
 */
public final class ReportRetryWriter {

    public static final int DEFAULT_RETRY_INTERVAL_TICKS = 5;
    public static final int DEFAULT_MAX_RETRY_TICKS = 200;

    /** Injectable file publisher seam (defaults to {@link AtomicFilePublisher#publish(Path, byte[])}). */
    @FunctionalInterface
    public interface FilePublisher {

        void publish(Path target, byte[] bytes) throws IOException;
    }

    public static final FilePublisher DEFAULT_PUBLISHER = new FilePublisher() {

        @Override
        public void publish(Path target, byte[] bytes) throws IOException {
            Path normalized = target.toAbsolutePath()
                .normalize();
            Path parent = normalized.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            AtomicFilePublisher.publish(normalized, bytes);
        }
    };

    private final FilePublisher publisher;
    private final int retryIntervalTicks;
    private final int maxRetryTicks;

    private final List<RetryJob> pendingJobs = new ArrayList<RetryJob>();
    private final AtomicInteger completedJobs = new AtomicInteger(0);
    private final AtomicInteger failedJobs = new AtomicInteger(0);
    private final AtomicInteger errorReceiptAttempts = new AtomicInteger(0);

    private ExecutorService asyncExecutor;

    public ReportRetryWriter() {
        this(DEFAULT_PUBLISHER, DEFAULT_RETRY_INTERVAL_TICKS, DEFAULT_MAX_RETRY_TICKS);
    }

    public ReportRetryWriter(FilePublisher publisher) {
        this(publisher, DEFAULT_RETRY_INTERVAL_TICKS, DEFAULT_MAX_RETRY_TICKS);
    }

    public ReportRetryWriter(FilePublisher publisher, int retryIntervalTicks, int maxRetryTicks) {
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        if (retryIntervalTicks < 1) {
            throw new IllegalArgumentException("retryIntervalTicks must be >= 1: " + retryIntervalTicks);
        }
        if (maxRetryTicks < 0) {
            throw new IllegalArgumentException("maxRetryTicks must be >= 0: " + maxRetryTicks);
        }
        this.retryIntervalTicks = retryIntervalTicks;
        this.maxRetryTicks = maxRetryTicks;
    }

    public int retryIntervalTicks() {
        return retryIntervalTicks;
    }

    public int maxRetryTicks() {
        return maxRetryTicks;
    }

    /** Exact maximum number of publish attempts per job: {@code 1 + maxRetryTicks / retryIntervalTicks}. */
    public int maxAttempts() {
        return 1 + (maxRetryTicks / retryIntervalTicks);
    }

    public synchronized int pendingJobCount() {
        return pendingJobs.size();
    }

    public int completedJobCount() {
        return completedJobs.get();
    }

    public int failedJobCount() {
        return failedJobs.get();
    }

    public int errorReceiptAttemptCount() {
        return errorReceiptAttempts.get();
    }

    /** Enqueues a single target for immediate attempt + bounded tick-based retries. */
    public synchronized boolean enqueue(Path target, byte[] bytes) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(bytes, "bytes");
        return enqueue(Collections.singletonMap(target, bytes), null, null);
    }

    /** Enqueues a batch of targets for immediate attempt + bounded tick-based retries. */
    public synchronized boolean enqueue(Map<Path, byte[]> targets) {
        return enqueue(targets, null, null);
    }

    /**
     * Enqueues a batch of targets with an optional best-effort {@code ERROR} receipt path and payload builder.
     * Performs attempt #1 immediately (at elapsed tick 0). Returns {@code true} if all targets succeeded
     * immediately, or {@code false} if retries are queued or the job already terminated in failure.
     */
    public synchronized boolean enqueue(Map<Path, byte[]> targets, Path errorReceiptPath,
        Function<String, byte[]> errorPayloadBuilder) {
        Objects.requireNonNull(targets, "targets");
        Map<Path, byte[]> copy = defensiveCopyTargets(targets);
        if (copy.isEmpty()) {
            completedJobs.incrementAndGet();
            return true;
        }
        RetryJob job = new RetryJob(copy, errorReceiptPath, errorPayloadBuilder);
        AttemptOutcome outcome = executeAttempt(job);
        if (outcome == AttemptOutcome.SUCCEEDED) {
            completedJobs.incrementAndGet();
            return true;
        }
        if (outcome == AttemptOutcome.FATAL || job.elapsedTicks + retryIntervalTicks > maxRetryTicks) {
            failedJobs.incrementAndGet();
            emitErrorReceiptBestEffort(job);
            return false;
        }
        job.nextAttemptTick = retryIntervalTicks;
        pendingJobs.add(job);
        return false;
    }

    /**
     * Advances synchronous tick-based retries by one server tick.
     *
     * @return number of jobs still pending after this tick.
     */
    public synchronized int tick() {
        if (pendingJobs.isEmpty()) return 0;
        Iterator<RetryJob> it = pendingJobs.iterator();
        while (it.hasNext()) {
            RetryJob job = it.next();
            job.elapsedTicks++;
            if (job.elapsedTicks < job.nextAttemptTick) {
                continue;
            }
            AttemptOutcome outcome = executeAttempt(job);
            if (outcome == AttemptOutcome.SUCCEEDED) {
                it.remove();
                completedJobs.incrementAndGet();
            } else if (outcome == AttemptOutcome.FATAL || job.elapsedTicks + retryIntervalTicks > maxRetryTicks) {
                it.remove();
                failedJobs.incrementAndGet();
                emitErrorReceiptBestEffort(job);
            } else {
                job.nextAttemptTick = job.elapsedTicks + retryIntervalTicks;
            }
        }
        return pendingJobs.size();
    }

    /** Submits a batch of targets to the single-threaded async writer. */
    public Future<Boolean> submitAsync(Map<Path, byte[]> targets) {
        return submitAsync(targets, null, null);
    }

    /**
     * Submits a batch of targets to the single-threaded async writer with per-target idempotency and
     * single best-effort {@code ERROR} receipt emission on failure.
     */
    public Future<Boolean> submitAsync(Map<Path, byte[]> targets, final Path errorReceiptPath,
        final Function<String, byte[]> errorPayloadBuilder) {
        Objects.requireNonNull(targets, "targets");
        final Map<Path, byte[]> copy = defensiveCopyTargets(targets);
        ExecutorService executor = getOrCreateAsyncExecutor();
        return executor.submit(new Callable<Boolean>() {

            @Override
            public Boolean call() {
                if (copy.isEmpty()) {
                    completedJobs.incrementAndGet();
                    return Boolean.TRUE;
                }
                RetryJob job = new RetryJob(copy, errorReceiptPath, errorPayloadBuilder);
                int maxTries = maxAttempts();
                for (int attempt = 0; attempt < maxTries; attempt++) {
                    AttemptOutcome outcome = executeAttempt(job);
                    if (outcome == AttemptOutcome.SUCCEEDED) {
                        completedJobs.incrementAndGet();
                        return Boolean.TRUE;
                    }
                    if (outcome == AttemptOutcome.FATAL) {
                        break;
                    }
                }
                failedJobs.incrementAndGet();
                emitErrorReceiptBestEffort(job);
                return Boolean.FALSE;
            }
        });
    }

    /**
     * Gracefully shuts down the async single-thread executor (if started) and awaits termination.
     *
     * @return {@code true} if no executor was running or if it terminated cleanly within {@code awaitMillis}.
     */
    public boolean shutdown(long awaitMillis) {
        ExecutorService executor;
        synchronized (this) {
            executor = asyncExecutor;
            asyncExecutor = null;
        }
        if (executor == null) return true;
        executor.shutdown();
        try {
            long wait = Math.max(0L, awaitMillis);
            if (executor.awaitTermination(wait, TimeUnit.MILLISECONDS)) {
                return true;
            }
            executor.shutdownNow();
            return executor.awaitTermination(Math.min(wait, 1000L), TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            Thread.currentThread()
                .interrupt();
            return false;
        }
    }

    private synchronized ExecutorService getOrCreateAsyncExecutor() {
        if (asyncExecutor == null || asyncExecutor.isShutdown()) {
            asyncExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {

                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "miaotest-report-writer");
                    thread.setDaemon(true);
                    return thread;
                }
            });
        }
        return asyncExecutor;
    }

    private AttemptOutcome executeAttempt(RetryJob job) {
        job.attempts++;
        boolean hadRetryableError = false;
        for (Map.Entry<Path, byte[]> entry : job.targets.entrySet()) {
            Path path = entry.getKey();
            if (job.succeededTargets.contains(path)) {
                continue;
            }
            try {
                publisher.publish(path, entry.getValue());
                job.succeededTargets.add(path);
            } catch (IOException retryable) {
                hadRetryableError = true;
                job.lastError = formatError(retryable);
            } catch (RuntimeException fatal) {
                job.lastError = formatError(fatal);
                return AttemptOutcome.FATAL;
            }
        }
        return hadRetryableError ? AttemptOutcome.RETRYABLE_FAILURE : AttemptOutcome.SUCCEEDED;
    }

    /**
     * Emits at most one best-effort {@code ERROR} receipt directly through {@link #publisher}.
     * Never re-enqueues into {@link #pendingJobs}, guaranteeing zero recursion even if publishing the receipt fails.
     */
    private void emitErrorReceiptBestEffort(RetryJob job) {
        if (job.errorReceiptEmitted || job.errorReceiptPath == null) {
            return;
        }
        job.errorReceiptEmitted = true;
        errorReceiptAttempts.incrementAndGet();
        try {
            String reason = job.lastError == null ? "exhausted_retries" : job.lastError;
            byte[] payload;
            if (job.errorPayloadBuilder != null) {
                payload = job.errorPayloadBuilder.apply(reason);
            } else {
                payload = ("{\"status\":\"ERROR\",\"error\":\"" + sanitizeJson(reason) + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            }
            if (payload != null) {
                publisher.publish(job.errorReceiptPath, payload);
            }
        } catch (Throwable ignored) {
            // Strictly best-effort, never recurse or throw back into server tick loop
        }
    }

    private static Map<Path, byte[]> defensiveCopyTargets(Map<Path, byte[]> targets) {
        Map<Path, byte[]> copy = new LinkedHashMap<Path, byte[]>();
        for (Map.Entry<Path, byte[]> entry : targets.entrySet()) {
            Path key = Objects.requireNonNull(entry.getKey(), "target path");
            byte[] value = Objects.requireNonNull(entry.getValue(), "target bytes");
            copy.put(key, Arrays.copyOf(value, value.length));
        }
        return copy;
    }

    private static String formatError(Throwable failure) {
        if (failure == null) return "unknown";
        String msg = failure.getMessage();
        return failure.getClass()
            .getSimpleName() + (msg == null || msg.isEmpty() ? "" : ": " + msg);
    }

    private static String sanitizeJson(String value) {
        return value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\r", " ")
            .replace("\n", " ");
    }

    private enum AttemptOutcome {
        SUCCEEDED,
        RETRYABLE_FAILURE,
        FATAL
    }

    private static final class RetryJob {

        final Map<Path, byte[]> targets;
        final Set<Path> succeededTargets = new LinkedHashSet<Path>();
        final Path errorReceiptPath;
        final Function<String, byte[]> errorPayloadBuilder;
        int elapsedTicks;
        int nextAttemptTick;
        int attempts;
        String lastError;
        boolean errorReceiptEmitted;

        RetryJob(Map<Path, byte[]> targets, Path errorReceiptPath, Function<String, byte[]> errorPayloadBuilder) {
            this.targets = targets;
            this.errorReceiptPath = errorReceiptPath;
            this.errorPayloadBuilder = errorPayloadBuilder;
        }
    }
}
