// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.internal.firearm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;

import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

/** Only input edges cross the wire. Never read a world or a stack on the network thread. */
public final class GunControls implements IMessageHandler<GunControls.Input, IMessage> {

    private static final GunControls INSTANCE = new GunControls();
    private final Map<EntityPlayer, List<Input>> pending = new WeakHashMap<>();
    private BiConsumer<EntityPlayer, List<Input>> service;
    private SimpleNetworkWrapper channel;

    private GunControls() {}

    public static void install(BiConsumer<EntityPlayer, List<Input>> service) {
        if (INSTANCE.channel != null) return;
        INSTANCE.service = service;
        INSTANCE.channel = NetworkRegistry.INSTANCE.newSimpleChannel("miaogun");
        INSTANCE.channel.registerMessage(INSTANCE, Input.class, 0, Side.SERVER);
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static void submit(EntityPlayer player, Button button) {
        Input action = new Input();
        action.slot = player.inventory.currentItem;
        action.item = Item.getIdFromItem(
            player.getHeldItem()
                .getItem());
        action.dimension = player.dimension;
        action.button = button;
        INSTANCE.enqueue(player, action);
    }

    public static List<Input> consume(EntityPlayer player) {
        return INSTANCE.drain(player);
    }

    public static void send(int slot, Item item, int dimension, Button button) {
        Input action = new Input();
        action.slot = slot;
        action.item = Item.getIdFromItem(item);
        action.dimension = dimension;
        action.button = button;
        INSTANCE.channel.sendToServer(action);
    }

    public static final class Input implements IMessage {

        public int slot, item, dimension;
        public Button button;

        @Override
        public void fromBytes(ByteBuf buffer) {
            if (buffer.readableBytes() != 10) return;
            slot = buffer.readUnsignedByte();
            item = buffer.readInt();
            dimension = buffer.readInt();
            int id = buffer.readUnsignedByte();
            if (slot < 9 && id < Button.values().length) button = Button.values()[id];
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeByte(slot)
                .writeInt(item)
                .writeInt(dimension)
                .writeByte(button.ordinal());
        }
    }

    @Override
    public IMessage onMessage(Input message, MessageContext context) {
        if (message.button == null) return null;
        enqueue(context.getServerHandler().playerEntity, message);
        return null;
    }

    private synchronized void enqueue(EntityPlayer player, Input message) {
        List<Input> queue = pending.computeIfAbsent(player, key -> new ArrayList<>());
        // Collapse flooding into a cancellation. Do not lose the last release and leave a trigger stuck.
        if (queue.size() >= 16) {
            queue.clear();
            message.button = Button.CANCEL;
        }
        queue.add(message);
    }

    private synchronized List<Input> drain(EntityPlayer player) {
        List<Input> messages = pending.remove(player);
        return messages == null ? Collections.emptyList() : messages;
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent event) {
        if (event.side == Side.SERVER && event.phase == TickEvent.Phase.END)
            service.accept(event.player, drain(event.player));
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        drain(event.player);
        service.accept(event.player, null);
    }
}
