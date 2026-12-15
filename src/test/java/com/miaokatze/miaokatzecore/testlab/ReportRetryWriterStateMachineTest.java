// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.state.Action;
import net.jqwik.api.state.ActionChain;
import net.jqwik.api.state.Transformer;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.testlab.runtime.ReportRetryWriter;

/**
 * Pure-JVM jqwik {@link ActionChain} state-machine & property tests for {@link ReportRetryWriter}.
 */
public final class ReportRetryWriterStateMachineTest {

    @Property(tries = 100)
    void exactRetryCadenceAndCeilingMatchFormula(@ForAll @IntRange(min = 1, max = 10) int intervalTicks,
        @ForAll @IntRange(min = 0, max = 60) int maxRetryTicks) {

        final List<Integer> attemptTicks = new ArrayList<Integer>();
        final int[] currentTick = new int[] { 0 };
        final Path target = Paths.get("out/report.json");
        final Path errorReceipt = Paths.get("out/error.json");
        final AtomicInteger errorCalls = new AtomicInteger(0);

        ReportRetryWriter.FilePublisher failingPublisher = new ReportRetryWriter.FilePublisher() {

            @Override
            public void publish(Path path, byte[] bytes) throws IOException {
                if (path.equals(errorReceipt)) {
                    errorCalls.incrementAndGet();
                    throw new IOException("error receipt also fails");
                }
                attemptTicks.add(Integer.valueOf(currentTick[0]));
                throw new IOException("transient disk lock");
            }
        };

        ReportRetryWriter writer = new ReportRetryWriter(failingPublisher, intervalTicks, maxRetryTicks);
        int expectedMaxAttempts = 1 + (maxRetryTicks / intervalTicks);
        assertEquals(expectedMaxAttempts, writer.maxAttempts());

        Map<Path, byte[]> batch = new LinkedHashMap<Path, byte[]>();
        batch.put(target, "{\"ok\":true}".getBytes(StandardCharsets.UTF_8));
        assertFalse(writer.enqueue(batch, errorReceipt, null));

        for (int t = 1; t <= maxRetryTicks + intervalTicks * 2; t++) {
            currentTick[0] = t;
            writer.tick();
        }

        assertEquals(0, writer.pendingJobCount());
        assertEquals(expectedMaxAttempts, attemptTicks.size());
        for (int i = 0; i < attemptTicks.size(); i++) {
            assertEquals(
                i * intervalTicks,
                attemptTicks.get(i)
                    .intValue());
        }
        assertEquals(1, writer.failedJobCount());
        assertEquals(1, writer.errorReceiptAttemptCount());
        assertEquals(1, errorCalls.get());
    }

    @Property(tries = 100)
    void stateMachineEnforcesPerTargetIdempotencyAndNonRecursiveErrorReceipts(
        @ForAll("writerActions") ActionChain<WriterModel> chain) {

        WriterModel end = chain.withInvariant("writer-invariants", model -> {
            assertEquals(model.completedExpected, model.writer.completedJobCount());
            assertEquals(model.failedExpected, model.writer.failedJobCount());
            // Already-succeeded targets are never overwritten a second time
            for (Map.Entry<Path, Integer> entry : model.successCounts.entrySet()) {
                assertEquals(
                    1,
                    entry.getValue()
                        .intValue(),
                    "Target overwritten after success: " + entry.getKey());
            }
            // Error receipt attempts never exceed failed jobs (zero recursion)
            assertTrue(model.writer.errorReceiptAttemptCount() <= model.writer.failedJobCount());
            assertTrue(model.errorReceiptPublishCalls <= model.writer.failedJobCount());
        })
            .run();

        // Drain all remaining ticks
        for (int i = 0; i < 40; i++) {
            end.writer.tick();
        }
        assertEquals(0, end.writer.pendingJobCount());
        assertTrue(end.writer.errorReceiptAttemptCount() <= end.writer.failedJobCount());
    }

    @Provide
    Arbitrary<ActionChain<WriterModel>> writerActions() {
        return ActionChain.startWith(() -> new WriterModel(3, 12))
            .withAction(new EnqueuePartialRecoveryAction())
            .withAction(new EnqueueFatalErrorAction())
            .withAction(new EnqueuePermanentFailureAction())
            .withAction(new TickAction())
            .withMaxTransformations(30);
    }

