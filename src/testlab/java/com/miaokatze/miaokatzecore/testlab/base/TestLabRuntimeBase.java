// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.miaokatze.miaokatzecore.api.testlab.LabEvents;
import com.miaokatze.miaokatzecore.api.testlab.LabResult;

/**
 * Reusable single-run runtime state machine skeleton for mod testlabs.
 * Enforces {@code IDLE / RUNNING / STOPPING} lifecycle transitions, anti-reentrancy,
 * atomic snapshots, {@link LabEvents} publication, and unified {@code stop / reset / report} hooks.
 */
public abstract class TestLabRuntimeBase {

    /** Single-task execution lifecycle state. */
    public enum State {
        IDLE,
        RUNNING,
        STOPPING
    }

    private static final AtomicLong RUN_COUNTER = new AtomicLong(0L);

    private final String moduleId;
    private final Object lock = new Object();

    private State state = State.IDLE;
    private String activeRunId;
    private String activeRequestId;
    private String activeTask;
    private String stopRequestId;
    private String lastRunId;
    private LabResult lastOutcome;
    private boolean cleanupPending;
    private long startedAtMillis;
    private long finishedAtMillis;
    private volatile Snapshot currentSnapshot;

    protected TestLabRuntimeBase(String moduleId) {
        if (moduleId == null || !moduleId.matches("[a-z0-9][a-z0-9_.-]{0,63}")) {
            throw new IllegalArgumentException("Invalid moduleId: " + moduleId);
        }
        this.moduleId = moduleId;
        this.currentSnapshot = buildSnapshotLocked();
    }

    public final String moduleId() {
        return moduleId;
    }

    /** Override to gate execution on mod configuration or dimension readiness. */
    protected boolean isEnabled() {
        return true;
    }

    /** Override to customize run ID format. */
    protected String nextRunId() {
        return moduleId + "-" + RUN_COUNTER.incrementAndGet() + "-" + UUID.randomUUID()
            .toString()
            .substring(0, 8);
    }

    public final State state() {
        return currentSnapshot.state();
    }

    /** Lock-free atomic snapshot of the current runtime state. */
    public final Snapshot currentSnapshot() {
        return currentSnapshot;
    }

    /**
     * Starts a single run with anti-reentrancy protection.
     *
     * @throws IllegalStateException if disabled or already {@code RUNNING}/{@code STOPPING}.
     */
    public final String startRun(String taskId, String requestId) {
        String runId;
        synchronized (lock) {
            if (!isEnabled()) {
                throw new IllegalStateException("Test laboratory disabled or unavailable: " + moduleId);
            }
            if (state != State.IDLE) {
                throw new IllegalStateException(
                    "Laboratory busy (" + state + ", runId=" + activeRunId + "); use stop or reset");
            }
            runId = Objects.requireNonNull(nextRunId(), "nextRunId");
            state = State.RUNNING;
            activeRunId = runId;
            activeRequestId = requestId;
            activeTask = taskId;
            stopRequestId = null;
            cleanupPending = true;
            startedAtMillis = System.currentTimeMillis();
            finishedAtMillis = 0L;
            currentSnapshot = buildSnapshotLocked();
        }
        LabEvents.publish(moduleId, runId, taskId, "run.started", null, null, "pending");
        try {
            onRunStart(runId, taskId, requestId);
            return runId;
        } catch (RuntimeException failure) {
            synchronized (lock) {
                if (runId.equals(activeRunId)) {
                    state = State.IDLE;
                    lastRunId = runId;
                    lastOutcome = LabResult.FAIL;
                    activeRunId = null;
                    activeRequestId = null;
                    activeTask = null;
                    finishedAtMillis = System.currentTimeMillis();
                    cleanupPending = false;
                    currentSnapshot = buildSnapshotLocked();
                }
            }
            LabEvents.publish(moduleId, runId, taskId, "run.finished", "start-failed", LabResult.FAIL, "complete");
            throw failure;
        }
    }

