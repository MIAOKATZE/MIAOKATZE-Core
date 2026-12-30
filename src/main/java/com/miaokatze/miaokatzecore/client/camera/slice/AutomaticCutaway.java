// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.util.Objects;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.World;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.client.camera.CameraSettings.Automatic;

/** One listener per active camera lease. No world reads on settled frames. */
final class AutomaticCutaway implements IWorldAccess, CutawaySurvey.Grid {

    final RoofOverlay roof = new RoofOverlay();
    private World world;
    private long owner, transform, nextSurvey;
    private Automatic policy;
    private Focus player, work;
    private final Coverage playerArea = new Coverage(), workArea = new Coverage();
    private Coverage area;
    private boolean dirty;
    private Cutaway reference = Cutaway.NONE;
    private double px, py, pz;
    private final Stability stability = new Stability();
    private long surveys;

    void detach() {
        if (world == null) return;
        roof.clear();
        world.removeWorldAccess(this);
        world = null;
        player = work = null;
        policy = null;
        stability.reset();
        reference = Cutaway.NONE;
        nextSurvey = 0;
    }

    long surveys() {
        return surveys;
    }

    HeightSlice update(World level, EntityPlayer entity, long epoch, long revision, CameraBasis axes,
        OrthographicProjection projection, Automatic mode, Focus focus, boolean hold, long now) {
        if (level != world || epoch != owner || mode != policy) {
            detach();
            owner = epoch;
            world = level;
            world.addWorldAccess(this);
            policy = mode;
            dirty = true;
        }
        int x = (int) Math.floor(entity.posX), y = (int) Math.floor(entity.boundingBox.minY) + 1,
            z = (int) Math.floor(entity.posZ);
        if (player == null || player.x != x || player.y != y || player.z != z) {
            boolean safe = stability.safeAt(x, y, z);
            if (hold && safe) return stability.current;
            player = new Focus(x, y, z);
            if (!safe) nextSurvey = 0;
            dirty = true;
        } else if (hold) return stability.current;
        if (!Objects.equals(work, focus)) {
            reference = Cutaway.NONE;
            work = focus;
            dirty = true;
        }
        if (transform != revision) {
            transform = revision;
            dirty = true;
        }
        if (mode == Automatic.TERRAIN_AND_ROOFS
            && (Math.abs(entity.posX - px) >= .25 || Math.abs(entity.posZ - pz) >= .25
                || Math.abs(entity.boundingBox.minY - py) >= .25))
            dirty = true;
        if (dirty && (nextSurvey == 0 || now - nextSurvey >= 0)) {
            dirty = false;
            if (nextSurvey != 0 && now - nextSurvey >= 300_000_000L
                && Math.floor(py) == Math.floor(entity.boundingBox.minY)) stability.resumeAfterPause(now);
            nextSurvey = now + 100_000_000L;
            surveys++;
            area = null;
            px = entity.posX;
            py = entity.boundingBox.minY;
            pz = entity.posZ;
            playerArea.reset();
            workArea.reset();
            HeightSlice result = new CutawaySurvey(
                this,
                world.getHeight(),
                axes,
                projection,
                mode == Automatic.TERRAIN_AND_ROOFS)
                    .scan(player, work, stability.current.hasUpper(), px, py + 1.55, pz, reference);
            reference = result.cutaway();
            stability.observe(result, now, player, work);
        }
        return stability.poll(now);
    }

    static final class Stability {

        private static final long ENTRY = 200_000_000L, RELEASE = 400_000_000L, RISE = 1_200_000_000L,
            SMALL_RISE = 1_650_000_000L;
        private HeightSlice current = HeightSlice.disabled(), pending, climb;
        private long due, climbDue;

        void reset() {
            current = HeightSlice.disabled();
            pending = climb = null;
        }

        // A held gesture may freeze the camera, but cannot let an old or queued cut swallow a climbing player.
        boolean safeAt(int x, int y, int z) {
            return clears(current, x, y, z) && (pending == null || clears(pending, x, y, z))
                && (climb == null || clears(climb, x, y, z));
        }

        private static boolean clears(HeightSlice slice, int x, int y, int z) {
            return slice.containsBlock(x, y, z) && slice.containsBlock(x, y - 1, z);
        }

