// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.client.camera.hud;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * A bounded second view of loaded client sections. No second RenderGlobal, camera swap or chunk requests.
 * Section capture follows GTMD's BattlefieldStrikeTerrain, including Angelica's list-local tessellator.
 */
public final class InsetTerrain implements AutoCloseable, IWorldAccess {

    InsetTerrain() {}

    private final Map<Long, Section> sections = new HashMap<>();
    private final PriorityQueue<Section> pending = new PriorityQueue<>(Comparator.comparingDouble(s -> s.priority));
    private final Set<Section> drawable = new LinkedHashSet<>();
    private final Set<Section> unloaded = new LinkedHashSet<>();
    private WorldClient world;
    private int cx, cy, cz, range;
    private int failed;
    private InsetCamera camera = InsetCamera.create();
    private final java.util.List<Section> visibleSections = new java.util.ArrayList<>();
    private boolean rescan;
    // Render-thread events. No references to the host's sections survive retirement.
    private static final long[] recent = new long[256];
    private static long changes;
    private long revision, lastManager;
    private boolean sharing;

    public static void invalidate(int x, int y, int z) {
        recent[(int) changes++ & (recent.length - 1)] = InsetSection.key(x, y, z);
    }

    private boolean affected() {
        if (revision == changes) return false;
        if (changes - revision > recent.length) {
            for (Section s : visibleSections) s.uploaded = true;
            return true;
        }
        boolean dirty = false;
        while (revision < changes) {
            Section s = sections.get(recent[(int) revision++ & (recent.length - 1)]);
            if (s != null && s.visible) {
                s.uploaded = true;
                dirty = true;
            }
        }
        return dirty;
    }

    long sharedDraws;

    int sharedSections() {
        return camera == null ? 0 : camera.sections();
    }

    long newSections, tileChanges, blockChanges, lightingChanges;

    boolean focus(WorldClient next, double x, double y, double z, int radius) {
        int a = MathHelper.floor_double(x) >> 4, b = MathHelper.floor_double(y) >> 4,
            c = MathHelper.floor_double(z) >> 4;
        int r = Math.max(1, Math.min(5, (radius + 15) >> 4));
        if (next == world && a == cx && b == cy && c == cz && range == r) return false;
        if (world != next) {
            close();
            world = next;
            world.addWorldAccess(this);
        }
        cx = a;
        cy = b;
        cz = c;
        range = r;
        int vertical = Math.min(4, range + 1), last = (world.getHeight() - 1) >> 4;
        pending.clear();
        sections.values()
            .removeIf(s -> {
                if (Math.abs((s.x >> 4) - cx) <= range && Math.abs((s.z >> 4) - cz) <= range
                    && Math.abs((s.y >> 4) - cy) <= vertical) return false;
                drawable.remove(s);
                s.close();
                return true;
            });
        for (int i = cx - r; i <= cx + r; i++) for (int k = cz - r; k <= cz + r; k++)
            for (int j = Math.max(0, cy - vertical); j <= Math.min(last, cy + vertical); j++) {
                long key = InsetSection.key(i, j, k);
                Section s = sections.get(key);
                if (s == null) {
                    s = new Section(i, j, k);
                    sections.put(key, s);
                }
                s.priority = (i - cx) * (i - cx) + (k - cz) * (k - cz) + .35 * (j - cy) * (j - cy) + .75 * (j - cy);
                s.queued = false;
            }
        return true;
    }

    void viewport(double x, double y, double z, double halfX, double halfY, double yaw, double pitch, double ceiling) {
        rescan = true;
        visibleSections.clear();
        InsetFrustum view = new InsetFrustum(x, y, z, halfX, halfY, yaw, pitch, ceiling);
        for (Section section : sections.values()) {
            section.visible = view.visible(section.x, section.y, section.z);
            if (section.visible) visibleSections.add(section);
            if (section.visible && section.dirty && !section.queued) {
                pending.add(section);
                section.queued = true;
            }
        }
    }

