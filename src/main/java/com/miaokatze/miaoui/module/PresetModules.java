// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.module;

import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.FontRenderer;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.widget.MiaoDisplay;
import com.miaokatze.miaoui.widget.MiaoDraw;

/** High-level V2 reusable preset modules crafted for authentic Minecraft pixel proportions. */
public final class PresetModules {

    private PresetModules() {}

    /** Compact chunky beveled readout plaque: icon + title + animated NumberRoll + pixel-stepped flow underline. */
    public static MiaoDisplay.MiaoCard readoutPlaque(UiSkin.Context skinCtx, String name, String title, String icon,
        String prefix, String suffix, DoubleSupplier value, DoubleSupplier loadFraction, Supplier<String> statusText,
        MiaoDisplay.StatusTone tone) {
        MiaoDisplay.MiaoCard card = new MiaoDisplay.MiaoCard(skinCtx);
        if (name != null) card.name(name);
        UiBehaviors.ResponsivePane body = new UiBehaviors.ResponsivePane();
        body.pos(0, 0)
            .sizeRel(1f, 1f);
        Widget<?> chrome = MiaoDraw.canvas((context, w, h, widgetTheme) -> {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            MiaoDraw.drawTintedIcon(skin, context, icon, 6, 5, 10, pal.iconTintAccent(), widgetTheme);
            String status = statusText.get();
            FontRenderer font = com.cleanroommc.modularui.drawable.text.TextRenderer.getFontRenderer();
            int statusW = status == null ? 0 : Math.min(40, font.getStringWidth(status) + 3);
            int statusX = w - statusW - 6;
            UiBehaviors.drawFittedSingleLine(
                title,
                19,
                4,
                statusX - 22,
                11,
                pal.textLabel(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft,
                false);
            int dotColor;
            switch (tone) {
                case ONLINE:
                    dotColor = pal.statusOnline();
                    break;
                case WARN:
                    dotColor = pal.statusWarn();
                    break;
                case ERROR:
                    dotColor = pal.statusError();
                    break;
                case INFO:
                    dotColor = pal.statusInfo();
                    break;
                case ACCENT:
                    dotColor = pal.textAccent();
                    break;
                default:
                    throw new AssertionError();
            }
            UiBehaviors.drawFittedSingleLine(
                status,
                statusX,
                4,
                statusW,
                11,
                dotColor,
                pal.textShadowOnSurface(),
                Alignment.CenterRight,
                false);
            int barY = h - (h < 36 ? 5 : 7);
            GuiDraw.drawRect(6, barY, Math.max(8, w - 12), 3, pal.scrollBorder());
            UiShaders.drawFlowBar(
                6,
                barY,
                Math.max(8, w - 12),
                3,
                (float) Math.max(0.0, Math.min(1.0, loadFraction.getAsDouble())),
                pal.progressA(),
                pal.progressB(),
                pal.progressHighlight(),
                skin);
        });
        MiaoDisplay.MiaoNumberRoll roll = new MiaoDisplay.MiaoNumberRoll(skinCtx, prefix, suffix, value);
        body.child(chrome)
            .child(roll);
        body.layout((w, h) -> {
            UiBehaviors.place(chrome, 0, 0, w, h);
            UiBehaviors.place(roll, 7, h < 36 ? 15 : 17, Math.max(20, w - 14), 12);
        });
        card.child(body);
        return card;
    }

    /** Aligned settings form row (inspired by GTNLLib SettingControls, upgraded with skin-aware descriptions). */
    public static ParentWidget<?> settingRow(UiSkin.Context skinCtx, String title, String desc, int labelWidth,
        IWidget control, int rowWidth, int rowHeight) {
        ParentWidget<?> row = new ParentWidget<>().size(rowWidth, rowHeight);
        row.child(MiaoDraw.canvas((context, w, h, widgetTheme) -> {
            UiSkin.UiPalette pal = skinCtx.skin()
                .palette();
            UiBehaviors.drawFittedSingleLine(
                title,
                4,
                2,
                w - 8,
                11,
                pal.textBody(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
            if (desc != null && !desc.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    desc,
                    4,
                    13,
                    w - 8,
                    10,
                    pal.textMuted(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
            }
            GuiDraw.drawRect(2, h - 1, Math.max(4, row.getArea().width - 4), 1, Motion.withAlpha(pal.divider(), 0.45f));
        })
            .pos(0, 0)
            .size(labelWidth, rowHeight));
        row.child(control);
        return row;
    }
}
