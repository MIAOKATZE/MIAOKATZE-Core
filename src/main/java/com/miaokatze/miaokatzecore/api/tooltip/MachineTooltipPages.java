// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.tooltip;

import java.util.List;
import java.util.function.BiFunction;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.miaokatze.miaokatzecore.api.tooltip.component.NativeTooltipPage;

import gregtech.api.interfaces.ISecondaryDescribable;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;

/** Client registrations own just the normal description slot of their GT machines. */
public final class MachineTooltipPages {

    private MachineTooltipPages() {}

    private static final java.util.Map<net.minecraft.item.Item, java.util.Map<Integer, BiFunction<ItemStack, IMetaTileEntity, NativeTooltipPage>>> MACHINES = new java.util.IdentityHashMap<>();

    /** Register after GT assigns its IDs. The same item is shared by unrelated mods. */
    public static synchronized void register(net.minecraft.item.Item item, int damage,
        BiFunction<ItemStack, IMetaTileEntity, NativeTooltipPage> provider) {
        if (item == null || damage < 0 || provider == null)
            throw new IllegalArgumentException("Incomplete machine binding");
        if (MACHINES.computeIfAbsent(item, ignored -> new java.util.HashMap<>())
            .putIfAbsent(damage, provider) != null)
            throw new IllegalArgumentException("Duplicate machine binding: " + damage);
    }

    /** Only foreign machines and native structure views use the GT description. */
    public static boolean write(ItemStack stack, IMetaTileEntity meta, List<String> lines) {
        java.util.Map<Integer, BiFunction<ItemStack, IMetaTileEntity, NativeTooltipPage>> slots = MACHINES
            .get(stack.getItem());
        if (slots == null) return false;
        BiFunction<ItemStack, IMetaTileEntity, NativeTooltipPage> provider = slots.get(stack.getItemDamage());
        if (provider == null) return false;
        if (meta instanceof ISecondaryDescribable && ((ISecondaryDescribable) meta).isDisplaySecondaryDescription())
            return false;
        NativeTooltipPage page = provider.apply(stack, meta);
        if (page == null || !page.appendTo(stack, lines))
            throw new IllegalStateException("Missing component page for registered GT meta " + stack.getItemDamage());
        if (meta instanceof ISecondaryDescribable) {
            lines.add(
                StatCollector.translateToLocal("GT5U.MBTT.Hold") + " §l[LSHIFT]§r§7 "
                    + StatCollector.translateToLocal("GT5U.MBTT.Display"));
        }
        return true;
    }
}
