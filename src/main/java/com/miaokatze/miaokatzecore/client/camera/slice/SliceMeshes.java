// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import org.embeddedt.embeddium.impl.render.chunk.RenderSection;
import org.embeddedt.embeddium.impl.render.chunk.RenderSectionManager;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildOutput;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkTaskOutput;
import org.embeddedt.embeddium.impl.render.chunk.compile.executor.ChunkJobResult;
import org.embeddedt.embeddium.impl.util.task.CancellationToken;

import com.miaokatze.miaokatzecore.api.camera.HeightSlice;

/** Angelica boundary-only native remeshing. All scheduler methods run on the client render thread. */
public final class SliceMeshes {

    private static final int REBUILDS_PER_BUDGET = 4;
    private static final long BUDGET_INTERVAL_NANOS = 16_000_000L;
    private static final SliceMeshProgress<RenderSection, Snapshot> progress = new SliceMeshProgress<>();
    private static final Set<RenderSection> pending = progress.pending;
    private static final Set<RenderSection> touched = identitySet();
    private static final Set<RenderSection> enqueued = identitySet();
    private static final ArrayDeque<RenderSection> queue = new ArrayDeque<>();
    private static final IdentityHashMap<RenderSection, Snapshot> installed = progress.installed;
    private static final IdentityHashMap<RenderSection, Snapshot> building = progress.building;
    private static final ThreadLocal<FaceScope> FACE = new ThreadLocal<>();
    private static RenderSectionManager manager;
    private static World managerWorld;
    private static Snapshot target;
    private static HeightSlice displayTarget = HeightSlice.disabled();
    private static long displayRevision = -1;
    private static HeightSlice committed = HeightSlice.disabled();
    private static long committedRevision = -1, geometryRevision, lastBudget, managerGeneration;
    private static boolean released = true;
    private static String failure;
    private static long scheduledRebuilds;
    private static int affectedSections;
    private static Status lastStatus = new Status(
        State.DISABLED,
        true,
        true,
        false,
        null,
        -1,
        HeightSlice.disabled(),
        0);

    private SliceMeshes() {}

    public enum State {
        DISABLED,
        PREVIEW,
        APPLYING,
        READY,
        RESTORING,
        UNSUPPORTED
    }

    public static final class Status {

        private final State state;
        private final boolean pickReady, supported, retryableUnavailable;
        private final String reason;
        private final long committedRevision, geometryRevision;
        private final HeightSlice committed;

        private Status(State state, boolean pickReady, boolean supported, boolean retryableUnavailable, String reason,
            long revision, HeightSlice committed, long geometryRevision) {
            this.state = state;
            this.pickReady = pickReady;
            this.supported = supported;
            this.retryableUnavailable = retryableUnavailable;
            this.reason = reason;
            this.committedRevision = revision;
            this.committed = committed;
            this.geometryRevision = geometryRevision;
        }

        public State state() {
            return state;
        }

        public boolean pickReady() {
            return pickReady;
        }

        public boolean supported() {
            return supported;
        }

        public boolean retryableUnavailable() {
            return retryableUnavailable;
        }

        public String unavailableReason() {
            return reason;
        }

        public long committedRevision() {
            return committedRevision;
        }

        public HeightSlice committed() {
            return committed;
        }

        public long geometryRevision() {
            return geometryRevision;
        }
    }

    /** This exact immutable object follows a task through worker and deferred main-thread completion. */
    public static final class Snapshot {

        private final RenderSectionManager manager;
        private final World world;
        private final long ownerEpoch, revision;
        private final HeightSlice slice;

        private Snapshot(RenderSectionManager manager, World world, long epoch, long revision, HeightSlice slice) {
            this.manager = manager;
            this.world = world;
            this.ownerEpoch = epoch;
            this.revision = revision;
            this.slice = slice;
        }
    }