    /** Updates the currently executing task name while a run is active. */
    public final void setActiveTask(String taskId) {
        synchronized (lock) {
            if (state == State.IDLE) return;
            activeTask = taskId;
            currentSnapshot = buildSnapshotLocked();
        }
    }

    /** Cooperative stop hook: transitions {@code RUNNING -> STOPPING} and notifies subclasses. */
    public final String stop(String requestId) {
        String runId;
        String taskId;
        State previous;
        synchronized (lock) {
            previous = state;
            runId = activeRunId;
            taskId = activeTask;
            if (state == State.RUNNING) {
                state = State.STOPPING;
                stopRequestId = requestId;
                cleanupPending = true;
                currentSnapshot = buildSnapshotLocked();
            }
        }
        if (previous == State.IDLE) {
            onStopRequested(null, requestId);
            return cleanupPending ? "No active run; cleanup pending" : "No active run";
        }
        if (previous == State.STOPPING) {
            return "Stop already in progress for run=" + runId;
        }
        LabEvents.publish(moduleId, runId, taskId, "run.cancelled", "stop", LabResult.CANCELLED, "pending");
        onStopRequested(runId, requestId);
        return "Stop accepted run=" + runId + "; cleanup pending";
    }

    /** Unified reset hook: cancels any active run and schedules/triggers fixture cleanup. */
    public final String reset(String requestId) {
        String runId;
        String taskId;
        boolean hadActive;
        synchronized (lock) {
            hadActive = state != State.IDLE;
            runId = activeRunId;
            taskId = activeTask;
            if (hadActive) {
                state = State.STOPPING;
                stopRequestId = requestId;
            }
            cleanupPending = true;
            currentSnapshot = buildSnapshotLocked();
        }
        if (hadActive) {
            LabEvents.publish(moduleId, runId, taskId, "run.cancelled", "reset", LabResult.CANCELLED, "pending");
        }
        onResetRequested(runId, requestId);
        return hadActive ? "Reset accepted; cancelling run=" + runId : "Reset accepted; cleanup scheduled";
    }

    /**
     * Completes the active run and returns the state machine to {@code IDLE}.
     *
     * @return {@code true} if an active run was completed, {@code false} if already {@code IDLE}.
     */
    public final boolean completeRun(LabResult outcome, boolean cleanupComplete) {
        Objects.requireNonNull(outcome, "outcome");
        String completedRunId;
        String completedTask;
        synchronized (lock) {
            if (state == State.IDLE) return false;
            completedRunId = activeRunId;
            completedTask = activeTask;
            lastRunId = completedRunId;
            lastOutcome = outcome;
            state = State.IDLE;
            activeRunId = null;
            activeRequestId = null;
            activeTask = null;
            stopRequestId = null;
            cleanupPending = !cleanupComplete;
            finishedAtMillis = System.currentTimeMillis();
            currentSnapshot = buildSnapshotLocked();
        }
        String cleanupState = cleanupComplete ? "complete" : "pending";
        LabEvents.publish(
            moduleId,
            completedRunId,
            completedTask,
            "cleanup.finished",
            null,
            cleanupComplete ? LabResult.PASS : LabResult.RECOVERY_PENDING,
            cleanupState);
        LabEvents.publish(moduleId, completedRunId, completedTask, "run.finished", null, outcome, cleanupState);
        onRunComplete(completedRunId, outcome, cleanupComplete);
        return true;
    }

    /** Marks deferred cleanup complete once the runtime is back in {@code IDLE}. */
    public final void markCleanupComplete() {
        synchronized (lock) {
            cleanupPending = false;
            currentSnapshot = buildSnapshotLocked();
        }
    }

