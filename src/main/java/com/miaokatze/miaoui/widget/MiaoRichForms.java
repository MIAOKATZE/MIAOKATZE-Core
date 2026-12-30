// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Function;

import net.minecraft.client.gui.FontRenderer;

import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.textfield.TextEditorWidget;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * GTMB / GTIT Production-Aligned Native Multiline Text Form (wrapping real ModularUI2 TextEditorWidget):
 * - Matches GTMB HologramTextEditorScreen#L482 TextEditorWidget handler setup (max lines, max chars, long-text scroll).
 * - Adds live validation feedback (red highlight + actionable error), Cancel/Restore, and Submit Accept/Reject
 * receipts!
 */
public final class MiaoRichForms {

    private MiaoRichForms() {}

    public static final class MiaoMultilineEditor extends ParentWidget<MiaoMultilineEditor>
        implements ILayoutWidget, UiBehaviors.TopDownLayout {

        private static final int BUTTON_HEIGHT = 15;
        private static final int STATUS_HEIGHT = 10;

        private final UiSkin.Context skinCtx;
        private final NativeDocument editor;
        private final int maxChars;
        private final Function<String, String> validator;
        private final Consumer<String> onSubmitOk;
        private final Consumer<String> onFeedback;
        private final MiaoButton btnSubmit;
        private final MiaoButton btnCancel;
        private final MiaoButton btnInvalidSample;

        private String committedSnapshot;
        private String statusLine = "";
        private MiaoDisplay.StatusTone statusTone = MiaoDisplay.StatusTone.INFO;

        public MiaoMultilineEditor(UiSkin.Context skinCtx, String initialText, int maxLines, int maxChars,
            Function<String, String> validator, Consumer<String> onSubmitOk, Consumer<String> onFeedback) {
            this.skinCtx = skinCtx;
            this.maxChars = maxChars;
            this.validator = validator;
            this.onSubmitOk = onSubmitOk;
            this.onFeedback = onFeedback;
            this.committedSnapshot = initialText == null ? "" : initialText;

            this.editor = new NativeDocument(skinCtx, committedSnapshot, maxLines, maxChars);
            this.editor.name("gtnh_multiline_editor");

            this.btnSubmit = new MiaoButton(skinCtx).variant(MiaoButton.Variant.SUCCESS)
                .icon("check")
                .label(() -> MiaoI18n.tr("miaoui.form.submit"))
                .action(this::submit)
                .name("form_submit_btn");
            this.btnCancel = new MiaoButton(skinCtx).variant(MiaoButton.Variant.DEFAULT)
                .icon("undo")
                .label(() -> MiaoI18n.tr("miaoui.form.cancel"))
                .action(this::cancelEdits)
                .name("form_cancel_btn");
            this.btnInvalidSample = new MiaoButton(skinCtx).variant(MiaoButton.Variant.DANGER)
                .icon("warn")
                .label(() -> MiaoI18n.tr("miaoui.form.bad_sample"))
                .action(() -> {
                    editor.setDocumentText("#BAD! <script>");
                    validateAndReport();
                })
                .name("form_invalid_btn");

            child(editor).child(btnSubmit)
                .child(btnCancel)
                .child(btnInvalidSample);
            statusLine = MiaoI18n.tr("miaoui.form.ready");
        }

        public String content() {
            return editor.content();
        }

        public String status() {
            return statusLine;
        }

        private String validateNow() {
            String txt = editor.content();
            if (txt.trim()
                .isEmpty()) return MiaoI18n.tr("miaoui.form.err_empty");
            if (txt.length() > maxChars) return MiaoI18n.tr("miaoui.form.err_long", maxChars);
            if (validator != null) return validator.apply(txt);
            return null;
        }

        private void validateAndReport() {
            String err = validateNow();
            if (err != null) {
                statusLine = err;
                statusTone = MiaoDisplay.StatusTone.ERROR;
            } else {
                statusLine = MiaoI18n.tr("miaoui.form.valid");
                statusTone = MiaoDisplay.StatusTone.ONLINE;
            }
            if (onFeedback != null) onFeedback.accept(statusLine);
        }

        public void submit() {
            String err = validateNow();
            if (err != null) {
                statusLine = MiaoI18n.tr("miaoui.form.rejected", err);
                statusTone = MiaoDisplay.StatusTone.ERROR;
                if (onFeedback != null) onFeedback.accept(statusLine);
                return;
            }
            committedSnapshot = editor.content();
            statusLine = MiaoI18n.tr("miaoui.form.saved");
            statusTone = MiaoDisplay.StatusTone.ONLINE;
            if (onSubmitOk != null) onSubmitOk.accept(committedSnapshot);
            if (onFeedback != null) onFeedback.accept(statusLine);
        }

        public void cancelEdits() {
            editor.setDocumentText(committedSnapshot);
            statusLine = MiaoI18n.tr("miaoui.form.cancelled");
            statusTone = MiaoDisplay.StatusTone.WARN;
            if (onFeedback != null) onFeedback.accept(statusLine);
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            if (w < 90 || h < 48) return;
            UiBehaviors.place(editor, 2, 2, w - 4, statusY(h) - 4);
            int buttonY = h - BUTTON_HEIGHT - 1;
            int gap = 3;
            int buttonsWidth = w - 4 - gap * 2;
            int buttonWidth = buttonsWidth / 3;
            boolean showIcons = buttonWidth >= 50;
            btnSubmit.icon(showIcons ? "check" : null);
            btnCancel.icon(showIcons ? "undo" : null);
            btnInvalidSample.icon(showIcons ? "warn" : null);
            UiBehaviors.place(btnSubmit, 2, buttonY, buttonWidth, BUTTON_HEIGHT);
            UiBehaviors.place(btnCancel, 2 + buttonWidth + gap, buttonY, buttonWidth, BUTTON_HEIGHT);
            UiBehaviors.place(
                btnInvalidSample,
                2 + (buttonWidth + gap) * 2,
                buttonY,
                buttonsWidth - buttonWidth * 2,
                BUTTON_HEIGHT);
        }

        private static int statusY(int height) {
            return height - BUTTON_HEIGHT - STATUS_HEIGHT - 4;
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
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;

            String err = validateNow();
            int statusY = statusY(h);
            int toneCol;
            switch (statusTone) {
                case ONLINE:
                    toneCol = pal.statusOnline();
                    break;
                case WARN:
                    toneCol = pal.statusWarn();
                    break;
                case ERROR:
                    toneCol = pal.statusError();
                    break;
                case INFO:
                    toneCol = pal.statusInfo();
                    break;
                case ACCENT:
                    toneCol = pal.textAccent();
                    break;
                default:
                    throw new AssertionError();
            }
            if (err != null) toneCol = pal.statusError();

            // Red validation border around editor when invalid
            if (err != null) {
                GuiDraw.drawBorderInsideXYWH(1, 1, w - 2, Math.max(12, editor.getArea().height + 2), pal.statusError());
            }

            // Status + char counter bar
            GuiDraw.drawRect(2, statusY, w - 4, STATUS_HEIGHT, Motion.withAlpha(toneCol, 0.16f));
            GuiDraw.drawRect(2, statusY, 2, STATUS_HEIGHT, toneCol);
            String counter = editor.content()
                .length() + "/"
                + maxChars;
            FontRenderer font = TextRenderer.getFontRenderer();
            int counterWidth = Math.max(font.getStringWidth(counter), font.getStringWidth(maxChars + "/" + maxChars))
                + 2;
            int counterX = w - counterWidth - 4;
            UiBehaviors.drawFittedSingleLine(
                err != null ? err : statusLine,
                6,
                statusY,
                counterX - 9,
                STATUS_HEIGHT,
                err != null ? pal.statusError() : pal.textBody(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
            UiBehaviors.drawFittedSingleLine(
                counter,
                counterX,
                statusY,
                counterWidth,
                STATUS_HEIGHT,
                pal.textMuted(),
                pal.textShadowOnSurface(),
                Alignment.CenterRight);
        }

        private static final class NativeDocument extends TextEditorWidget {

            private final UiSkin.Context skinCtx;

            NativeDocument(UiSkin.Context skinCtx, String initial, int maxLines, int maxChars) {
                this.skinCtx = skinCtx;
                disableThemeBackground(true);
                disableHoverThemeBackground(true);
                setTextAlignment(Alignment.TopLeft);
                handler.setMaxLines(maxLines);
                handler.setMaxCharacters(maxChars);
                setDocumentText(initial);
            }

            void setDocumentText(String text) {
                handler.getText()
                    .clear();
                handler.getText()
                    .addAll(Arrays.asList((text == null ? "" : text).split("\n", -1)));
                handler.clampCursors();
            }

            String content() {
                return handler.getTextAsString();
            }

            @Override
            public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
                UiSkin skin = skinCtx.skin();
                UiSkin.UiPalette pal = skin.palette();
                setTextColor(pal.textBody());
                setMarkedColor(pal.rowSelected());
                skin.surfaces()
                    .inset()
                    .draw(context, 0, 0, getArea().width, getArea().height, widgetThemeEntry.getTheme());
                if (isFocused()) {
                    UiShaders.drawGlowBorder(0, 0, getArea().width, getArea().height, 1.0f, 0.85f, skin);
                }
            }
        }
    }
}