    /** Reuse the host's own compiled geometry, including sections outside its current view. */
    boolean synchronize(boolean uncut) {
        if (camera == null) return false;
        try {
            boolean share = uncut && camera.compatible(world);
            long manager = com.miaokatze.miaokatzecore.client.camera.slice.SliceMeshes.managerGeneration();
            boolean stale = manager != lastManager || share != sharing;
            if (!affected() && !rescan && !stale) return false;
            if (rescan) visibleSections.sort(Comparator.comparingDouble(section -> section.priority));
            rescan = false;
            lastManager = manager;
            sharing = share;
            revision = changes;
            camera.close();
            boolean shared = share && camera.begin(world);
            boolean changed = false;
            for (Section s : visibleSections) {
                if (shared && camera.include(s.x >> 4, s.y >> 4, s.z >> 4)) {
                    if (!s.borrowed) {
                        newSections++;
                        drawable.remove(s);
                        unloaded.remove(s);
                        s.close();
                        s.borrowed = true;
                        changed = true;
                    } else if (s.uploaded || stale) {
                        blockChanges++;
                        changed = true;
                    }
                    s.dirty = false;
                } else if (s.borrowed) {
                    s.borrowed = false;
                    blockChanges++;
                    changed = true;
                    enqueue(s);
                }
                s.uploaded = false;
            }
            pending.removeIf(s -> {
                if (!s.borrowed) return false;
                s.queued = false;
                return true;
            });
            return changed;
        } catch (LinkageError | RuntimeException unavailable) {
            disableSharing(unavailable);
            return true;
        }
    }

    private void enqueue(Section s) {
        s.dirty = true;
        if (s.visible && !s.queued) {
            s.queued = true;
            pending.add(s);
        }
    }

    private void disableSharing(Throwable failure) {
        org.apache.logging.log4j.LogManager.getLogger("WorldInset")
            .warn("Falling back to local terrain", failure);
        camera.close();
        camera = null;
        for (Section s : sections.values()) {
            if (!s.borrowed) continue;
            s.borrowed = false;
            enqueue(s);
        }
    }

    boolean pending() {
        return !pending.isEmpty() || !unloaded.isEmpty();
    }

    int loaded() {
        return drawable.size() + sharedSections();
    }

    int failed() {
        return failed;
    }

    boolean advance(Minecraft mc) {
        long start = System.nanoTime();
        int work = 0;
        boolean changed = false;
        // WorldClient reports an unloaded column with a full-height range update. Drop its old lists
        // before submitting any view, including views where the section has only just become visible.
        if (!unloaded.isEmpty()) {
            for (Section section : unloaded) {
                changed |= drawable.remove(section);
                section.close();
            }
            unloaded.clear();
        }
        while (!pending.isEmpty() && work < 3 && System.nanoTime() - start < 2_000_000L) {
            Section s = pending.remove();
            s.queued = false;
            if (!s.visible || s.borrowed) continue;
            s.dirty = false;
            net.minecraft.world.chunk.Chunk chunk = world.getChunkFromChunkCoords(s.x >> 4, s.z >> 4);
            ExtendedBlockStorage layer = chunk.isChunkLoaded && !chunk.isEmpty()
                ? InsetSection.loadedStorage(chunk, s.y >> 4)
                : null;
            if (layer == null || layer.isEmpty()) {
                changed |= drawable.remove(s);
                s.close();
                continue;
            }
            // Light propagation and client render hints can repeatedly flag identical terrain.
            // Only inspect notified sections; include the one-block halo used by face culling and AO.
            if (s.mesh == null) s.mesh = new InsetSection(world, s.x >> 4, s.y >> 4, s.z >> 4);
            try {
                InsetSection.Update update = s.mesh.refresh(mc, layer);
                if (update != InsetSection.Update.UNCHANGED) work++;
                if (!s.mesh.changed()) continue;
                changed = true;
                update = s.mesh.lastUpdate();
                if (update == InsetSection.Update.TILE) tileChanges++;
                else if (update == InsetSection.Update.BLOCKS) blockChanges++;
                else if (update == InsetSection.Update.LIGHT) lightingChanges++;
                else newSections++;
            } catch (RuntimeException | LinkageError brokenRenderer) {
                changed |= drawable.remove(s);
                s.close();
                work++;
                if (failed++ == 0) org.apache.logging.log4j.LogManager.getLogger("WorldInset")
                    .warn("Unable to draw client section at {},{},{}", s.x, s.y, s.z, brokenRenderer);
            }
            if (s.mesh == null || !s.mesh.hasPass(0) && !s.mesh.hasPass(1)) drawable.remove(s);
            else drawable.add(s);
        }
        return changed;
    }