    public static Status update(Minecraft mc, long ownerEpoch, HeightSlice requested, long revision) {
        if (requested == null) throw new NullPointerException("requested");
        if (mc.theWorld != managerWorld) {
            // Old sections belong to the old renderer; never schedule them into a new world.
            forgetTarget();
            return publish(
                requested.enabled() ? State.UNSUPPORTED : State.DISABLED,
                !requested.enabled(),
                !requested.enabled(),
                requested.enabled() ? "Angelica section manager is not attached to this world" : null);
        }
        released = false;
        if (manager == null) {
            return publish(
                requested.enabled() ? State.UNSUPPORTED : State.DISABLED,
                !requested.enabled(),
                !requested.enabled(),
                requested.enabled() ? "Angelica boundary mesher is unavailable" : null);
        }
        if (target == null && !requested.enabled()) {
            displayTarget = requested;
            displayRevision = revision;
            committed = requested;
            committedRevision = revision;
            return publish(State.DISABLED, true, true, null);
        }
        if (target == null || target.ownerEpoch != ownerEpoch
            || !SliceMeshRules.sameGeometry(target.slice, requested)) {
            changeTarget(ownerEpoch, requested, revision, mc);
        } else {
            // Geometry-equivalent requests keep the exact stamp, queues and in-flight tasks alive.
            displayTarget = requested;
            displayRevision = revision;
        }
        return tick(mc);
    }

    public static Status tick(Minecraft mc) {
        if (mc.theWorld != managerWorld) {
            forgetTarget();
            return publish(State.DISABLED, true, true, null);
        }
        if (target == null) return publish(State.DISABLED, true, true, null);
        pending.removeIf(RenderSection::isDisposed);
        touched.removeIf(RenderSection::isDisposed);
        installed.keySet()
            .removeIf(RenderSection::isDisposed);
        building.keySet()
            .removeIf(RenderSection::isDisposed);
        // A cancelled native task can finish without an output. Its remembered stamp is not a live job token.
        for (RenderSection section : pending) {
            if (progress.shouldSchedule(section, liveToken(section), enqueued.contains(section))) enqueue(section);
        }
        long now = System.nanoTime();
        if (now - lastBudget >= BUDGET_INTERVAL_NANOS) {
            lastBudget = now;
            for (int i = 0; i < REBUILDS_PER_BUDGET && !queue.isEmpty(); i++) {
                RenderSection section = queue.removeFirst();
                enqueued.remove(section);
                if (!pending.contains(section) || section.isDisposed()) continue;
                CancellationToken token = section.getBuildCancellationToken();
                // Do not cancel a correct in-flight task merely because sectionAdded queued it earlier.
                if (token != null && !token.isCancelled() && building.get(section) == target) continue;
                if (token != null) {
                    token.setCancelled();
                    section.setBuildCancellationToken(null);
                }
                ((SliceMeshScheduler) manager).core$scheduleSliceRebuild(section);
                scheduledRebuilds++;
            }
        }
        return refreshStatus();
    }

    public static Status status() {
        // Graph visibility can change between frame publication and a click, without a mesh callback.
        return refreshStatus();
    }

    /** Read-only native probe; no logging, queue mutation or renderer loading is triggered by this call. */
    public static String diagnostics() {
        int visible = 0, token = 0, update = 0, orphan = 0;
        StringBuilder sample = new StringBuilder();
        for (RenderSection section : pending) {
            if (manager != null
                && manager.isSectionVisible(section.getChunkX(), section.getChunkY(), section.getChunkZ())) visible++;
            if (section.getBuildCancellationToken() != null) token++;
            if (section.getPendingUpdate() != null) update++;
            if (section.getBuildCancellationToken() == null && section.getPendingUpdate() == null
                && !enqueued.contains(section)) orphan++;
            if (sample.length() < 320) sample.append(' ')
                .append(section.getChunkX())
                .append(',')
                .append(section.getChunkY())
                .append(',')
                .append(section.getChunkZ())
                .append(':')
                .append(section.getPendingUpdate())
                .append('/')
                .append(section.getBuildCancellationToken() != null)
                .append('/')
                .append(installed.get(section) == target);
        }
        return "state=" + lastStatus.state()
            + " pending="
            + pending.size()
            + " visiblePending="
            + visible
            + " queued="
            + queue.size()
            + " building="
            + building.size()
            + " installed="
            + installed.size()
            + " token="
            + token
            + " update="
            + update
            + " orphan="
            + orphan
            + " generation="
            + managerGeneration
            + " target="
            + (target == null ? -1 : target.revision)
            + " displayed="
            + displayRevision
            + " committed="
            + committedRevision
            + " geometry="
            + geometryRevision
            + " sample="
            + sample;
    }

    /** Render-thread counters for comparing automatic and manual clips without walking the renderer. */
    public static long scheduledRebuilds() {
        return scheduledRebuilds;
    }

