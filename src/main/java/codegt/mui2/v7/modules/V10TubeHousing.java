// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.skin.UiSkin;

/** Five ways of mounting the same discharge tube. The cathodes and their optical model are shared. */
enum V10TubeHousing {

    INDUSTRIAL(0xFF0B1118, 0xFF737774, 0xFF292C2C, 0xFFB2A894),
    DESK_CLOCK(0xFF281D16, 0xFFB38A45, 0xFF4E361F, 0xFFE2C38B),
    FLUSH(0xFF111D29, 0xFF7894A3, 0xFF263642, 0xFFADC2C7),
    BRASS(0xFF231B16, 0xFF9F7F4A, 0xFF4B3826, 0xFFC4A16A),
    ENAMEL(0xFF243032, 0xFF99A49D, 0xFF374748, 0xFFBBC2B5);

    final int glass, rim, socket, pin;

    V10TubeHousing(int glass, int rim, int socket, int pin) {
        this.glass = glass;
        this.rim = rim;
        this.socket = socket;
        this.pin = pin;
    }

    static V10TubeHousing forSkin(UiSkin.Context skin) {
        switch (V7ModuleSkinAssets.normalizeSkinId(skin)) {
            case "neko":
            case "nekonight":
                return DESK_CLOCK;
            case "scifi":
                return FLUSH;
            case "kraft":
                return BRASS;
            case "enamel":
                return ENAMEL;
            default:
                return INDUSTRIAL;
        }
    }

    void drawPanel(int w, int h) {
        drawPanel(w, h, null);
    }

    void drawPanel(int w, int h, UiSkin.Context skin) {
        int detailWidth = PixelDigitRenderer.bezelDetailWidth(w, h);
        switch (this) {
            case DESK_CLOCK:
                // Keep the brass fittings and footprint when the dial changes from tea glass to indigo.
                V7ModuleSkinAssets.Tokens night = PixelDigitRenderer.nightNeko(skin);
                if (night == null) {
                    PixelDigitRenderer
                        .drawPixelBevelBox(0, 0, w, h, 0xFF49321F, 0xFFE4D7B7, 0xFF88603A, 0xFFCCB791, true);
                    PixelDigitRenderer
                        .drawPixelBevelBox(3, 3, w - 6, h - 7, 0xFF604329, 0xFF977647, 0xFFE2C38B, glass, false);
                    GuiDraw.drawVerticalGradientRect(5, 5, w - 10, h - 11, 0xFF35251C, 0xFF211913);
                } else {
                    PixelDigitRenderer.drawPixelBevelBox(
                        0,
                        0,
                        w,
                        h,
                        night.outline,
                        night.bevelLight,
                        night.bevelDark,
                        night.surfaceBg,
                        true);
                    PixelDigitRenderer.drawPixelBevelBox(
                        3,
                        3,
                        w - 6,
                        h - 7,
                        night.outline,
                        night.bevelDark,
                        night.accent,
                        night.insetBg,
                        false);
                    GuiDraw.drawVerticalGradientRect(5, 5, w - 10, h - 11, night.chartBg, night.outline);
                }
                if (detailWidth >= 90) {
                    PixelDigitRenderer.drawPixelScrew(6, h / 2 - 1, pin, rim, socket);
                    PixelDigitRenderer.drawPixelScrew(w - 9, h / 2 - 1, pin, rim, socket);
                }
                int footInset = detailWidth / 5;
                GuiDraw.drawRect(footInset, h - 3, w - 2 * footInset, 1, rim);
                if (h >= 30) {
                    GuiDraw.drawRect(5, h - 2, 8, 2, socket);
                    GuiDraw.drawRect(w - 13, h - 2, 8, 2, socket);
                }
                break;
            case FLUSH:
                // The smoke glass sits level with the chassis. Only the two retaining clips protrude.
                PixelDigitRenderer.drawPixelBevelBox(0, 0, w, h, 0xFF101A24, 0xFF708596, 0xFF2A3947, glass, false);
                GuiDraw.drawVerticalGradientRect(2, 2, w - 4, h - 4, 0xFF213343, glass);
                int clip = Math.min(14, detailWidth / 7);
                GuiDraw.drawRect(3, 2, clip, 2, 0xFF7FA8B6);
                GuiDraw.drawRect(w - 3 - clip, h - 4, clip, 2, rim);
                break;
            case BRASS:
                // Edge clamps keep the removable instrument in a fibreboard panel.
                PixelDigitRenderer.drawPixelBevelBox(0, 0, w, h, 0xFF392A20, 0xFFB19B74, 0xFF65513B, 0xFF66503C, true);
                PixelDigitRenderer
                    .drawPixelBevelBox(4, 2, w - 8, h - 4, 0xFF2A201A, 0xFF533D2B, 0xFF9B805D, glass, false);
                for (int side = 0; side < 2; side++) {
                    int x = side == 0 ? 2 : w - 5;
                    GuiDraw.drawRect(x, 3, 3, h - 6, rim);
                    GuiDraw.drawRect(x, 3, 1, h - 6, pin);
                    PixelDigitRenderer.drawPixelScrew(x, h / 2 - 1, pin, rim, socket);
                }
                break;
            case ENAMEL:
                // The rolled panel is continuous between the individual gasketed apertures.
                PixelDigitRenderer.drawPixelBevelBox(0, 0, w, h, 0xFF495455, 0xFFCFD1C2, 0xFF87938E, 0xFFABB3A9, true);
                GuiDraw.drawVerticalGradientRect(3, 3, w - 6, h - 6, 0xFFA4AEA6, 0xFF848F89);
                break;
            default:
                break;
        }
    }

    void drawRail(int x, int y, int w, int pitch) {
        if (this == DESK_CLOCK || this == BRASS) {
            GuiDraw.drawRect(x - 1, y - 2, w + 2, 3, socket);
            GuiDraw.drawRect(x, y - 2, w, pitch, rim);
        } else if (this == FLUSH) {
            GuiDraw.drawRect(x, y - 1, w, 2, socket);
        }
    }

    void drawCover(int w, int h) {
        if (this != FLUSH) return;
        int detailWidth = PixelDigitRenderer.bezelDetailWidth(w, h);
        int left = (w - detailWidth) / 2;
        // One cover plate across the whole bank. The optical highlight stays above the live wire.
        GuiDraw.drawVerticalGradientRect(4, 3, w - 8, Math.min(6, h / 5), 0x315A8DA0, 0x005A8DA0);
        GuiDraw.drawRect(left + 5, 4, Math.max(4, detailWidth / 3 - 5), 1, 0x657593A1);
        GuiDraw.drawRect(left + detailWidth - detailWidth / 4, h - 4, detailWidth / 4 - 5, 1, 0x404E7385);
    }
}
