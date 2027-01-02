// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiScreen;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.PanelManager;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Interactive form controls: MiaoSwitch, MiaoCheckbox, MiaoSegmentedControl, MiaoStepSlider, MiaoDropdown,
 * MiaoNumberStepper.
 */
public final class MiaoControls {

    private MiaoControls() {}

    /** Smooth animated toggle switch (renders embossed golden paw-pad knob on Neko, material studs on others). */
    public static final class MiaoSwitch extends Widget<MiaoSwitch> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final BooleanSupplier getter;
        private final Consumer<Boolean> setter;
        private final UiBehaviors.Availability availability = new UiBehaviors.Availability();
        private final Motion.AnimatedFloat knobAnim;

        public MiaoSwitch(UiSkin.Context skinCtx, BooleanSupplier getter, Consumer<Boolean> setter) {
            this.skinCtx = skinCtx;
            this.getter = getter;
            this.setter = setter;
            this.knobAnim = new Motion.AnimatedFloat(getter.getAsBoolean() ? 1f : 0f, 55f);
            size(28, 14);
        }

        public MiaoSwitch availableIf(BooleanSupplier predicate) {
            availability.set(predicate);
            return this;
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            if (!availability.isAvailable()) return Result.STOP;
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            knobAnim.setTarget(next ? 1f : 0f);
            return Result.SUCCESS;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            boolean on = getter.getAsBoolean();
            knobAnim.setTarget(on ? 1f : 0f);
            float t = Motion.easeOutCubic(knobAnim.sample());
            int w = getArea().width;
            int h = getArea().height;

            (on ? skin.surfaces()
                .switchTrackOn()
                : skin.surfaces()
                    .switchTrackOff()).draw(context, 0, 0, w, h, widgetTheme);
            if (on && availability.isAvailable()) {
                UiShaders.drawGlowBorder(0, 0, w, h, 1.0f, 0.55f, skin);
            }
            int knobSize = Math.min(12, h - 2);
            int kx = Math.round(Motion.lerp(1f, w - knobSize - 1f, t));
            int ky = (h - knobSize) / 2;
            skin.surfaces()
                .switchKnob()
                .draw(context, kx, ky, knobSize, knobSize, widgetTheme);
            if (isHovering() && availability.isAvailable()) {
                UiShaders.drawButtonSheen(kx, ky, knobSize, knobSize, 0.7f, 0f, false, skin);
            }
        }
    }

    /** Crisp animated checkbox with optional label. */
    public static final class MiaoCheckbox extends Widget<MiaoCheckbox> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final String label;
        private final BooleanSupplier getter;
        private final Consumer<Boolean> setter;
        private final Motion.AnimatedFloat checkAnim;

        public MiaoCheckbox(UiSkin.Context skinCtx, String label, BooleanSupplier getter, Consumer<Boolean> setter) {
            this.skinCtx = skinCtx;
            this.label = label;
            this.getter = getter;
            this.setter = setter;
            this.checkAnim = new Motion.AnimatedFloat(getter.getAsBoolean() ? 1f : 0f, 50f);
            height(16);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            checkAnim.setTarget(next ? 1f : 0f);
            return Result.SUCCESS;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            boolean on = getter.getAsBoolean();
            checkAnim.setTarget(on ? 1f : 0f);
            float t = checkAnim.sample();
            int h = getArea().height;
            int box = 12;
            int by = (h - box) / 2;

            (isHovering() ? skin.surfaces()
                .inputFocus()
                : skin.surfaces()
                    .input()).draw(context, 0, by, box, box, widgetTheme);
            if (t > 0.05f) {
                int fillColor = Motion.withAlpha(pal.textAccent(), t);
                GuiDraw.drawRect(2, by + 2, box - 4, box - 4, fillColor);
                MiaoDraw.drawTintedIcon(
                    skin,
                    context,
                    skin.decor()
                        .cutePawMotif() ? "paw" : "check",
                    1,
                    by + 1,
                    10,
                    Motion.withAlpha(pal.textOnPrimary(), t),
                    widgetTheme);
            }
            UiBehaviors.drawFittedSingleLine(
                label,
                box + 5,
                0,
                Math.max(4, getArea().width - box - 6),
                h,
                isHovering() ? pal.textTitle() : pal.textBody(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
        }
    }

    /** Segmented pill selector with smoothly sliding glowing selection indicator (used for 5-skin switcher!). */
    public static final class MiaoSegmentedControl extends ParentWidget<MiaoSegmentedControl>
        implements com.cleanroommc.modularui.api.layout.ILayoutWidget, UiBehaviors.TopDownLayout {

        private final UiSkin.Context skinCtx;
        private final List<MiaoButton> buttons = new ArrayList<>();
        private final IntSupplier getter;
        private final IntConsumer setter;
        private final Motion.AnimatedFloat slideIdx;

        public MiaoSegmentedControl(UiSkin.Context skinCtx, IntSupplier getter, IntConsumer setter) {
            this.skinCtx = skinCtx;
            this.getter = getter;
            this.setter = setter;
            this.slideIdx = new Motion.AnimatedFloat(getter.getAsInt(), 65f);
            height(20);
        }

        public MiaoSegmentedControl option(String widgetName, String label, String icon) {
            return dynamicOption(widgetName, () -> label == null ? "" : label, icon);
        }

        public MiaoSegmentedControl dynamicOption(String widgetName, Supplier<String> label, String icon) {
            int idx = buttons.size();
            MiaoButton btn = new MiaoButton(skinCtx).variant(MiaoButton.Variant.GHOST)
                .label(label)
                .icon(icon)
                .selectedIf(() -> getter.getAsInt() == idx)
                .action(() -> {
                    setter.accept(idx);
                    slideIdx.setTarget(idx);
                });
            if (widgetName != null && !widgetName.isEmpty()) btn.name(widgetName);
            buttons.add(btn);
            child(btn);
            return this;
        }

        @Override
        public void applyTopDownLayout(int width, int height) {
            int count = buttons.size();
            if (count == 0 || width <= 4 || height <= 4) return;
            int w = Math.max(20, width - 4);
            int h = Math.max(12, height - 4);
            int each = Math.max(16, w / count);
            for (int i = 0; i < count; i++) {
                int bx = 2 + i * each;
                int bw = (i == count - 1) ? Math.max(16, width - 2 - bx) : each;
                UiBehaviors.place(buttons.get(i), bx, 2, bw, h);
            }
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetTheme);
            int count = buttons.size();
            if (count > 0) {
                int active = Math.max(0, Math.min(count - 1, getter.getAsInt()));
                slideIdx.setTarget(active);
                float pos = slideIdx.sample();
                int innerW = Math.max(1, w - 4);
                float slotW = innerW / (float) count;
                int sx = Math.round(2 + pos * slotW);
                int sw = Math.max(8, Math.round(slotW));
                skin.surfaces()
                    .buttonSelected()
                    .draw(context, sx, 2, sw, Math.max(4, h - 4), widgetTheme);
                UiShaders.drawTabIndicator(sx + 3, h - 4, Math.max(4, sw - 6), 2, true, skin);
            }
        }
    }

    /** Precision slider with milestone snapping, GLSL flowing fill track, hover wheel guard and live value readout. */
    public static final class MiaoStepSlider extends Widget<MiaoStepSlider> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final double min;
        private final double max;
        private final double step;
        private final String suffix;
        private final DoubleSupplier getter;
        private final DoubleConsumer setter;
        private final UiBehaviors.HoverWheelStep wheel = new UiBehaviors.HoverWheelStep();
        private final Motion.AnimatedFloat visualFraction;
        private boolean dragging;

        public MiaoStepSlider(UiSkin.Context skinCtx, double min, double max, double step, String suffix,
            DoubleSupplier getter, DoubleConsumer setter) {
            this.skinCtx = skinCtx;
            this.min = min;
            this.max = Math.max(min + 0.0001, max);
            this.step = Math.max(0.0001, step);
            this.suffix = suffix == null ? "" : suffix;
            this.getter = getter;
            this.setter = setter;
            this.visualFraction = new Motion.AnimatedFloat((float) fraction(getter.getAsDouble()), 50f);
            this.wheel.setEnabled(true);
            height(18);
        }

        private double fraction(double val) {
            return Math.max(0.0, Math.min(1.0, (val - min) / (max - min)));
        }

        private void applyFraction(double frac) {
            double raw = min + Math.max(0.0, Math.min(1.0, frac)) * (max - min);
            double snapped = Math.round((raw - min) / step) * step + min;
            snapped = Math.max(min, Math.min(max, snapped));
            setter.accept(snapped);
            visualFraction.setTarget((float) fraction(snapped));
        }

        private void updateFromMouse() {
            int trackW = Math.max(16, getArea().width - 44);
            int relX = getContext().getMouseX() - getArea().x - 4;
            applyFraction(relX / (double) Math.max(1, trackW));
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            dragging = true;
            updateFromMouse();
            return Result.SUCCESS;
        }

        @Override
        public void onMouseDrag(int mouseButton, long timeSinceClick) {
            if (dragging && mouseButton == 0) updateFromMouse();
        }

        @Override
        public boolean onMouseRelease(int mouseButton) {
            dragging = false;
            return true;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (!wheel.shouldHandle(isHovering(), true)) return false;
            double delta = (scrollDirection == UpOrDown.UP ? step : -step);
            double next = Math.max(min, Math.min(max, getter.getAsDouble() + delta));
            setter.accept(next);
            visualFraction.setTarget((float) fraction(next));
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int trackW = Math.max(20, w - 42);
            int trackY = (h - 8) / 2;

            double current = getter.getAsDouble();
            visualFraction.setTarget((float) fraction(current));
            float f = visualFraction.sample();

            skin.surfaces()
                .progressTrack()
                .draw(context, 0, trackY, trackW, 8, widgetTheme);
            UiShaders.drawFlowBar(
                2,
                trackY + 2,
                Math.max(2, trackW - 4),
                4,
                f,
                pal.progressA(),
                pal.progressB(),
                pal.progressHighlight(),
                skin);

            int knobSize = isHovering() || dragging ? 12 : 10;
            int kx = Math.round(Motion.lerp(0f, trackW - knobSize, f));
            int ky = (h - knobSize) / 2;
            skin.surfaces()
                .switchKnob()
                .draw(context, kx, ky, knobSize, knobSize, widgetTheme);
            if (isHovering() || dragging) {
                UiShaders.drawGlowBorder(kx, ky, knobSize, knobSize, 1.0f, 0.85f, skin);
            }

            String text = (Math.abs(current - Math.round(current)) < 0.01 ? String.valueOf(Math.round(current))
                : String.format("%.2f", current)) + suffix;
            UiBehaviors.drawFittedSingleLine(
                text,
                trackW + 4,
                0,
                Math.max(10, w - trackW - 4),
                h,
                pal.textAccent(),
                pal.textShadowOnSurface(),
                Alignment.CenterRight);
        }
    }

    /**
     * True Popup-Menu Dropdown (opens a real skinned ModularPanel popup directly beneath the trigger,
     * with individually clickable options, Esc/outside-click cancel & restore, plus wheel quick-step).
     */
    public static final class MiaoDropdown extends Widget<MiaoDropdown> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final List<String> options;
        private final List<String> icons;
        private final IntSupplier getter;
        private final IntConsumer setter;
        private final UiBehaviors.HoverWheelStep wheel = new UiBehaviors.HoverWheelStep();
        private final Motion.AnimatedFloat hoverAnim = new Motion.AnimatedFloat(0f, 65f);
        private com.cleanroommc.modularui.screen.ModularPanel openPopup;

        public MiaoDropdown(UiSkin.Context skinCtx, List<String> options, List<String> icons, IntSupplier getter,
            IntConsumer setter) {
            this.skinCtx = skinCtx;
            this.options = options;
            this.icons = icons;
            this.getter = getter;
            this.setter = setter;
            this.wheel.setEnabled(true);
            height(20);
        }

        public boolean isPopupOpen() {
            return openPopup != null && openPopup.isOpen();
        }

        public void closePopup() {
            if (openPopup != null && openPopup.isOpen()) {
                openPopup.closeIfOpen();
            }
            openPopup = null;
        }

        private void step(int delta) {
            if (options.isEmpty()) return;
            int next = Math.floorMod(getter.getAsInt() + delta, options.size());
            setter.accept(next);
        }

        private void togglePopup() {
            if (options.isEmpty()) return;
            if (isPopupOpen()) {
                closePopup();
                return;
            }
            PanelManager mgr = getScreen().getPanelManager();
            int popW = Math.max(84, getArea().width);
            int rowH = 16;
            int popH = Math.min(116, options.size() * rowH + 6);
            int px = getArea().x;
            int py = getArea().y + getArea().height + 1;
            int screenH = getScreen().getScreenArea().height;
            if (py + popH > screenH - 4) {
                py = Math.max(4, getArea().y - popH - 1);
            }
            String baseName = (getName() == null || getName().isEmpty()) ? "miao_dropdown" : getName();
            com.cleanroommc.modularui.screen.ModularPanel popup = new com.cleanroommc.modularui.screen.ModularPanel(
                baseName + "_popup") {

                @Override
                public boolean closeOnOutOfBoundsClick() {
                    return true;
                }

                @Override
                public boolean onKeyPressed(char typedChar, int keyCode) {
                    if (keyCode == 1) {
                        closePopup();
                        return true;
                    }
                    return super.onKeyPressed(typedChar, keyCode);
                }
            };
            popup.pos(px, py)
                .size(popW, popH);
            popup.background((ctx, x, y, w, h, theme) -> {
                UiSkin skin = skinCtx.skin();
                skin.surfaces()
                    .card()
                    .draw(ctx, x, y, w, h, theme);
                UiShaders.drawGlowBorder(x, y, w, h, 1.0f, 0.72f, skin);
            });
            for (int i = 0; i < options.size(); i++) {
                final int idx = i;
                String optIcon = (icons != null && i < icons.size()) ? icons.get(i) : null;
                MiaoButton item = new MiaoButton(skinCtx).variant(MiaoButton.Variant.ROW)
                    .icon(optIcon)
                    .label(options.get(i))
                    .selectedIf(() -> getter.getAsInt() == idx)
                    .action(() -> {
                        setter.accept(idx);
                        closePopup();
                    })
                    .name(baseName + "_opt_" + i);
                item.pos(3, 3 + i * rowH)
                    .size(popW - 6, rowH);
                popup.child(item);
            }
            this.openPopup = popup;
            mgr.openPanel(popup, null);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton == 0) {
                togglePopup();
                return Result.SUCCESS;
            }
            if (mouseButton == 1) {
                closePopup();
                step(-1);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (!wheel.shouldHandle(isHovering(), true)) return false;
            step(scrollDirection == UpOrDown.UP ? -1 : 1);
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            boolean open = isPopupOpen();
            hoverAnim.setTarget((isHovering() || open) ? 1f : 0f);
            float hv = hoverAnim.sample();

            (open ? skin.surfaces()
                .buttonSelected()
                : (isHovering() ? skin.surfaces()
                    .buttonHover()
                    : skin.surfaces()
                        .buttonNormal())).draw(context, 0, 0, w, h, widgetTheme);
            UiShaders.drawButtonSheen(0, 0, w, h, hv, 0f, false, skin);
            if (open) {
                UiShaders.drawGlowBorder(0, 0, w, h, 1.0f, 0.85f, skin);
            }

            int idx = options.isEmpty() ? 0 : Math.max(0, Math.min(options.size() - 1, getter.getAsInt()));
            String label = options.isEmpty() ? "-" : options.get(idx);
            String icon = (icons != null && idx < icons.size()) ? icons.get(idx) : null;

            int left = 6;
            if (icon != null && !icon.isEmpty()) {
                MiaoDraw.drawTintedIcon(skin, context, icon, left, (h - 10) / 2, 10, pal.iconTintAccent(), widgetTheme);
                left += 14;
            }
            UiBehaviors.drawFittedSingleLine(
                label,
                left,
                0,
                Math.max(8, w - left - 18),
                h,
                pal.textOnButton(),
                pal.textShadowOnButton(),
                Alignment.CenterLeft);
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                open ? "arrow_up" : "chevron_down",
                w - 14,
                (h - 10) / 2,
                10,
                pal.iconTintOnButton(),
                widgetTheme);
        }
    }

    /**
     * Number stepper with arithmetic expression support (+ - * / k/m), Shift x10 step, hover wheel and right-click
     * reset.
     */
    public static final class MiaoNumberStepper extends ParentWidget<MiaoNumberStepper>
        implements Interactable, com.cleanroommc.modularui.api.layout.ILayoutWidget, UiBehaviors.TopDownLayout {

        private final UiSkin.Context skinCtx;
        private final double min;
        private final double max;
        private final double step;
        private final double defaultValue;
        private final DoubleSupplier getter;
        private final DoubleConsumer setter;
        private final MiaoButton minusBtn;
        private final MiaoButton plusBtn;
        private final MiaoButton resetBtn;
        private final MiaoNavigation.MiaoTextField field;
        private final UiBehaviors.HoverWheelStep wheel = new UiBehaviors.HoverWheelStep();
        private boolean invalid;

        public MiaoNumberStepper(UiSkin.Context skinCtx, double min, double max, double step, double defaultValue,
            DoubleSupplier getter, DoubleConsumer setter) {
            this.skinCtx = skinCtx;
            this.min = min;
            this.max = max;
            this.step = step;
            this.defaultValue = defaultValue;
            this.getter = getter;
            this.setter = setter;
            this.wheel.setEnabled(true);
            height(20);

            this.minusBtn = new MiaoButton(skinCtx).variant(MiaoButton.Variant.ICON)
                .icon("minus")
                .action(() -> nudge(-1));
            this.plusBtn = new MiaoButton(skinCtx).variant(MiaoButton.Variant.ICON)
                .icon("plus")
                .action(() -> nudge(1));
            this.resetBtn = new MiaoButton(skinCtx).variant(MiaoButton.Variant.ICON)
                .icon("reset")
                .action(() -> commit(defaultValue));
            this.field = new MiaoNavigation.MiaoTextField(
                skinCtx,
                format(getter.getAsDouble()),
                MiaoI18n.tr("miaoui.showcase.control.number"),
                raw -> {
                    try {
                        double parsed = UiBehaviors.evaluateExpression(raw);
                        invalid = false;
                        commit(parsed);
                    } catch (IllegalArgumentException ignored) {
                        invalid = true;
                    }
                });
            child(minusBtn).child(field)
                .child(plusBtn)
                .child(resetBtn);
        }

        public MiaoNumberStepper controlNames(String prefix) {
            minusBtn.name(prefix + "_minus");
            field.name(prefix + "_field");
            plusBtn.name(prefix + "_plus");
            resetBtn.name(prefix + "_reset");
            return this;
        }

        private void nudge(int dir) {
            double mul = GuiScreen.isShiftKeyDown() ? 10.0 : 1.0;
            commit(getter.getAsDouble() + dir * step * mul);
        }

        private void commit(double value) {
            double clamped = Math.max(min, Math.min(max, value));
            invalid = false;
            setter.accept(clamped);
            field.setTextSilent(format(clamped));
        }

        private static String format(double v) {
            return Math.abs(v - Math.round(v)) < 0.005 ? String.valueOf(Math.round(v)) : String.format("%.2f", v);
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            if (w <= 20 || h <= 6) return;
            int btn = Math.min(18, h);
            UiBehaviors.place(minusBtn, 0, 0, btn, h);
            UiBehaviors.place(resetBtn, w - btn, 0, btn, h);
            UiBehaviors.place(plusBtn, w - btn * 2 - 2, 0, btn, h);
            UiBehaviors.place(field, btn + 2, 0, Math.max(24, w - btn * 3 - 6), h);
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (!wheel.shouldHandle(isHovering(), true)) return false;
            nudge(scrollDirection == UpOrDown.UP ? 1 : -1);
            return true;
        }

        @Override
        public void drawOverlay(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            if (invalid) {
                GuiDraw.drawBorderInsideXYWH(
                    field.getArea().rx,
                    field.getArea().ry,
                    field.getArea().width,
                    field.getArea().height,
                    skinCtx.skin()
                        .palette()
                        .statusError());
            }
        }
    }

    /**
     * GTMB-style compact horizontal square icon button toolbar with visual group separators.
     * Supports TOOL_SQUARE actions and TOOL_TOGGLE latching switches with optional corner hotkey badges.
     */
    public static final class MiaoToolBar extends ParentWidget<MiaoToolBar>
        implements com.cleanroommc.modularui.api.layout.ILayoutWidget, UiBehaviors.TopDownLayout {

        private static final class Entry {

            private final MiaoButton button;
            private final boolean separator;

            private Entry(MiaoButton button, boolean separator) {
                this.button = button;
                this.separator = separator;
            }

            MiaoButton button() {
                return button;
            }

            boolean separator() {
                return separator;
            }
        }

        private final UiSkin.Context skinCtx;
        private final List<Entry> entries = new ArrayList<>();
        private int buttonSize = 18;

        public MiaoToolBar(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
            height(22);
        }

        public MiaoToolBar buttonSize(int px) {
            this.buttonSize = Math.max(14, px);
            return this;
        }

        public MiaoToolBar addAction(String name, String icon, String hotkey, Runnable action) {
            MiaoButton b = new MiaoButton(skinCtx).variant(MiaoButton.Variant.TOOL_SQUARE)
                .icon(icon)
                .hotkey(hotkey)
                .action(action);
            if (name != null) b.name(name);
            entries.add(new Entry(b, false));
            child(b);
            return this;
        }

        public MiaoToolBar addToggle(String name, String icon, String hotkey, BooleanSupplier active,
            Runnable onToggle) {
            MiaoButton b = new MiaoButton(skinCtx).variant(MiaoButton.Variant.TOOL_TOGGLE)
                .icon(icon)
                .hotkey(hotkey)
                .selectedIf(active)
                .action(onToggle);
            if (name != null) b.name(name);
            entries.add(new Entry(b, false));
            child(b);
            return this;
        }

        public MiaoToolBar addSeparator() {
            entries.add(new Entry(null, true));
            return this;
        }

        private boolean useCompactSpacing(int width, int size) {
            int buttons = getChildren().size();
            int separators = entries.size() - buttons;
            return 6 + buttons * (size + 2) + separators * 5 > width;
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            if (w <= 10 || h <= 10) return;
            int sz = Math.min(buttonSize, Math.max(14, h - 4));
            boolean compact = useCompactSpacing(w, sz);
            if (compact) sz = Math.min(sz, 14);
            int y = (h - sz) / 2;
            int x = 3;
            for (Entry e : entries) {
                if (e.separator()) {
                    x += compact ? 3 : 5;
                } else {
                    UiBehaviors.place(e.button(), x, y, sz, sz);
                    x += sz + (compact ? 1 : 2);
                }
            }
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            int sz = Math.min(buttonSize, Math.max(14, h - 4));
            boolean compact = useCompactSpacing(w, sz);
            if (compact) sz = Math.min(sz, 14);
            int x = 3;
            int divCol = skin.palette()
                .divider();
            for (Entry e : entries) {
                if (e.separator()) {
                    GuiDraw.drawRect(x + 1, 4, 1, Math.max(2, h - 8), divCol);
                    x += compact ? 3 : 5;
                } else {
                    x += sz + (compact ? 1 : 2);
                }
            }
        }
    }

    /** Pixel color / voltage-tier swatch selector with beveled squares and glowing active ring. */
    public static final class MiaoSwatchPicker extends Widget<MiaoSwatchPicker> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final int[] colors;
        private final String[] names;
        private final IntSupplier getter;
        private final IntConsumer setter;

        public MiaoSwatchPicker(UiSkin.Context skinCtx, int[] colors, String[] names, IntSupplier getter,
            IntConsumer setter) {
            this.skinCtx = skinCtx;
            this.colors = colors;
            this.names = names;
            this.getter = getter;
            this.setter = setter;
            height(18);
        }

        private int swatchPitch(int width) {
            return Math.max(1, Math.min(16, (width - 45) / Math.max(1, colors.length)));
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0 || colors.length == 0) return Result.IGNORE;
            int relX = getContext().getMouseX() - 3;
            int idx = relX / swatchPitch(getArea().width);
            if (relX >= 0 && idx < colors.length) {
                setter.accept(idx);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            int active = Math.max(0, Math.min(colors.length - 1, getter.getAsInt()));
            int pitch = swatchPitch(w);
            int swatchSize = Math.min(12, pitch - 2);
            if (swatchSize < 3 || colors.length == 0) return;
            int sy = (h - swatchSize) / 2;
            for (int i = 0; i < colors.length; i++) {
                int sx = 3 + i * pitch;
                GuiDraw.drawRect(sx, sy, swatchSize, swatchSize, colors[i]);
                GuiDraw.drawBorderInsideXYWH(sx, sy, swatchSize, swatchSize, 0x99000000);
                GuiDraw.drawRect(sx + 1, sy + 1, swatchSize - 2, 1, 0x55FFFFFF);
                if (i == active) {
                    UiShaders.drawGlowBorder(sx - 1, sy - 1, swatchSize + 2, swatchSize + 2, 1.0f, 1.0f, skin);
                }
            }
            String label = (names != null && active < names.length) ? names[active] : ("#" + active);
            int labelX = Math.max(3 + colors.length * pitch + 1, w - 46);
            UiBehaviors.drawFittedSingleLine(
                label,
                labelX,
                0,
                w - labelX - 3,
                h,
                pal.textAccent(),
                pal.textShadowOnSurface(),
                Alignment.CenterRight,
                false);
        }
    }

    /** Exclusive pixel radio group with skin-adapted radio pips (gold dot / hex nut / brass stud / crystal). */
    public static final class MiaoRadioGroup extends Widget<MiaoRadioGroup> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final List<String> options;
        private final IntSupplier getter;
        private final IntConsumer setter;

        public MiaoRadioGroup(UiSkin.Context skinCtx, List<String> options, IntSupplier getter, IntConsumer setter) {
            this.skinCtx = skinCtx;
            this.options = options;
            this.getter = getter;
            this.setter = setter;
            height(16);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0 || options.isEmpty()) return Result.IGNORE;
            int each = Math.max(20, getArea().width / options.size());
            int idx = (getContext().getMouseX() - getArea().x) / each;
            if (idx >= 0 && idx < options.size()) {
                setter.accept(idx);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            if (options.isEmpty()) return;
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int active = Math.max(0, Math.min(options.size() - 1, getter.getAsInt()));
            int each = Math.max(24, w / options.size());
            int by = (h - 10) / 2;
            for (int i = 0; i < options.size(); i++) {
                int ox = i * each;
                skin.surfaces()
                    .input()
                    .draw(context, ox, by, 10, 10, widgetThemeEntry.getTheme());
                if (i == active) {
                    GuiDraw.drawRect(ox + 2, by + 2, 6, 6, pal.textAccent());
                    GuiDraw.drawRect(ox + 3, by + 3, 2, 2, 0xCCFFFFFF);
                }
                UiBehaviors.drawFittedSingleLine(
                    options.get(i),
                    ox + 13,
                    0,
                    Math.max(8, each - 15),
                    h,
                    i == active ? pal.textTitle() : pal.textBody(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
            }
        }
    }

    /** Compact GTMB-style micro counter: [-][ Y=12 ][+] with hover wheel & Shift x5 stepping. */
    public static final class MiaoMicroCounter extends ParentWidget<MiaoMicroCounter>
        implements Interactable, com.cleanroommc.modularui.api.layout.ILayoutWidget, UiBehaviors.TopDownLayout {

        private final UiSkin.Context skinCtx;
        private final String prefix;
        private final int min;
        private final int max;
        private final IntSupplier getter;
        private final IntConsumer setter;
        private final MiaoButton decBtn;
        private final MiaoButton incBtn;
        private final UiBehaviors.HoverWheelStep wheel = new UiBehaviors.HoverWheelStep();

        public MiaoMicroCounter(UiSkin.Context skinCtx, String prefix, int min, int max, IntSupplier getter,
            IntConsumer setter) {
            this.skinCtx = skinCtx;
            this.prefix = prefix == null ? "" : prefix;
            this.min = min;
            this.max = max;
            this.getter = getter;
            this.setter = setter;
            this.wheel.setEnabled(true);
            height(18);
            this.decBtn = new MiaoButton(skinCtx).variant(MiaoButton.Variant.TOOL_SQUARE)
                .icon("minus")
                .action(() -> step(-1));
            this.incBtn = new MiaoButton(skinCtx).variant(MiaoButton.Variant.TOOL_SQUARE)
                .icon("plus")
                .action(() -> step(1));
            child(decBtn).child(incBtn);
        }

        public MiaoMicroCounter controlNames(String base) {
            decBtn.name(base + "_dec");
            incBtn.name(base + "_inc");
            return this;
        }

        private void step(int dir) {
            int mul = GuiScreen.isShiftKeyDown() ? 5 : 1;
            int next = Math.max(min, Math.min(max, getter.getAsInt() + dir * mul));
            setter.accept(next);
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            if (w <= 20 || h <= 6) return;
            int b = Math.min(18, h);
            UiBehaviors.place(decBtn, 0, 0, b, h);
            UiBehaviors.place(incBtn, w - b, 0, b, h);
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (!wheel.shouldHandle(isHovering(), true)) return false;
            step(scrollDirection == UpOrDown.UP ? 1 : -1);
            return true;
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            int w = getArea().width;
            int h = getArea().height;
            int b = Math.min(18, h);
            int midW = Math.max(12, w - b * 2 - 4);
            skin.surfaces()
                .inset()
                .draw(context, b + 2, 0, midW, h, widgetThemeEntry.getTheme());
            UiBehaviors.drawFittedSingleLine(
                prefix + getter.getAsInt(),
                b + 3,
                0,
                midW - 2,
                h,
                skin.palette()
                    .textTitle(),
                skin.palette()
                    .textShadowOnSurface(),
                Alignment.Center);
        }
    }
}