    public static int affectedSections() {
        return affectedSections;
    }

    public static boolean fullTerrain() {
        return !committed.enabled() && !displayTarget.enabled() && touched.isEmpty();
    }

    public static long managerGeneration() {
        return managerGeneration;
    }

    public static void release() {
        if (released) return;
        released = true;
        if (target != null && (target.slice.enabled() || !pending.isEmpty() || !touched.isEmpty())) {
            // Do not read Minecraft here; lifecycle tick drains the asynchronous restoration.
            changeTarget(0, HeightSlice.disabled(), -1, null);
            refreshStatus();
        } else {
            displayTarget = HeightSlice.disabled();
            displayRevision = -1;
            committed = displayTarget;
            committedRevision = -1;
            refreshStatus();
        }
    }

    public static void managerCreated(World world, RenderSectionManager created) {
        if (manager == created) return;
        managerGeneration++;
        forgetTarget();
        manager = created;
        managerWorld = world;
    }

    public static void managerDestroyed(RenderSectionManager destroyed) {
        if (manager != destroyed) return;
        managerGeneration++;
        forgetTarget();
        manager = null;
        managerWorld = null;
    }

    private static boolean affects(HeightSlice slice, RenderSection section) {
        return SliceMeshRules.affectsSection(slice, section.getOriginX(), section.getOriginY(), section.getOriginZ());
    }

    public static RenderSection sectionAdded(RenderSectionManager source, RenderSection section) {
        if (source == manager && target != null && target.slice.enabled() && affects(target.slice, section)) {
            pending.add(section);
            enqueue(section);
            refreshStatus();
        }
        return section;
    }

    /** Called only from the render-thread factory, before a task is submitted to any executor. */
    public static void taskCreated(RenderSectionManager source, RenderSection render, Object task) {
        if (source != manager) return;
        Snapshot snapshot = target;
        if (task instanceof SliceMeshTask) {
            ((SliceMeshTask) task).core$setSliceSnapshot(snapshot);
            building.put(render, snapshot);
            if (snapshot != null && snapshot.slice.enabled() && affects(snapshot.slice, render)) {
                pending.add(render);
                refreshStatus();
            }
        } else if (task != null && snapshot != null && snapshot.slice.enabled()) {
            failure = "Active Angelica task provider does not use the Angelica native mesher";
            refreshStatus();
        }
    }

    /** Empty sections have no task; their real empty output is still acknowledged at upload. */
    public static ChunkBuildOutput tagEmpty(RenderSectionManager source, ChunkBuildOutput output) {
        if (source == manager) {
            tag(output, target);
            building.put(output.render, target);
        }
        return output;
    }

    /** A sort operates on installed geometry, so it must retain that geometry's stamp, not the slider's stamp. */
    public static void sortTaskCreated(RenderSectionManager source, RenderSection render, Object task) {
        if (source == manager && task instanceof SliceMeshTask) {
            ((SliceMeshTask) task).core$setSliceSnapshot(installed.get(render));
        }
    }

    /** Worker-safe: only the task's frozen value is copied, with no world or UI reads. */
    public static <T extends ChunkTaskOutput> T tag(T output, Snapshot snapshot) {
        ((SliceMeshOutput) output).core$setSliceSnapshot(snapshot);
        return output;
    }

    /** Before native deduplication and GPU upload. Removed results are deleted exactly once here. */
    public static void filter(RenderSectionManager source,
        ArrayList<ChunkJobResult.Success<? extends ChunkTaskOutput>> results) {
        Iterator<ChunkJobResult.Success<? extends ChunkTaskOutput>> iterator = results.iterator();
        while (iterator.hasNext()) {
            ChunkTaskOutput output = iterator.next()
                .output();
            Snapshot stamp = ((SliceMeshOutput) output).core$getSliceSnapshot();
            boolean required = source == manager && (pending.contains(output.render) || touched.contains(output.render)
                || target != null && affects(target.slice, output.render));
            boolean obsolete = stamp != null && (stamp.manager != source || stamp.world != managerWorld
                || source != manager
                || stamp != target && (required || affects(stamp.slice, output.render)));
            // Untagged work can predate ownership. It cannot overwrite a required boundary rebuild.
            if (stamp == null && required) obsolete = true;
            if (!obsolete) continue;
            iterator.remove();
            output.delete();
            if (source == manager && target != null
                && !output.render.isDisposed()
                && installed.get(output.render) != target) {
                pending.add(output.render);
                if (building.get(output.render) != target) enqueue(output.render);
            }
        }
        refreshStatus();
    }

