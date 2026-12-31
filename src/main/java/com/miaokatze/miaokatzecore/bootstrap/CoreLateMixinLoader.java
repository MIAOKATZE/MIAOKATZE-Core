// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.bootstrap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

import cpw.mods.fml.relauncher.FMLLaunchHandler;

/** Optional mod targets must be selected after FML discovers the installed mods. */
@LateMixin
public final class CoreLateMixinLoader implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.miaokatzecore.bq.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        if (!FMLLaunchHandler.side()
            .isClient()) {
            return Collections.emptyList();
        }
        List<String> mixins = new ArrayList<>();
        if (loadedMods.contains("modularui2")) mixins.addAll(
            Arrays.asList(
                "typography.MixinPanelTheme",
                "typography.MixinPanelPainter",
                "typography.MixinChildPanelPainter"));
        if (loadedMods.contains("betterquesting"))
            mixins.addAll(Arrays.asList("bq.MixinNetQuestSync", "bq.MixinNetChapterSync"));
        if (loadedMods.contains("gregtech")) mixins.add("tooltip.MixinMachineDescription");
        if (loadedMods.contains("Waila")) mixins.add("hud.MixinWailaBounds");
        if (loadedMods.contains("journeymap")) mixins.add("hud.MixinJourneyMapDisplay");
        if (loadedMods.contains("chromatictooltips")) mixins.addAll(Arrays.asList("tooltip.MixinTooltipHandler"));
        return mixins;
    }
}
