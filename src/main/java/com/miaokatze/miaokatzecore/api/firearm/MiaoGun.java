// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.Objects;

import net.minecraft.entity.player.EntityPlayer;

import com.miaokatze.miaokatzecore.internal.firearm.GunControls;

/** MiaoGun registration entry point. Register once per provider during preInit on both sides. */
public final class MiaoGun {

    private MiaoGun() {}

    public enum Button {
        PRESS,
        RELEASE,
        KEEP,
        RELOAD,
        MODE,
        AMMO,
        CANCEL,
        FIT,
        AIM,
        LOWER
    }

    /** Enqueue one input for the current slot from a server-thread integration. */
    public static void control(EntityPlayer player, Button button) {
        if (!player.worldObj.isRemote && player.getHeldItem() != null
            && player.getHeldItem()
                .getItem() instanceof StandardGun)
            GunControls.submit(player, Objects.requireNonNull(button));
    }

    /** For a simulated player outside the FML player lifecycle. Real players are serviced automatically. */
    public static void tick(EntityPlayer player) {
        if (!player.worldObj.isRemote) StandardGun.tick(player, GunControls.consume(player));
    }

    public static Firearms.Builder builder(String modId) {
        return new Firearms.Builder(modId, true);
    }
}