    /** Only called after the actual native uploadMeshes call returns successfully. */
    public static void uploaded(RenderSectionManager source,
        Collection<ChunkJobResult.Success<? extends ChunkTaskOutput>> results) {
        if (source != manager) return;
        boolean changed = false;
        for (ChunkJobResult.Success<? extends ChunkTaskOutput> result : results) {
            ChunkTaskOutput output = result.output();
            if (!(output instanceof ChunkBuildOutput)) continue;
            if (output.render.isDisposed()) continue;
            changed = true;
            com.miaokatze.miaokatzecore.client.camera.hud.InsetTerrain
                .invalidate(output.render.getChunkX(), output.render.getChunkY(), output.render.getChunkZ());
            Snapshot stamp = ((SliceMeshOutput) output).core$getSliceSnapshot();
            if (!progress.acknowledge(output.render, stamp, output.buildTime >= lastSubmittedToken(output.render))
                || stamp == null) continue;
            if (affects(stamp.slice, output.render)) touched.add(output.render);
            else touched.remove(output.render);
        }
        if (changed) geometryRevision++;
        refreshStatus();
    }

    static int lastSubmittedToken(RenderSection section) {
        try {
            return (int) SectionSubmissionToken.GET.invokeExact(section);
        } catch (Error | RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException("Failed to read RenderSection submission token", t);
        }
    }

    /** Resolves once for both Angelica 2.2.53+ (getLastSubmittedId) and 2.2.43–2.2.46 (getLastSubmittedFrame). */
    private static final class SectionSubmissionToken {

        static final MethodHandle GET = resolve();

        private static MethodHandle resolve() {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodType type = MethodType.methodType(int.class);
            for (String name : new String[] { "getLastSubmittedId", "getLastSubmittedFrame" }) {
                try {
                    return lookup.findVirtual(RenderSection.class, name, type);
                } catch (NoSuchMethodException ignored) {} catch (IllegalAccessException e) {
                    throw new IllegalStateException("Cannot access RenderSection." + name, e);
                }
            }
            throw new IllegalStateException(
                "RenderSection exposes neither getLastSubmittedId() nor getLastSubmittedFrame()");
        }
    }

    public static FaceScope enter(Snapshot snapshot, IBlockAccess access, int x, int y, int z) {
        FaceScope scope = new FaceScope(FACE.get(), snapshot, access, x, y, z);
        FACE.set(scope);
        return scope;
    }

    public static HeightSlice lightingSlice() {
        FaceScope scope = FACE.get();
        return scope == null || scope.snapshot == null ? HeightSlice.disabled() : scope.snapshot.slice;
    }

    /** Only native rendering sees this view; no world state, light engine or block collision is changed. */
    public static IBlockAccess renderAccess(Snapshot snapshot, IBlockAccess original, int y) {
        return snapshot != null && snapshot.slice.enabled()
            && snapshot.slice.containsBlockY(y)
            && SliceMeshRules.affectsSection(snapshot.slice, y) ? new SliceBlockAccess(original, snapshot.slice, y)
                : original;
    }

    public static IBlockAccess renderAccess(Snapshot snapshot, IBlockAccess original, int x, int y, int z) {
        if (snapshot == null || !snapshot.slice.enabled()) return original;
        HeightSlice slice = snapshot.slice;
        if (slice.cutaway()
            .size() == 0) return renderAccess(snapshot, original, y);
        return slice.containsBlock(x, y, z) && (SliceMeshRules.affectsSection(slice, y) || slice.cutaway()
            .touches(x, y, z, 1, 2)) ? new SliceBlockAccess(original, slice, y) : original;
    }

    public static boolean opensFace(IBlockAccess access, int x, int y, int z, int side) {
        FaceScope scope = FACE.get();
        return scope != null && scope.snapshot != null
            && scope.access == access
            && SliceMeshRules.opensFace(scope.snapshot.slice, scope.x, scope.y, scope.z, x, y, z, side);
    }

    public static final class FaceScope implements AutoCloseable {

        private final FaceScope previous;
        private final Snapshot snapshot;
        private final IBlockAccess access;
        private final int x, y, z;

