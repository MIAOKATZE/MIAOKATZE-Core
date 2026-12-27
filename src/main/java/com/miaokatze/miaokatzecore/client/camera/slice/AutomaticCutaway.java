// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.util.Objects;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.World;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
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
        if (transform != revision || !Objects.equals(work, focus)) {
            transform = revision;
            work = focus;
            dirty = true;
        }
        if (dirty && (nextSurvey == 0 || now - nextSurvey >= 0)) {
            dirty = false;
            nextSurvey = now + 100_000_000L;
            surveys++;
            area = null;
            playerArea.reset();
            workArea.reset();
            HeightSlice result = new CutawaySurvey(
                this,
                world.getHeight(),
                axes,
                projection,
                mode == Automatic.TERRAIN_AND_ROOFS).scan(player, work, stability.current.hasUpper());
            stability.observe(result, now, player, work);
        }
        return stability.poll(now);
    }

    static final class Stability {

        private HeightSlice current = HeightSlice.disabled(), pending;
        private long due;

        void reset() {
            current = HeightSlice.disabled();
            pending = null;
        }

        // A held gesture may freeze the camera, but cannot let an old or queued cut swallow a climbing player.
        boolean safeAt(int x, int y, int z) {
            return clears(current, x, y, z) && (pending == null || clears(pending, x, y, z));
        }

        private static boolean clears(HeightSlice slice, int x, int y, int z) {
            return slice.containsBlock(x, y, z) && slice.containsBlock(x, y - 1, z);
        }

        void observe(HeightSlice proposed, long now, Focus player, Focus work) {
            if (proposed.equals(current)) {
                pending = null;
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
            if (unsafe || current.enabled() && proposed.enabled()
                && sameBand
                && (!current.hasUpper() || proposed.maximumY() <= current.maximumY())) {
                current = proposed;
                pending = null;
                return;
            }
            boolean entering = !current.enabled() || proposed.hasUpper() && !current.hasUpper();
            if (pending == null || pending.enabled() != proposed.enabled() || pending.hasUpper() != proposed.hasUpper())
                due = now + (entering ? 200_000_000L : 400_000_000L);
            pending = proposed;
        }

        HeightSlice poll(long now) {
            if (pending != null && now - due >= 0) {
                current = pending;
                pending = null;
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
        if (!dirty) dirty = playerArea.touches(x0, y0, z0, x1, y1, z1) || workArea.touches(x0, y0, z0, x1, y1, z1);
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
