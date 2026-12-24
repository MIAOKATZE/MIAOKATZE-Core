// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.lang.ref.WeakReference;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Internal FML subscriber. A slot update replaces the client stack object. Vanilla checks reference
 * identity before onUsingTick, so losing it would also lose the stop-use packet on button release.
 * Installed only for packs declaring automatic fire. No key bindings, polling of input or custom packets.
 */
public final class AutomaticUse {

    static final AutomaticUse INSTANCE = new AutomaticUse();
    private boolean installed;
    private WeakReference<EntityPlayer> owner;
    private int slot;

    private AutomaticUse() {}

    static void install() {
        if (INSTANCE.installed || FMLLaunchHandler.side() != Side.CLIENT) return;
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
        INSTANCE.installed = true;
    }

    static void begin(EntityPlayer player) {
        INSTANCE.owner = new WeakReference<>(player);
        INSTANCE.slot = player.inventory.currentItem;
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public void beforeTick(TickEvent.PlayerTickEvent event) {
        if (owner == null || event.phase != TickEvent.Phase.START
            || event.side != Side.CLIENT
            || !event.player.worldObj.isRemote) return;
        EntityPlayer player = owner.get();
        if (player == null) {
            owner = null;
            return;
        }
        if (event.player != player) return;
        ItemStack previous = player.getItemInUse();
        ItemStack current = player.getHeldItem();
        if (previous == null || current == null
            || slot != player.inventory.currentItem
            || current.stackSize != 1
            || previous.getItem() != current.getItem()
            || !(current.getItem() instanceof StandardGun)) {
            owner = null;
        } else if (previous != current) {
            player.setItemInUse(current, player.getItemInUseCount());
        }
    }
}
