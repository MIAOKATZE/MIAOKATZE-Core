// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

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
