// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.skin;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Five classic skins, their opt-in V8 variants, and a V8-native night companion for Neko. */
public final class BuiltinSkins {

    public static final UiSkin NEKO;
    public static final UiSkin NEKO_NIGHT;
    public static final UiSkin INDUSTRIAL;
    public static final UiSkin KRAFT;
    public static final UiSkin ENAMEL;
    public static final UiSkin SCIFI;

    private static boolean registered;

    private BuiltinSkins() {}

    static {
        NEKO = new UiSkin(
            "neko",
            UiSkin.SkinStyle.NEKO,
            "miaoui.skin.neko",
            new UiSkin.UiPalette(
                0xFF2E0F02, // textTitle (deep chestnut-black for crisp 1px CJK!)
                0xFF3A1604, // textBody
                0xFF4F2208, // textLabel
                0xFF6B3A14, // textMuted (still dark & clearly legible)
                0xFFA84604, // textAccent (rich burnt amber)
                0xFF2E0F02, // textOnButton (razor sharp on sunlit gold buttons)
                0xFFFFFFFF, // textOnPrimary (pure white with shadow on deep amber)
                0xFF7D6340, // textDisabled
                false,
                false,
                0xFFC48B2A, // divider
                0x407A460A, // scrollShade
                0xFF8B440C, // scrollBorder
                0x30FFF6D4, // rowNormal
                0x70FFE692, // rowHover
                0x9EFDD046, // rowSelected
                0xFFB87B24, // rowBorder
                0xFF1F7030, // statusOnline
                0xFFB55604, // statusWarn
                0xFFA8241C, // statusError
                0xFF1D5890, // statusInfo
                0xFFFDD842, // progressA
                0xFFE68E14, // progressB
                0xFFFFFBE0, // progressHighlight
                0xFF4E1B02, // iconTint
                0xFF3A1402, // iconTintOnButton
                0xFFB85408, // iconTintAccent
                0x662B1202 // scrim
            ),
            new UiSkin.UiFxPalette(0x2AFDD842, 0x20F6A51E, 0x2A7A4608, 0xFFFFFCE0, 0xFFFDD842, 0xFFFFF4A8, 0.48f, 4.0f),
            UiSkin.loadSurfaces("neko"),
            UiSkin.loadDecor("neko", true, true, "金猫", "暖金软垫 · 猫耳与肉垫"));

        INDUSTRIAL = new UiSkin(
            "industrial",
            UiSkin.SkinStyle.INDUSTRIAL,
            "miaoui.skin.industrial",
            new UiSkin.UiPalette(
                0xFFFFFFFF, // textTitle (pure crisp white + MC shadow)
                0xFFECEFF4, // textBody
                0xFFD4DCE6, // textLabel
                0xFFAAB6C4, // textMuted (bright & easily readable!)
                0xFFFFBA42, // textAccent
                0xFFFFFFFF, // textOnButton
                0xFFFFFFFF, // textOnPrimary
                0xFF7D8794, // textDisabled
                true,
                true,
                0xFF7D5D24, // divider
                0x5A080A0D, // scrollShade
                0xFF424A56, // scrollBorder
                0x243A4452, // rowNormal
                0x584B586B, // rowHover
                0x88B07018, // rowSelected
                0xFF444D5A, // rowBorder
                0xFF56EC94, // statusOnline
                0xFFFFC44C, // statusWarn
                0xFFFF6B6B, // statusError
                0xFF66C8FF, // statusInfo
                0xFFF0A028, // progressA
                0xFFB56A10, // progressB
                0xFFFFE8A6, // progressHighlight
                0xFFE4EAF2, // iconTint
                0xFFFFFFFF, // iconTintOnButton
                0xFFFFBA42, // iconTintAccent
                0x80090C10 // scrim
            ),
            new UiSkin.UiFxPalette(0x26F0A028, 0x1C4B6888, 0x5207090D, 0xFFFFE8B0, 0xFFF0A028, 0xFFFFDF8A, 0.38f, 0.0f),
            UiSkin.loadSurfaces("industrial"),
            UiSkin.loadDecor("industrial", false, false, "工业", "铆钉钢板 · 琥珀灯条"));

        KRAFT = new UiSkin(
            "kraft",
            UiSkin.SkinStyle.KRAFT,
            "miaoui.skin.kraft",
            new UiSkin.UiPalette(
                0xFF291406, // textTitle (deep dark walnut ink)
                0xFF331B0A, // textBody
                0xFF4A2B12, // textLabel
                0xFF5E3C1D, // textMuted
                0xFF94440A, // textAccent
                0xFFFFF4D6, // textOnButton (bright cream on dark walnut buttons)
                0xFFFFFFFF, // textOnPrimary
                0xFFE8DAC0, // textDisabled
                false,
                true,
                0xFF9C784A, // divider
                0x3E6E4E28, // scrollShade
                0xFF7E5D34, // scrollBorder
                0x28F6EBD0, // rowNormal
                0x64FFF6DA, // rowHover
                0x98E4B456, // rowSelected
                0xFF9C784A, // rowBorder
                0xFF206630, // statusOnline
                0xFF9C540C, // statusWarn
                0xFF94261E, // statusError
                0xFF205080, // statusInfo
                0xFFD48B2A, // progressA
                0xFF965A16, // progressB
                0xFFFFF2C4, // progressHighlight
                0xFF3D220C, // iconTint
                0xFFFFF4D6, // iconTintOnButton
                0xFF9C4C0E, // iconTintAccent
                0x6622160A // scrim
            ),
            new UiSkin.UiFxPalette(0x22E8AA48, 0x18C47E38, 0x2C54381A, 0xFFFFF4CE, 0xFFD4882A, 0xFFFFE096, 0.34f, 1.0f),
            UiSkin.loadSurfaces("kraft"),
            UiSkin.loadDecor("kraft", false, false, "牛皮", "缝线手账 · 胡桃木扣"));

        ENAMEL = new UiSkin(
            "enamel",
            UiSkin.SkinStyle.ENAMEL,
            "miaoui.skin.enamel",
            new UiSkin.UiPalette(
                0xFFFFF8E2, // textTitle (bright warm ivory + MC shadow)
                0xFFE8F2EC, // textBody
                0xFFC8DCD0, // textLabel
                0xFFA4BCB0, // textMuted (much brighter & crystal clear!)
                0xFFF0CA68, // textAccent
                0xFFFFF8E6, // textOnButton
                0xFFFFFFFF, // textOnPrimary
                0xFF7E9488, // textDisabled
                true,
                true,
                0xFF788A56, // divider
                0x5C070E0A, // scrollShade
                0xFF3E5448, // scrollBorder
                0x2233483C, // rowNormal
                0x54446150, // rowHover
                0x848F7B2E, // rowSelected
                0xFF425A4D, // rowBorder
                0xFF74EC92, // statusOnline
                0xFFF4CC62, // statusWarn
                0xFFFF786E, // statusError
                0xFF7CE0EC, // statusInfo
                0xFF5ED078, // progressA
                0xFF2F7042, // progressB
                0xFFD4FADC, // progressHighlight
                0xFFD6EAE0, // iconTint
                0xFFFFF8E6, // iconTintOnButton
                0xFFF0CA68, // iconTintAccent
                0x80060B08 // scrim
            ),
            new UiSkin.UiFxPalette(0x2464C878, 0x20D6AE4E, 0x54060B08, 0xFFECF8D8, 0xFFD6AE4E, 0xFF76E092, 0.34f, 2.0f),
            UiSkin.loadSurfaces("enamel"),
            UiSkin.loadDecor("enamel", false, false, "搪瓷", "暗绿搪瓷 · 荧光仪盘"));

        SCIFI = new UiSkin(
            "scifi",
            UiSkin.SkinStyle.SCIFI,
            "miaoui.skin.scifi",
            new UiSkin.UiPalette(
                0xFFEEF7FC, // textTitle (gentle frosted ice-white + MC shadow)
                0xFFD6E8F4, // textBody (soft mist sky-blue)
                0xFFB2CFE0, // textLabel
                0xFF8EAEC2, // textMuted
                0xFFB8D8EB, // textAccent (extra-soft misty pale blue, zero glare!)
                0xFFEEF7FC, // textOnButton
                0xFFF7FCFF, // textOnPrimary
                0xFF6F899C, // textDisabled
                true,
                true,
                0xFF567B96, // divider
                0x4E0E1822, // scrollShade
                0xFF4F738E, // scrollBorder
                0x24304B64, // rowNormal
                0x4A466B8A, // rowHover
                0x725482A4, // rowSelected
                0xFF466780, // rowBorder
                0xFF7ADBB8, // statusOnline
                0xFFF0D27C, // statusWarn
                0xFFE8868C, // statusError
                0xFFB8D8EB, // statusInfo
                0xFFB2D6EA, // progressA (frosted pale ice-blue)
                0xFF6795B4, // progressB (soft misty slate-blue)
                0xFFE8F4FB, // progressHighlight
                0xFFCCE3F2, // iconTint
                0xFFEEF7FC, // iconTintOnButton
                0xFFB8D8EB, // iconTintAccent
                0x760C1620 // scrim
            ),
            new UiSkin.UiFxPalette(
                0x24B8D8EB, // auraPrimary (delicate frosted pale-blue mist glow)
                0x1C7FAAC6, // auraSecondary
                0x400D1722, // vignette
                0xFFE8F4FB, // sheenColor
                0xFFB8D8EB, // glowPrimary
                0xFFE8F4FB, // glowSecondary
                0.42f,
                3.0f),
            UiSkin.loadSurfaces("scifi"),
            UiSkin.loadDecor("scifi", false, false, "科幻", "雾蓝全息 · 柔光轻透"));

        // Share Neko's geometry. V8 creates native surfaces; this variant needs no extra PNG tree.
        NEKO_NIGHT = V8Skins.create(
            new UiSkin(
                "nekonight",
                UiSkin.SkinStyle.NEKO,
                "miaoui.skin.nekonight",
                new UiSkin.UiPalette(
                    0xFFFFF3DA,
                    0xFFF6EAD4,
                    0xFFE0E9F3,
                    0xFFBED3E4,
                    0xFFFFCF77,
                    0xFFFFF3DA,
                    0xFFFFF3DA,
                    0xFF95ABC4,
                    true,
                    true,
                    0xFF536A90,
                    0x56101A35,
                    0xFF6B85A1,
                    0x222D3B5A,
                    0x70405D78,
                    0x98694E35,
                    0xFF546B90,
                    0xFF86F3D4,
                    0xFFFFCF77,
                    0xFFFF929D,
                    0xFF91CDFF,
                    0xFFFFCF77,
                    0xFFDF925C,
                    0xFFFFF1BD,
                    0xFFE0E9F3,
                    0xFFFFF3DA,
                    0xFFFFCF77,
                    0x800C1224),
                new UiSkin.UiFxPalette(
                    0x22FFCF77,
                    0x1D92C6F0,
                    0x53101731,
                    0xFFFFF5DE,
                    0xFFFFCF77,
                    0xFF86F3D4,
                    .30f,
                    4f),
                NEKO.surfaces(),
                new UiSkin.UiDecor(
                    NEKO.decor()
                        .dividerEmblem(),
                    NEKO.decor()
                        .earCap(),
                    true,
                    true,
                    "夜猫",
                    "靛蓝夜色 · 暖金星光")));

        UiSkin.Registry.register(NEKO);
        UiSkin.Registry.register(INDUSTRIAL);
        UiSkin.Registry.register(KRAFT);
        UiSkin.Registry.register(ENAMEL);
        UiSkin.Registry.register(SCIFI);
        UiSkin.Registry.register(NEKO_NIGHT);
    }

    /** Registers each theme once before MUI2's client theme reload. */
    @SideOnly(Side.CLIENT)
    public static void registerAll() {
        if (registered) return;
        for (UiSkin skin : UiSkin.Registry.all()) {
            if (skin != NEKO_NIGHT) skin.registerMuiTheme();
        }
        V8Skins.registerAll();
        registered = true;
    }
}
