// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.holo;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.common.util.FakePlayer;

import com.gtnewhorizon.gtnhlib.network.base.IPacket;
import com.gtnewhorizon.gtnhlib.network.base.NetworkChannel;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** One-way views plus a narrowly scoped ballot response. Both sides handle packets on their game threads. */
public final class HoloNetwork {

    private static final Map<String, HoloView> CLIENT = new LinkedHashMap<>();
    private static final Collection<HoloView> VISIBLE = Collections.unmodifiableCollection(CLIENT.values());
    private static NetworkChannel channel;

    private HoloNetwork() {}

    static void install() {
        channel = new NetworkChannel("MiaoCoreHolo");
        channel.toClient(new Display());
        channel.toServer(new Vote());
    }

    static void send(EntityPlayerMP player, HoloView view, boolean remove) {
        if (player instanceof FakePlayer || player.playerNetServerHandler == null
            || !player.playerNetServerHandler.netManager.isChannelOpen()) return;
        Display packet = new Display();
        packet.dimension = view.dimension;
        packet.id = view.id;
        packet.view = remove ? null : view;
        channel.sendTo(packet, player);
    }

    static void vote(HoloView view, boolean yes) {
        Vote packet = new Vote();
        packet.id = view.id;
        packet.revision = view.revision;
        packet.yes = yes;
        channel.sendToServer(packet);
    }

    static Collection<HoloView> visible() {
        return VISIBLE;
    }

    static void clear() {
        CLIENT.clear();
    }

    public static final class Display implements IPacket {

        private int dimension;
        private String id;
        private HoloView view;

        @Override
        public void encode(PacketBuffer buf) throws IOException {
            buf.writeInt(dimension);
            buf.writeStringToBuffer(id);
            buf.writeNBTTagCompoundToBuffer(view == null ? null : view.encode());
        }

        @Override
        public void decode(PacketBuffer buf) throws IOException {
            dimension = buf.readInt();
            id = buf.readStringFromBuffer(32);
            NBTTagCompound payload = buf.readNBTTagCompoundFromBuffer();
            view = payload == null ? null : HoloView.decode(payload);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IPacket executeClient(NetHandlerPlayClient handler) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.getNetHandler() != handler || mc.theWorld == null || mc.theWorld.provider.dimensionId != dimension)
                return null;
            if (view == null) CLIENT.remove(id);
            else CLIENT.put(id, view);
            return null;
        }
    }

    public static final class Vote implements IPacket {

        private String id;
        private long revision;
        private boolean yes;

        @Override
        public void encode(PacketBuffer buf) throws IOException {
            buf.writeStringToBuffer(id);
            buf.writeLong(revision);
            buf.writeBoolean(yes);
        }

        @Override
        public void decode(PacketBuffer buf) throws IOException {
            id = buf.readStringFromBuffer(32);
            revision = buf.readLong();
            yes = buf.readBoolean();
        }

        @Override
        public IPacket executeServer(NetHandlerPlayServer handler) {
            if (handler.netManager.isChannelOpen() && handler.playerEntity.playerNetServerHandler == handler)
                Holograms.interact(handler.playerEntity, id, revision, yes);
            return null;
        }
    }
}
