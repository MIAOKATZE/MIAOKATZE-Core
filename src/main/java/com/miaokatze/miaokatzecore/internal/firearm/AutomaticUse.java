// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.internal.firearm;

import java.lang.ref.WeakReference;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.miaokatze.miaokatzecore.api.firearm.Firearms;
import com.miaokatze.miaokatzecore.client.firearm.StandardDisplay;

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

    private static final AutomaticUse INSTANCE = new AutomaticUse();
    private boolean installed;
    private WeakReference<EntityPlayer> owner;
    private Item weapon;
    private int slot;

    private AutomaticUse() {}

    public static void bind(Firearms kit, Item item, String ammo, int capacity, int rpm, boolean automatic,
        GunScript script) {
        if (FMLLaunchHandler.side() == Side.CLIENT)
            StandardDisplay.bind(kit, item, ammo, capacity, rpm, automatic, script);
    }

    public static void install() {
        if (INSTANCE.installed || FMLLaunchHandler.side() != Side.CLIENT) return;
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
        INSTANCE.installed = true;
    }

    public static void begin(EntityPlayer player, Item weapon) {
        INSTANCE.owner = new WeakReference<>(player);
        INSTANCE.weapon = weapon;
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
            || previous.getItem() != weapon
            || current.getItem() != weapon) {
            owner = null;
        } else if (previous != current) {
            player.setItemInUse(current, player.getItemInUseCount());
        }
    }
}
