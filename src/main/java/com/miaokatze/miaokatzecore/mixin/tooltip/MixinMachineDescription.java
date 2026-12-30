// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.
package com.miaokatze.miaokatzecore.mixin.tooltip;

import java.util.List;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.miaokatze.miaokatzecore.api.tooltip.MachineTooltipPages;

import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.common.blocks.ItemMachines;

@Mixin(value = ItemMachines.class, remap = false)
public abstract class MixinMachineDescription {

    @WrapOperation(
        method = { "addInformation", "func_77624_a" },
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/common/blocks/ItemMachines;addDescription(Ljava/util/List;Lgregtech/api/interfaces/metatileentity/IMetaTileEntity;I)V"),
        require = 1,
        allow = 1,
        remap = false)
    private void core$writeMachinePage(ItemMachines item, List<String> lines, IMetaTileEntity meta, int damage,
        Operation<Void> original, @Local(argsOnly = true) ItemStack stack) {
        if (!MachineTooltipPages.write(stack, meta, lines)) original.call(item, lines, meta, damage);
    }
}