    @Test
    void fatalErrorAbortsRetriesImmediatelyAndEmitsSingleNonRecursiveErrorReceipt() {
        final Path targetA = Paths.get("fatal/a.json");
        final Path targetB = Paths.get("fatal/b.json");
        final Path errorReceipt = Paths.get("fatal/error.json");
        final AtomicInteger aAttempts = new AtomicInteger(0);
        final AtomicInteger bAttempts = new AtomicInteger(0);
        final AtomicInteger errAttempts = new AtomicInteger(0);

        ReportRetryWriter writer = new ReportRetryWriter(new ReportRetryWriter.FilePublisher() {

            @Override
            public void publish(Path target, byte[] bytes) throws IOException {
                if (target.equals(targetA)) {
                    aAttempts.incrementAndGet();
                    return;
                }
                if (target.equals(targetB)) {
                    bAttempts.incrementAndGet();
                    throw new SecurityException("permission denied");
                }
                if (target.equals(errorReceipt)) {
                    errAttempts.incrementAndGet();
                    throw new RuntimeException("receipt write crashed too");
                }
            }
        }, 5, 200);

        Map<Path, byte[]> targets = new LinkedHashMap<Path, byte[]>();
        targets.put(targetA, "A".getBytes(StandardCharsets.UTF_8));
        targets.put(targetB, "B".getBytes(StandardCharsets.UTF_8));

        assertFalse(writer.enqueue(targets, errorReceipt, null));
        assertEquals(0, writer.pendingJobCount());
        assertEquals(1, aAttempts.get());
        assertEquals(1, bAttempts.get());
        assertEquals(1, errAttempts.get());
        assertEquals(1, writer.failedJobCount());
        assertEquals(1, writer.errorReceiptAttemptCount());

        // Subsequent ticks do nothing
        assertEquals(0, writer.tick());
        assertEquals(1, errAttempts.get());
    }

    @Test
    void asyncSingleThreadModeRespectsIdempotencyAndShutsDownCleanly() throws Exception {
        final Path targetA = Paths.get("async/a.json");
        final Path targetB = Paths.get("async/b.json");
        final AtomicInteger aCalls = new AtomicInteger(0);
        final AtomicInteger bCalls = new AtomicInteger(0);

        ReportRetryWriter writer = new ReportRetryWriter(new ReportRetryWriter.FilePublisher() {

            @Override
            public void publish(Path target, byte[] bytes) throws IOException {
                if (target.equals(targetA)) {
                    aCalls.incrementAndGet();
                    return;
                }
                if (target.equals(targetB)) {
                    if (bCalls.incrementAndGet() < 3) {
                        throw new IOException("busy");
                    }
                }
            }
        }, 2, 10);

        Map<Path, byte[]> targets = new LinkedHashMap<Path, byte[]>();
        targets.put(targetA, "A".getBytes(StandardCharsets.UTF_8));
        targets.put(targetB, "B".getBytes(StandardCharsets.UTF_8));

        Future<Boolean> future = writer.submitAsync(targets);
        assertTrue(
            future.get(5, TimeUnit.SECONDS)
                .booleanValue());
        assertEquals(1, aCalls.get());
        assertEquals(3, bCalls.get());
        assertEquals(1, writer.completedJobCount());
        assertTrue(writer.shutdown(2000L));
    }

    // --- State machine model & actions ---

    static final class WriterModel {

        final ReportRetryWriter writer;
        final Map<Path, Integer> remainingIoFailures = new LinkedHashMap<Path, Integer>();
        final Map<Path, Boolean> fatalTargets = new LinkedHashMap<Path, Boolean>();
        final Map<Path, Integer> successCounts = new LinkedHashMap<Path, Integer>();
        int nextJobId;
        int completedExpected;
        int failedExpected;
        int errorReceiptPublishCalls;
        final List<TrackedJob> tracked = new ArrayList<TrackedJob>();

