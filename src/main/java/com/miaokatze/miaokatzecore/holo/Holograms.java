// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.holo;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.UserListOpsEntry;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Server-authoritative world labels. All updates are command, edit, interaction or watch transitions. */
public final class Holograms {

    private static HoloData data;

    private Holograms() {}

    public static void install() {
        HoloNetwork.install();
        HoloEditor.register();
        MinecraftForge.EVENT_BUS.register(new Holograms());
    }

    public static void start(FMLServerStartingEvent event) {
        MapStorage storage = event.getServer()
            .worldServerForDimension(0).mapStorage;
        data = (HoloData) storage.loadData(HoloData.class, HoloData.KEY);
        if (data == null) {
            data = HoloData.create();
            storage.setData(HoloData.KEY, data);
        } else if (!data.ready()) {
            data = null;
            org.apache.logging.log4j.LogManager.getLogger("MIAOKATZE Core")
                .error("Hologram storage could not be read. Preserve the file and restore it before editing.");
            return;
        }
        event.registerServerCommand(new HoloCommand());
    }

    public static void stop() {
        data = null;
    }

    public static boolean canEdit(EntityPlayerMP player) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || player == null
            || player instanceof FakePlayer
            || player.playerNetServerHandler == null
            || !player.isEntityAlive()
            || !player.playerNetServerHandler.netManager.isChannelOpen()
            || server.getConfigurationManager()
                .func_152612_a(player.getCommandSenderName()) != player)
            return false;
        if (!server.isDedicatedServer() && player.playerNetServerHandler.netManager.isLocalChannel()) return true;
        UserListOpsEntry entry = (UserListOpsEntry) server.getConfigurationManager()
            .func_152603_m()
            .func_152683_b(player.getGameProfile());
        return entry != null && entry.func_152644_a() >= 2;
    }

    static boolean authorized(ICommandSender sender) {
        return sender instanceof MinecraftServer
            || sender instanceof EntityPlayerMP && canEdit((EntityPlayerMP) sender);
    }

    private static void requireEditor(ICommandSender sender) {
        if (!authorized(sender) || data == null) throw new IllegalArgumentException("miaokatzecore.holo.denied");
    }

    public static HoloView find(String id) {
        return data == null ? null : data.get(id);
    }

    public static List<String> ids() {
        return data == null ? Collections.emptyList() : data.ids();
    }

    /** For local, authorized server integrations; edits must run on the server thread. */
    public static HoloView setRange(MinecraftServer server, String id, long expectedRevision, int range) {
        requireEditor(server);
        HoloView old = find(id);
        if (old == null || old.revision != expectedRevision) throw new IllegalArgumentException(HoloData.CONFLICT);
        return change(
            server,
            id,
            expectedRevision,
            old.dimension,
            old.x,
            old.y,
            old.z,
            old.kind,
            old.lines,
            range,
            "progress".equals(old.kind) ? old.value : 0,
            old.max,
            old.yes,
            old.no);
    }

    /** UI creates labels at the player's eye height. Existing anchors stay put unless explicitly moved. */
    public static HoloView save(EntityPlayerMP player, String id, long expectedRevision, String kind,
        List<String> lines, int range, long value, long max, String yes, String no, boolean moveHere) {
        requireEditor(player);
        HoloView old = find(id);
        boolean here = old == null || moveHere;
        return change(
            player,
            id,
            expectedRevision,
            here ? player.dimension : old.dimension,
            here ? player.posX : old.x,
            here ? player.posY + player.getEyeHeight() : old.y,
            here ? player.posZ : old.z,
            kind,
            lines,
            range,
            value,
            max,
            yes,
            no);
    }

    static HoloView change(ICommandSender sender, String id, long revision, int dim, double x, double y, double z,
        String kind, List<String> lines, int range, long value, long max, String yes, String no) {
        requireEditor(sender);
        HoloView old = data.get(id);
        HoloView view = data
            .save(id, revision, dim, x, y, z, kind, lines, range, value, max, yes, no, System.currentTimeMillis());
        if (old != null && (old.dimension != dim || old.chunkX() != view.chunkX() || old.chunkZ() != view.chunkZ()))
            broadcast(old, true);
        broadcast(view, false);
        return view;
    }

    public static void remove(EntityPlayerMP player, String id, long expectedRevision) {
        delete(player, id, expectedRevision);
    }

    static void delete(ICommandSender sender, String id, long revision) {
        requireEditor(sender);
        broadcast(data.remove(id, revision), true);
    }

    public static Collection<HoloView> visible() {
        return HoloNetwork.visible();
    }

    public static void vote(HoloView view, boolean yes) {
        HoloNetwork.vote(view, yes);
    }

    private static boolean watching(EntityPlayerMP player, HoloView view) {
        return player.dimension == view.dimension && player.getServerForPlayer()
            .getPlayerManager()
            .isPlayerWatchingChunk(player, view.chunkX(), view.chunkZ());
    }

    private static void broadcast(HoloView view, boolean remove) {
        WorldServer world = DimensionManager.getWorld(view.dimension);
        if (world == null) return;
        for (Object entity : world.playerEntities) {
            if (!(entity instanceof EntityPlayerMP)) continue;
            EntityPlayerMP player = (EntityPlayerMP) entity;
            if (watching(player, view)) HoloNetwork.send(player, view, remove);
        }
    }

    @SubscribeEvent
    public void onWatch(ChunkWatchEvent event) {
        if (data == null) return;
        for (String id : data.at(event.player.dimension, event.chunk.chunkXPos, event.chunk.chunkZPos))
            HoloNetwork.send(event.player, data.get(id), event instanceof ChunkWatchEvent.UnWatch);
    }

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) HoloNetwork.clear();
    }

    static void interact(EntityPlayerMP player, String id, long revision, boolean yes) {
        HoloView view = find(id);
        if (view == null || view.revision != revision
            || !"vote".equals(view.kind)
            || !player.isEntityAlive()
            || player instanceof FakePlayer
            || !player.isSneaking()
            || player.getHeldItem() != null
            || !watching(player, view)
            || !aimedAt(player, view)) return;
        HoloView counted = data.cast(id, revision, player.getUniqueID(), yes);
        if (counted != null) broadcast(counted, false);
        player.addChatMessage(
            new ChatComponentTranslation(
                counted == null ? "miaokatzecore.holo.duplicate" : "miaokatzecore.holo.voted"));
    }

    private static boolean aimedAt(EntityPlayerMP player, HoloView view) {
        double eye = player.posY + player.getEyeHeight();
        if (!targetsRow(
            view.x - player.posX,
            view.y - eye,
            view.z - player.posZ,
            player.rotationYaw,
            player.rotationPitch,
            view.range)) return false;
        int px = (int) Math.floor(player.posX), pz = (int) Math.floor(player.posZ);
        int x = (int) Math.floor(view.x), z = (int) Math.floor(view.z);
        // Never let a click probe unloaded terrain along a chunk boundary.
        if (!player.worldObj
            .checkChunksExist(Math.min(px, x), 0, Math.min(pz, z), Math.max(px, x), 255, Math.max(pz, z))) return false;
        return player.worldObj.rayTraceBlocks(
            Vec3.createVectorHelper(player.posX, eye, player.posZ),
            Vec3.createVectorHelper(view.x, view.y, view.z)) == null;
    }

    static boolean targetsRow(double x, double y, double z, float yaw, float pitch, int range) {
        int distance = Math.min(6, range);
        if (x * x + y * y + z * z > distance * distance) return false;
        double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
        double horizontal = -x * Math.sin(a) + z * Math.cos(a);
        return horizontal * Math.cos(b) - y * Math.sin(b) > 0 && Math.abs(x * Math.cos(a) + z * Math.sin(a)) <= 2.5
            && Math.abs(y * Math.cos(b) + horizontal * Math.sin(b)) <= 0.45;
    }
}
