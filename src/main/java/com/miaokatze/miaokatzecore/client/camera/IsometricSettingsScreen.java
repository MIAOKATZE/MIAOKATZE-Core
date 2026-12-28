// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera;

import java.util.Locale;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

/** Vanilla handles focus, Escape, button input, resize and sounds. No container or server session. */
final class IsometricSettingsScreen extends GuiScreen {

    private static final int AUTO = 0, FOLLOW = 1, LIGHT = 2, SMOOTH = 3, ROTATE = 4, ZOOM = 5, MANUAL = 6, LOWER = 7,
        RAISE = 8, RESET = 9, EXIT = 10, BACK = 11;
    private static final int WIDTH = 304, HEIGHT = 224;

    private final IsometricPreferences prefs;
    private final Runnable apply, exit;
    private final GuiButton[] buttons = new GuiButton[12];
    private final String[] hints = new String[5];
    private int left, top;
    private String title, layer;

    IsometricSettingsScreen(IsometricPreferences prefs, Runnable apply, Runnable exit) {
        this.prefs = prefs;
        this.apply = apply;
        this.exit = exit;
    }

    private static String text(String key, Object... args) {
        return I18n.format("miaokatzecore.camera.iso." + key, args);
    }

    @Override
    public void initGui() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        title = text("title");
        for (int i = 0; i < hints.length; i++) hints[i] = text("hint." + i);
        for (int i = AUTO; i <= MANUAL; i++) button(i, 10 + i % 2 * 144, 26 + i / 2 * 24, 140, "");
        button(LOWER, 154, 98, 24, "-");
        button(RAISE, 270, 98, 24, "+");
        button(RESET, 10, 194, 90, text("reset"));
        button(EXIT, 104, 194, 94, text("exit"));
        button(BACK, 202, 194, 92, text("back"));
        refresh();
    }

    private void button(int id, int x, int y, int w, String label) {
        buttons[id] = new GuiButton(id, left + x, top + y, w, 20, label);
        buttonList.add(buttons[id]);
    }

    private static String state(String key, boolean value) {
        return text(key, I18n.format(value ? "options.on" : "options.off"));
    }

    private void refresh() {
        boolean manual = prefs.slice()
            .enabled();
        int y = prefs.slice()
            .maximumY() - 1;
        buttons[AUTO].enabled = !manual;
        buttons[AUTO].displayString = text(
            manual ? "paused"
                : "auto." + prefs.automatic()
                    .name()
                    .toLowerCase(Locale.ROOT));
        buttons[FOLLOW].displayString = state("follow", prefs.follow());
        buttons[LIGHT].displayString = state("light", prefs.light());
        buttons[SMOOTH].displayString = state("smooth", prefs.smooth());
        buttons[ROTATE].displayString = text("rotate", Math.round(prefs.rotateSpeed() * 100) + "%");
        buttons[ZOOM].displayString = text("zoom", Math.round(prefs.zoomSpeed() * 100) + "%");
        buttons[MANUAL].displayString = state("manual", manual);
        buttons[LOWER].enabled = manual && y > 0;
        buttons[RAISE].enabled = manual && y < 255;
        layer = manual ? text("top", y) : text("all");
        hints[4] = text(manual ? "shift" : "hint.4");
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (mc.currentScreen != this || button.id < 0 || button.id >= buttons.length || buttons[button.id] != button)
            return;
        switch (button.id) {
            case AUTO:
                prefs.nextAutomatic();
                break;
            case FOLLOW:
                prefs.toggleFollow();
                break;
            case LIGHT:
                prefs.toggleLight();
                break;
            case SMOOTH:
                prefs.toggleSmooth();
                break;
            case ROTATE:
                prefs.nextRotation();
                break;
            case ZOOM:
                prefs.nextZoom();
                break;
            case MANUAL:
                prefs.toggleSlice((int) Math.floor(mc.thePlayer.boundingBox.minY));
                break;
            case LOWER:
            case RAISE:
                prefs.shiftSlice((button.id == LOWER ? -1 : 1) * (isShiftKeyDown() ? 8 : 1));
                break;
            case RESET:
                prefs.defaults();
                break;
            case EXIT:
            case BACK:
                mc.displayGuiScreen(null);
                if (button.id == EXIT) exit.run();
                return;
        }
        apply.run();
        refresh();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawRect(left, top, left + WIDTH, top + HEIGHT, 0xf41b2029);
        drawRect(left, top, left + WIDTH, top + 2, 0xff65c6c2);
        drawCenteredString(fontRendererObj, title, left + WIDTH / 2, top + 10, 0xfff1f4f8);
        drawCenteredString(fontRendererObj, layer, left + 224, top + 104, 0xfff1f4f8);
        drawRect(left + 10, top + 125, left + WIDTH - 10, top + 126, 0xff394452);
        for (int i = 0; i < hints.length; i++) {
            drawString(fontRendererObj, hints[i], left + 12, top + 132 + i * 12, i == 0 ? 0xff83ded8 : 0xffccd4df);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void onGuiClosed() {
        prefs.flush();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