        WriterModel(int intervalTicks, int maxRetryTicks) {
            this.writer = new ReportRetryWriter(new ReportRetryWriter.FilePublisher() {

                @Override
                public void publish(Path target, byte[] bytes) throws IOException {
                    if (target.toString()
                        .endsWith("-error.json")) {
                        errorReceiptPublishCalls++;
                        // Simulate error receipt throwing to verify non-recursion
                        throw new IOException("error receipt blocked");
                    }
                    if (Boolean.TRUE.equals(fatalTargets.get(target))) {
                        throw new IllegalStateException("fatal write error");
                    }
                    Integer remaining = remainingIoFailures.get(target);
                    if (remaining != null && remaining.intValue() > 0) {
                        remainingIoFailures.put(target, Integer.valueOf(remaining.intValue() - 1));
                        throw new IOException("transient io failure");
                    }
                    Integer prev = successCounts.get(target);
                    successCounts.put(target, Integer.valueOf(prev == null ? 1 : prev.intValue() + 1));
                }
            }, intervalTicks, maxRetryTicks);
        }

        void syncCounters() {
            int completed = 0;
            int failed = 0;
            for (TrackedJob job : tracked) {
                if (job.isDone()) {
                    if (job.succeeded) completed++;
                    else failed++;
                }
            }
            this.completedExpected = completed;
            this.failedExpected = failed;
        }
    }

    private static final class TrackedJob {

        boolean done;
        boolean succeeded;

        boolean isDone() {
            return done;
        }
    }

    private static final class EnqueuePartialRecoveryAction implements Action.Independent<WriterModel> {

        @Override
        public Arbitrary<Transformer<WriterModel>> transformer() {
            return Arbitraries.integers()
                .between(0, 3)
                .map(bFails -> Transformer.mutate("enqueuePartial(bFails=" + bFails + ")", m -> {
                    int id = ++m.nextJobId;
                    Path pA = Paths.get("job-" + id + "-a.json");
                    Path pB = Paths.get("job-" + id + "-b.json");
                    Path err = Paths.get("job-" + id + "-error.json");
                    m.remainingIoFailures.put(pA, Integer.valueOf(0));
                    m.remainingIoFailures.put(pB, bFails);
                    Map<Path, byte[]> batch = new LinkedHashMap<Path, byte[]>();
                    batch.put(pA, "a".getBytes(StandardCharsets.UTF_8));
                    batch.put(pB, "b".getBytes(StandardCharsets.UTF_8));
                    boolean immediate = m.writer.enqueue(batch, err, null);
                    if (immediate) {
                        m.completedExpected++;
                    }
                }));
        }
    }

    private static final class EnqueueFatalErrorAction implements Action.Independent<WriterModel> {

        @Override
        public Arbitrary<Transformer<WriterModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("enqueueFatal", m -> {
                int id = ++m.nextJobId;
                Path pA = Paths.get("job-" + id + "-a.json");
                Path pB = Paths.get("job-" + id + "-b.json");
                Path err = Paths.get("job-" + id + "-error.json");
                m.remainingIoFailures.put(pA, Integer.valueOf(0));
                m.fatalTargets.put(pB, Boolean.TRUE);
                Map<Path, byte[]> batch = new LinkedHashMap<Path, byte[]>();
                batch.put(pA, "a".getBytes(StandardCharsets.UTF_8));
                batch.put(pB, "b".getBytes(StandardCharsets.UTF_8));
                assertFalse(m.writer.enqueue(batch, err, null));
                m.failedExpected++;
            }));
        }
    }

    private static final class EnqueuePermanentFailureAction implements Action.Independent<WriterModel> {

        @Override
        public Arbitrary<Transformer<WriterModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("enqueuePermanentFail", m -> {
                int id = ++m.nextJobId;
                Path pA = Paths.get("job-" + id + "-a.json");
                Path err = Paths.get("job-" + id + "-error.json");
                m.remainingIoFailures.put(pA, Integer.valueOf(999));
                Map<Path, byte[]> batch = new LinkedHashMap<Path, byte[]>();
                batch.put(pA, "a".getBytes(StandardCharsets.UTF_8));
                assertFalse(m.writer.enqueue(batch, err, null));
            }));
        }
    }

    private static final class TickAction implements Action.Independent<WriterModel> {

        @Override
        public Arbitrary<Transformer<WriterModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("tick", m -> {
                int beforeCompleted = m.writer.completedJobCount();
                int beforeFailed = m.writer.failedJobCount();
                m.writer.tick();
                m.completedExpected += (m.writer.completedJobCount() - beforeCompleted);
                m.failedExpected += (m.writer.failedJobCount() - beforeFailed);
            }));
        }
    }
}
