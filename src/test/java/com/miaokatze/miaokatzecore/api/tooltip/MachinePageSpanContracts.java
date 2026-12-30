// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.api.tooltip;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MachinePageSpanContracts {

    public static void run() {
        net.minecraft.item.Item item = new net.minecraft.item.Item().setHasSubtypes(true);
        net.minecraft.item.ItemStack owned = new net.minecraft.item.ItemStack(item, 1, 7);
        net.minecraft.item.ItemStack other = new net.minecraft.item.ItemStack(item, 1, 8);
        int[] calls = { 0 };
        MachineTooltipPages.register(item, 7, (stack, meta) -> {
            calls[0]++;
            return null;
        });
        List<String> lines = new ArrayList<>(Arrays.asList("Name", "GT description", "Cover"));
        if (MachineTooltipPages.write(other, null, lines) || calls[0] != 0 || lines.size() != 3)
            throw new AssertionError("Foreign meta reached component code");
        try {
            MachineTooltipPages.write(owned, null, lines);
            throw new AssertionError("Missing owned page fell back to GT");
        } catch (IllegalStateException expected) {
            if (calls[0] != 1 || lines.size() != 3) throw new AssertionError("Unexpected dispatch");
        }
    }
}