    /**
     * Machine-readable snapshot aligned with {@link com.miaokatze.miaokatzecore.api.testlab.LabModule#snapshot()}.
     */
    public final Map<String, Object> snapshot() {
        Snapshot snap = currentSnapshot;
        Map<String, Object> facts = new LinkedHashMap<String, Object>();
        facts.put("module", moduleId);
        facts.put("state", snap.state().name());
        facts.put("runId", snap.runId());
        facts.put("requestId", snap.requestId());
        facts.put("activeTask", snap.activeTask());
        facts.put("stopRequestId", snap.stopRequestId());
        facts.put("lastRunId", snap.lastRunId());
        facts.put("outcome", snap.lastOutcome() == null ? null : snap.lastOutcome().name());
        facts.put("cleanupPending", Boolean.valueOf(snap.cleanupPending()));
        facts.put("startedAtMillis", Long.valueOf(snap.startedAtMillis()));
        facts.put("finishedAtMillis", Long.valueOf(snap.finishedAtMillis()));
        enrichSnapshot(facts, snap);
        return Collections.unmodifiableMap(facts);
    }

    /** Unified report hook combining atomic runtime snapshot with subclass-provided report details. */
    public final Map<String, Object> report() {
        Snapshot snap = currentSnapshot;
        Map<String, Object> report = new LinkedHashMap<String, Object>(snapshot());
        Map<String, Object> details = buildReportDetails(snap);
        if (details != null && !details.isEmpty()) {
            report.put("details", Collections.unmodifiableMap(new LinkedHashMap<String, Object>(details)));
        }
        return Collections.unmodifiableMap(report);
    }

    /** Human-readable single-line status string aligned with {@code LabModule.status()}. */
    public String status() {
        Snapshot snap = currentSnapshot;
        return "module=" + moduleId
            + " enabled="
            + isEnabled()
            + " state="
            + snap.state()
            + " runId="
            + (snap.runId() == null ? "none" : snap.runId())
            + " lastOutcome="
            + (snap.lastOutcome() == null ? "none" : snap.lastOutcome())
            + " cleanupPending="
            + snap.cleanupPending();
    }

    // --- Subclass lifecycle hooks ---

    protected void onRunStart(String runId, String taskId, String requestId) {}

    protected void onStopRequested(String runId, String requestId) {}

    protected void onResetRequested(String runId, String requestId) {}

    protected void onRunComplete(String runId, LabResult outcome, boolean cleanupComplete) {}

    protected void enrichSnapshot(Map<String, Object> facts, Snapshot snapshot) {}

    protected Map<String, Object> buildReportDetails(Snapshot snapshot) {
        return Collections.emptyMap();
    }

    private Snapshot buildSnapshotLocked() {
        return new Snapshot(
            state,
            activeRunId,
            activeRequestId,
            activeTask,
            stopRequestId,
            lastRunId,
            lastOutcome,
            cleanupPending,
            startedAtMillis,
            finishedAtMillis);
    }

    /** Immutable atomic snapshot of {@link TestLabRuntimeBase} state. */
    public static final class Snapshot {

        private final State state;
        private final String runId;
        private final String requestId;
        private final String activeTask;
        private final String stopRequestId;
        private final String lastRunId;
        private final LabResult lastOutcome;
        private final boolean cleanupPending;
        private final long startedAtMillis;
        private final long finishedAtMillis;

        Snapshot(State state, String runId, String requestId, String activeTask, String stopRequestId, String lastRunId,
            LabResult lastOutcome, boolean cleanupPending, long startedAtMillis, long finishedAtMillis) {
            this.state = state;
            this.runId = runId;
            this.requestId = requestId;
            this.activeTask = activeTask;
            this.stopRequestId = stopRequestId;
            this.lastRunId = lastRunId;
            this.lastOutcome = lastOutcome;
            this.cleanupPending = cleanupPending;
            this.startedAtMillis = startedAtMillis;
            this.finishedAtMillis = finishedAtMillis;
        }

        public State state() {
            return state;
        }

        public String runId() {
            return runId;
        }

        public String requestId() {
            return requestId;
        }

        public String activeTask() {
            return activeTask;
        }

        public String stopRequestId() {
            return stopRequestId;
        }

        public String lastRunId() {
            return lastRunId;
        }

        public LabResult lastOutcome() {
            return lastOutcome;
        }

        public boolean cleanupPending() {
            return cleanupPending;
        }

        public long startedAtMillis() {
            return startedAtMillis;
        }

        public long finishedAtMillis() {
            return finishedAtMillis;
        }
    }
}