        private FaceScope(FaceScope previous, Snapshot snapshot, IBlockAccess access, int x, int y, int z) {
            this.previous = previous;
            this.snapshot = snapshot;
            this.access = access;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public void close() {
            if (previous == null) FACE.remove();
            else FACE.set(previous);
        }
    }

    private static void changeTarget(long epoch, HeightSlice slice, long revision, Minecraft mc) {
        HeightSlice old = target == null ? HeightSlice.disabled() : target.slice;
        boolean roofsOnly = target != null && target.ownerEpoch == epoch && SliceMeshRules.sameBand(old, slice);
        target = new Snapshot(manager, managerWorld, epoch, revision, slice);
        progress.target(target);
        displayTarget = slice;
        displayRevision = revision;
        failure = null;
        queue.clear();
        enqueued.clear();
        if (!roofsOnly) pending.addAll(touched);
        for (RenderSection section : manager.getAllRenderSections()) {
            if (section.isDisposed()) continue;
            if (roofsOnly) {
                // Walking into a room under a mountain must not remesh the entire unchanged horizon.
                // Never drop work still waiting for a native upload, even outside the new roof.
                if (SliceMeshRules
                    .touchesEitherRoof(old, slice, section.getOriginX(), section.getOriginY(), section.getOriginZ()))
                    pending.add(section);
                else if (touched.contains(section) && !pending.contains(section)) installed.put(section, target);
            } else if (affects(old, section) || affects(slice, section)) pending.add(section);
        }
        affectedSections = pending.size();
        ArrayList<RenderSection> ordered = new ArrayList<>(pending);
        final double px = mc != null && mc.renderViewEntity != null ? mc.renderViewEntity.posX : 0;
        final double py = mc != null && mc.renderViewEntity != null ? mc.renderViewEntity.posY : 0;
        final double pz = mc != null && mc.renderViewEntity != null ? mc.renderViewEntity.posZ : 0;
        ordered
            .sort(
                Comparator
                    .<RenderSection>comparingInt(
                        section -> manager
                            .isSectionVisible(section.getChunkX(), section.getChunkY(), section.getChunkZ()) ? 0 : 1)
                    .thenComparingDouble(section -> distance(section, px, py, pz)));
        for (RenderSection section : ordered) enqueue(section);
        refreshStatus();
    }

    private static double distance(RenderSection section, double x, double y, double z) {
        double dx = section.getCenterX() - x, dy = section.getCenterY() - y, dz = section.getCenterZ() - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static void enqueue(RenderSection section) {
        if (!section.isDisposed() && enqueued.add(section)) queue.addLast(section);
    }

    private static boolean liveToken(RenderSection section) {
        CancellationToken token = section.getBuildCancellationToken();
        return token != null && !token.isCancelled();
    }

    private static Status refreshStatus() {
        if (target == null) return publish(State.DISABLED, true, true, null);
        if (failure != null) return publish(State.UNSUPPORTED, pending.isEmpty() && touched.isEmpty(), false, failure);
        // Native graph/frontier sections without displayable geometry must not fence every visible click forever.
        // Dirty hidden sections remain pending and immediately fence again if the renderer makes them visible.
        if (progress.hasRequired(
            section -> manager.isSectionVisible(section.getChunkX(), section.getChunkY(), section.getChunkZ())))
            return publish(target.slice.enabled() ? State.APPLYING : State.RESTORING, false, true, null);
        // A GPU-only update may advance presentation while geometry is pending, but commits only after upload ack.
        committed = displayTarget;
        committedRevision = displayRevision;
        return publish(target.slice.enabled() ? State.READY : State.DISABLED, true, true, null);
    }

    private static Status publish(State state, boolean ready, boolean supported, String reason) {
        lastStatus = new Status(
            state,
            ready,
            supported,
            state == State.UNSUPPORTED && failure == null,
            reason,
            committedRevision,
            committed,
            geometryRevision);
        return lastStatus;
    }

    private static void forgetTarget() {
        affectedSections = 0;
        target = null;
        displayTarget = HeightSlice.disabled();
        displayRevision = -1;
        progress.clear();
        touched.clear();
        enqueued.clear();
        queue.clear();
        committed = HeightSlice.disabled();
        committedRevision = -1;
        failure = null;
        released = true;
        publish(State.DISABLED, true, true, null);
    }

    private static Set<RenderSection> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<RenderSection, Boolean>());
    }
}
