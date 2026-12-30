// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.IViewportStack;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.miaokatze.miaokatzecore.MiaokatzeCore;
import com.miaokatze.miaoui.skin.BuiltinSkins;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.skin.V8Skins;

import codegt.mui2.v7.modules.DomainIconButton;
import codegt.mui2.v7.modules.DomainIconButton.KeyTone;

/** Local, live settings using the same Neko controls as the blueprint camera. */
final class IsometricSettingsScreen extends ModularScreen {

    private static final int WIDTH = 304, HEIGHT = 230;
    private static final BooleanSupplier ALWAYS = () -> true;

    private final UiSkin.Context skin = new UiSkin.Context(V8Skins.of(BuiltinSkins.NEKO));
    private final IsometricPreferences prefs;
    private final Runnable apply;
    private String automatic, follow, light, smooth, rotate, zoom, manual, layer, shortcuts;

    IsometricSettingsScreen(IsometricPreferences prefs, Runnable apply, Runnable exit) {
        super(MiaokatzeCore.MODID, new SettingsPanel());
        this.prefs = prefs;
        this.apply = apply;
        pausesGame(false);
        skin.attachScreen(this);
        UiSkin.UiPalette ink = skin.skin()
            .palette();
        ModularPanel panel = getMainPanel();
        panel.background(
            skin.skin()
                .surfaces()
                .panelBackground());
        panel.child(
            UiSkin.Icons.get("paw")
                .withColorOverride(ink.iconTintAccent())
                .asWidget()
                .pos(14, 12)
                .size(12));
        label(IKey.str(text("title")), 36, 9, WIDTH - 48, 18, ink.textTitle(), Alignment.CenterLeft);
        divider(31);
        refresh();
        option(14, 37, 136, () -> automatic, () -> !slicing(), prefs::nextAutomatic);
        option(154, 37, 136, () -> follow, ALWAYS, prefs::toggleFollow);
        option(14, 60, 136, () -> light, ALWAYS, prefs::toggleLight);
        option(154, 60, 136, () -> smooth, ALWAYS, prefs::toggleSmooth);
        option(14, 83, 136, () -> rotate, ALWAYS, prefs::nextRotation);
        option(154, 83, 136, () -> zoom, ALWAYS, prefs::nextZoom);
        option(
            14,
            106,
            136,
            () -> manual,
            ALWAYS,
            () -> prefs.toggleSlice((int) Math.floor(Minecraft.getMinecraft().thePlayer.boundingBox.minY)));
        option(154, 106, 24, () -> "-", () -> slicing() && top() > 0, () -> shift(-1));
        label(IKey.dynamic(() -> layer), 180, 106, 84, 20, ink.textBody(), Alignment.Center);
        option(266, 106, 24, () -> "+", () -> slicing() && top() < 255, () -> shift(1));
        divider(131);
        for (int i = 0; i < 4; i++) {
            label(
                IKey.str(text("hint." + i)),
                14,
                135 + 12 * i,
                276,
                12,
                i == 0 ? ink.textTitle() : ink.textMuted(),
                Alignment.CenterLeft);
        }
        label(IKey.dynamic(() -> shortcuts), 14, 183, 276, 12, ink.textMuted(), Alignment.CenterLeft);
        option(14, 200, 90, constant("reset"), ALWAYS, prefs::defaults);
        button(107, 200, 90, constant("exit"), ALWAYS, KeyTone.STANDARD, () -> {
            close();
            exit.run();
        });
        button(200, 200, 90, constant("back"), ALWAYS, KeyTone.PRIMARY, this::close);
    }

    private static String text(String key, Object... args) {
        return I18n.format("miaokatzecore.camera.iso." + key, args);
    }

    private static Supplier<String> constant(String key) {
        String value = text(key);
        return () -> value;
    }

    private static String state(String key, boolean value) {
        return text(key, I18n.format(value ? "options.on" : "options.off"));
    }

    private boolean slicing() {
        return prefs.slice()
            .enabled();
    }

    private int top() {
        return prefs.slice()
            .maximumY() - 1;
    }

    private void shift(int step) {
        prefs.shiftSlice(step * (GuiScreen.isShiftKeyDown() ? 8 : 1));
    }

    // Native overlays read these labels every frame. Format only on entry and changes.
    private void refresh() {
        boolean cut = slicing();
        automatic = text(
            cut ? "paused"
                : "auto." + prefs.automatic()
                    .name()
                    .toLowerCase(Locale.ROOT));
        follow = state("follow", prefs.follow());
        light = state("light", prefs.light());
        smooth = state("smooth", prefs.smooth());
        rotate = text("rotate", Math.round(prefs.rotateSpeed() * 100) + "%");
        zoom = text("zoom", Math.round(prefs.zoomSpeed() * 100) + "%");
        manual = state("manual", cut);
        layer = cut ? text("top", top()) : text("all");
        shortcuts = text(cut ? "shift" : "hint.4");
    }

    private void divider(int y) {
        getMainPanel().child(
            new Rectangle().color(
                skin.skin()
                    .palette()
                    .divider())
                .asWidget()
                .pos(12, y)
                .size(WIDTH - 24, 1));
    }

    private void label(IKey key, int x, int y, int width, int height, int color, Alignment align) {
        getMainPanel().child(
            key.color(color)
                .shadow(false)
                .asWidget()
                .textAlign(align)
                .pos(x, y)
                .size(width, height));
    }

    private void option(int x, int y, int width, Supplier<String> label, BooleanSupplier active, Runnable change) {
        button(x, y, width, label, active, KeyTone.STANDARD, () -> {
            change.run();
            apply.run();
            refresh();
        });
    }

    private void button(int x, int y, int width, Supplier<String> label, BooleanSupplier active, KeyTone tone,
        Runnable action) {
        // MUI hides disabled widgets. Keep unavailable controls visible and guard their actions instead.
        ButtonWidget<?> button = new ButtonWidget<>();
        DomainIconButton.skinNative(skin, button, label, active, null, tone);
        getMainPanel().child(
            button.pos(x, y)
                .size(width, 20)
                .onMousePressed(mouse -> {
                    if (mouse != 0 || !active.getAsBoolean() || !isActive()) return false;
                    action.run();
                    return true;
                }));
    }

    @Override
    public void onClose() {
        prefs.flush();
        super.onClose();
    }

    private static final class SettingsPanel extends ModularPanel {

        SettingsPanel() {
            super("miaokatzecore_isometric");
            size(WIDTH, HEIGHT);
        }

        @Override
        public void transform(IViewportStack stack) {
            // Scale the panel and hit testing together on small GUI viewports.
            int width = getScreen().getScreenArea().width;
            int height = getScreen().getScreenArea().height;
            float scale = Math.min(1f, Math.min(width / (float) WIDTH, height / (float) HEIGHT));
            stack.translate((width - WIDTH * scale) / 2f, (height - HEIGHT * scale) / 2f);
            stack.scale(scale, scale);
        }
    }
}