        // During a stationary turn a higher ledge can almost earn its delay.
        // A resumed survey can precede the first position update by a tick. Recheck
        // both the latest ledge and any earlier step queued during the turn.
        void resumeAfterPause(long now) {
            if (pending != null && now - due < 0
                && current.hasUpper()
                && pending.hasUpper()
                && pending.maximumY() > current.maximumY()) pending = climb = null;
        }

        private boolean confirmedRoof(HeightSlice proposed, long now) {
            if (current.enabled() || pending == null
                || pending.hasUpper()
                || proposed.hasUpper()
                || now - due < -ENTRY / 2) return false;
            Cutaway before = pending.cutaway(), after = proposed.cutaway();
            for (int i = 0; i < before.size(); i++) for (int j = 0; j < after.size(); j++) if (before.window(i)
                .equals(after.window(j))) return true;
            return false;
        }

        void observe(HeightSlice proposed, long now, Focus player, Focus work) {
            if (proposed.equals(current)) {
                pending = climb = null;
                return;
            }
            boolean unsafe = player != null && !clears(current, player.x, player.y, player.z)
                || work != null && (current.cutaway()
                    .hides(work.x, work.y, work.z)
                    || current.cutaway()
                        .hides(work.x, work.y - 1, work.z));
            boolean sameBand = proposed.hasUpper() == current.hasUpper();
            // Never keep a cut below the player's head. A lower obstruction must clear immediately,
            // but briefly opening a sightline on a bend should not raise the entire ceiling.
            // A second moving sample of the same local roof confirms the entry
            // early. One-off grazes and the full-screen ceiling retain their timers.
            if (unsafe || confirmedRoof(proposed, now)
                || current.enabled() && proposed.enabled()
                    && sameBand
                    && (!current.hasUpper() || proposed.maximumY() <= current.maximumY())) {
                current = proposed;
                pending = climb = null;
                return;
            }
            if (climb != null && (!climb.cutaway()
                .equals(proposed.cutaway()) || player != null && !clears(climb, player.x, player.y, player.z)))
                climb = null;
            // A different height must earn its own delay. Moving a local roof at the same height need not.
            if (pending == null || pending.enabled() != proposed.enabled()
                || pending.hasUpper() != proposed.hasUpper()
                || proposed.hasUpper() && pending.maximumY() != proposed.maximumY()) {
                due = now + delay(proposed);
                // On a continuous ascent, every higher reading also confirms the earlier, lower step.
                // Keep just that step so a moving player need not stop before the ceiling can catch up.
                if (pending == null || !pending.hasUpper()
                    || !proposed.hasUpper()
                    || proposed.maximumY() <= pending.maximumY()) climb = null;
                else if (climb == null) {
                    climb = proposed;
                    climbDue = now + RISE;
                }
            }
            pending = proposed;
        }

        private long delay(HeightSlice proposed) {
            if (!current.enabled() || proposed.hasUpper() && !current.hasUpper()) return ENTRY;
            // Orbiting under uneven rock can lift the sampled underside by two blocks at
            // once. Give that ledge the same settling time as a one-block rise.
            if (current.hasUpper() && proposed.hasUpper() && proposed.maximumY() <= current.maximumY() + 2)
                return SMALL_RISE;
            return proposed.hasUpper() ? RISE : RELEASE;
        }

        HeightSlice poll(long now) {
            if (pending != null && now - due >= 0) {
                current = pending;
                pending = climb = null;
            } else if (climb != null && pending.maximumY() > climb.maximumY() && now - climbDue >= 0) {
                current = climb;
                climb = null;
                if (delay(pending) == SMALL_RISE) due = now + SMALL_RISE;
            }
            return current;
        }
    }

    @Override
    public void begin(Focus point, boolean primary) {
        area = primary ? playerArea : workArea;
        area.start(point.y);
    }

    @Override
    public boolean test(int x, int y, int z) {
        // Include the first unavailable voxel: loading its chunk must also wake the survey.
        area.record(x, y, z);
        return world.blockExists(x, y, z);
    }

    @Override
    public boolean opaque(int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return block.isOpaqueCube() && block.getMaterial() != Material.leaves;
    }

    @Override
    public boolean air(int x, int y, int z) {
        return world.isAirBlock(x, y, z);
    }

