// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.mixin.firearm;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.miaokatze.miaokatzecore.api.firearm.FirearmEnchantments;

@Mixin(Enchantment.class)
public abstract class WeaponLootingApplicabilityMixin {

    @Inject(method = "canApply", at = @At("HEAD"), cancellable = true, require = 1)
    private void miaokatzecore$portableLooting(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this == Enchantment.looting && FirearmEnchantments.isGun(stack)) result.setReturnValue(true);
    }
}