    void draw(double x, double y, double z, int pass, double ceiling) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);
        if (sharedSections() > 0) {
            try (
                com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope scope = com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope
                    .enter()) {
                camera.draw(x, y, z, pass);
                if (pass == 1) sharedDraws++;
            } catch (RuntimeException | LinkageError failure) {
                disableSharing(failure);
            }
        }
        for (Section s : drawable) {
            if (s.visible && s.y < ceiling) s.mesh.draw(x, y, z, pass);
        }
    }

    @Override
    public void close() {
        if (world != null) world.removeWorldAccess(this);
        world = null;
        for (Section s : sections.values()) s.close();
        if (camera != null) camera.close();
        visibleSections.clear();
        drawable.clear();
        unloaded.clear();
        sections.clear();
        pending.clear();
        failed = 0;
    }

    @Override
    public void markBlockForUpdate(int x, int y, int z) {
        markBlockRangeForRenderUpdate(x, y, z, x, y, z);
        if (y >= 0 && y < world.getHeight()) {
            Section s = sections.get(InsetSection.key(x >> 4, y >> 4, z >> 4));
            if (s != null && s.mesh != null
                && world.getBlock(x, y, z)
                    .hasTileEntity(world.getBlockMetadata(x, y, z)))
                s.mesh.tileChanged();
        }
    }

    @Override
    public void markBlockForRenderUpdate(int x, int y, int z) {
        markBlockRangeForRenderUpdate(x, y, z, x, y, z);
    }

    @Override
    public void markBlockRangeForRenderUpdate(int x0, int y0, int z0, int x1, int y1, int z1) {
        int last = world.getHeight() - 1;
        for (int i = Math.max(cx - range, (x0 - 1) >> 4); i <= Math.min(cx + range, (x1 + 1) >> 4); i++)
            for (int k = Math.max(cz - range, (z0 - 1) >> 4); k <= Math.min(cz + range, (z1 + 1) >> 4); k++) {
                boolean gone = y0 <= 0 && y1 >= last && !world.getChunkFromChunkCoords(i, k).isChunkLoaded;
                for (int j = Math.max(0, (y0 - 1) >> 4); j <= Math.min(last >> 4, (y1 + 1) >> 4); j++) {
                    Section s = sections.get(InsetSection.key(i, j, k));
                    if (s == null) continue;
                    if (s.borrowed) {
                        if (gone) rescan = true;
                        continue; // Re-read only after a completed native upload or eviction.
                    }
                    s.dirty = true;
                    if (gone && s.mesh != null) unloaded.add(s);
                    if (s.visible && !s.queued) {
                        s.queued = true;
                        pending.add(s);
                    }
                }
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

    private static final class Section implements AutoCloseable {

        final int x, y, z;
        double priority;
        boolean dirty = true, visible, queued;
        InsetSection mesh;
        boolean borrowed, uploaded;

        Section(int i, int j, int k) {
            x = i << 4;
            y = j << 4;
            z = k << 4;
        }

        @Override
        public void close() {
            if (mesh != null) mesh.close();
            mesh = null;
            borrowed = false;
        }
    }
}