    @Override
    public boolean sameRoof(int x, int y, int z, int a, int h, int b) {
        return world.getBlock(x, y, z)
            .getMaterial()
            == world.getBlock(a, h, b)
                .getMaterial();
    }

    @Override
    public boolean glass(int x, int y, int z) {
        return RoofShape.glass(world.getBlock(x, y, z));
    }

    @Override
    public boolean partial(int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return RoofShape.partial(block) && !block.hasTileEntity(world.getBlockMetadata(x, y, z));
    }

    @Override
    public boolean partialHit(int x, int y, int z, CameraRay ray, double from, double to) {
        return partial(x, y, z) && test(x - 1, y, z)
            && test(x + 1, y, z)
            && test(x, y, z - 1)
            && test(x, y, z + 1)
            && RoofShape.hit(world, x, y, z, ray, from, to);
    }

    @Override
    public void markBlockForUpdate(int x, int y, int z) {
        markBlockRangeForRenderUpdate(x, y, z, x, y, z);
    }

    @Override
    public void markBlockForRenderUpdate(int x, int y, int z) {
        roof.changed(x, y, z, x, y, z);
        // 1.7.10 calls this for World.setLightValue and Chunk relighting. A changed light
        // value cannot change opacity. Block writes and chunk packets have separate callbacks.
    }

    @Override
    public void markBlockRangeForRenderUpdate(int x0, int y0, int z0, int x1, int y1, int z1) {
        roof.changed(x0, y0, z0, x1, y1, z1);
        // A block write can close a doorway or split a roof even while a movement scan is queued.
        if (dirty && reference.size() == 0) return;
        if (playerArea.touches(x0, y0, z0, x1, y1, z1) || workArea.touches(x0, y0, z0, x1, y1, z1)
            || RoofOverlay.touches(reference, x0, y0, z0, x1, y1, z1)) {
            reference = Cutaway.NONE;
            dirty = true;
        }
    }

    /** Separate per-height extents for the surveyed rays. Machines between two distant subjects are irrelevant. */
    static final class Coverage {

        private final int[] rows = new int[(CutawaySurvey.RANGE + 3) * 4];
        private int bottom;
        private int used;

        void reset() {
            used = 0;
        }

        void start(int eye) {
            bottom = eye - 1;
        }

        void record(int x, int y, int z) {
            int offset = (y - bottom) * 4;
            if (offset < 0 || offset >= rows.length) return;
            while (offset >= used) {
                rows[used++] = Integer.MAX_VALUE;
                rows[used++] = Integer.MIN_VALUE;
                rows[used++] = Integer.MAX_VALUE;
                rows[used++] = Integer.MIN_VALUE;
            }
            rows[offset] = Math.min(x, rows[offset]);
            rows[offset + 1] = Math.max(x, rows[offset + 1]);
            rows[offset + 2] = Math.min(z, rows[offset + 2]);
            rows[offset + 3] = Math.max(z, rows[offset + 3]);
        }

        boolean touches(int x0, int y0, int z0, int x1, int y1, int z1) {
            if (used == 0 || y1 < bottom || y0 >= bottom + used / 4) return false;
            int last = Math.min(bottom + used / 4 - 1, y1) - bottom;
            for (int i = (Math.max(bottom, y0) - bottom) * 4; i <= last * 4; i += 4)
                if (x1 >= rows[i] && x0 <= rows[i + 1] && z1 >= rows[i + 2] && z0 <= rows[i + 3]) return true;
            return false;
        }
    }

    @Override
    public void playSound(String name, double x, double y, double z, float gain, float pitch) {}

    @Override
    public void playSoundToNearExcept(EntityPlayer player, String name, double x, double y, double z, float gain,
        float pitch) {}

    @Override
    public void spawnParticle(String name, double x, double y, double z, double vx, double vy, double vz) {}

    @Override
    public void onEntityCreate(Entity entity) {}

    @Override
    public void onEntityDestroy(Entity entity) {}

    @Override
    public void playRecord(String name, int x, int y, int z) {}

    @Override
    public void broadcastSound(int kind, int x, int y, int z, int data) {}

    @Override
    public void playAuxSFX(EntityPlayer player, int kind, int x, int y, int z, int data) {}

    @Override
    public void destroyBlockPartially(int id, int x, int y, int z, int stage) {}

    @Override
    public void onStaticEntitiesChanged() {}
}
