// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package example.range;

import com.miaokatze.miaokatzecore.api.firearm.Firearms;
import com.miaokatze.miaokatzecore.api.firearm.MiaoGun;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = "range", name = "MiaoGun Range", version = "1.0", dependencies = "required-after:miaokatzecore@[1.0.24,)")
public final class Range {

    public static Firearms kit;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        kit = MiaoGun.builder("range").standard("carbine").register();
    }
}
