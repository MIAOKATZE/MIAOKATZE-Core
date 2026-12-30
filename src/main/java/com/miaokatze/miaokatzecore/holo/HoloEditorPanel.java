// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.holo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.miaokatze.miaokatzecore.client.holo.HologramRenderer;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.BuiltinSkins;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.skin.V8Skins;
import com.miaokatze.miaoui.template.MiaoTemplates;
import com.miaokatze.miaoui.widget.MiaoButton;
import com.miaokatze.miaoui.widget.MiaoButton.Variant;
import com.miaokatze.miaoui.widget.MiaoDraw;
import com.miaokatze.miaoui.widget.MiaoNavigation.MiaoTextField;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** One local, unsent draft. A preview freezes the fields and uses the world renderer, including live clocks. */
@SideOnly(Side.CLIENT)
final class HoloEditorPanel extends ModularPanel {

    private static final int WIDTH = 368, HEIGHT = 226;
    private static final String PREFIX = HoloEditor.KEY + "ui.";
    private final UiSkin.Context skin = new UiSkin.Context(V8Skins.of(BuiltinSkins.NEKO));
    private final HoloEditor sync;
    private final Field id, range, current, total, seconds, yes, no;
    private final Field[] lines = new Field[HoloView.LINE_LIMIT];
    private HoloView original, preview;
    private String kind = "text", message = "", position = "";
    private boolean here, restart, dirty, pending, error;
    private int confirmation;

    static ModularPanel create(HoloEditor sync) {
        return UiBehaviors.fitInsideViewport(new HoloEditorPanel(sync), 5);
    }

    private HoloEditorPanel(HoloEditor sync) {
        super(HoloEditor.PANEL);
        this.sync = sync;
        sync.response = this::receive;
        size(WIDTH, HEIGHT).disableThemeBackground(true);

        label(() -> tr("title"), 8, 6, 104);
        label(() -> position, 116, 6, 219);
        button("close", 342, 4, 18, this::closeIfOpen).label("×");
        label(() -> "ID", 8, 25, 16);
        id = new Field("id", 26, 23, 154, 32);
        button("load", 184, 23, 54, () -> request(HoloEditor.LOAD));
        button("prev", 242, 23, 26, () -> request(HoloEditor.PREVIOUS)).label("<");
        button("next", 272, 23, 26, () -> request(HoloEditor.NEXT)).label(">");
        button("new", 302, 23, 58, () -> request(-1));

        label(() -> tr("lines"), 8, 44, 158);
        for (int i = 0; i < lines.length; i++) {
            String n = Integer.toString(i + 1);
            int y = 58 + i * 20;
            label(() -> n, 10, y + 2, 10).setEnabledIf(w -> preview == null);
            lines[i] = new Field("line_" + n, 22, y, 144, 64);
            lines[i].widget.setEnabledIf(w -> preview == null);
        }
        child(MiaoDraw.canvas((context, w, h, theme) -> {
            skin.skin()
                .surfaces()
                .inset()
                .draw(context, 0, 0, w, h, theme);
            HologramRenderer.preview(preview, w / 2, h - 8, w - 10, h - 16);
        })
            .name("holo_preview_canvas")
            .pos(8, 58)
            .size(158, 118)
            .setEnabledIf(w -> preview != null));

        label(() -> tr("type"), 174, 44, 186);
        int[] columns = { 174, 245, 303, 363 };
        int index = 0;
        for (String type : HoloView.KINDS) {
            int column = index % 3;
            button(type, columns[column], 58 + (index / 3) * 20, columns[column + 1] - columns[column] - 3, () -> {
                if (!kind.equals(type)) {
                    kind = type;
                    changed();
                }
            }).selectedIf(() -> kind.equals(type));
            index++;
        }
        label(this::details, 174, 118, 186);
        label(() -> tr("target"), 269, 118, 91).setEnabledIf(w -> kind.equals("progress"));
        current = new Field("value", 174, 132, 91, 10);
        total = new Field("total", 269, 132, 91, 10);
        current.widget.setEnabledIf(w -> kind.equals("progress"));
        total.widget.setEnabledIf(w -> kind.equals("progress"));
        yes = new Field("yes", 174, 132, 91, 8);
        no = new Field("no", 269, 132, 91, 8);
        yes.widget.setEnabledIf(w -> kind.equals("vote"));
        no.widget.setEnabledIf(w -> kind.equals("vote"));
        seconds = new Field("seconds", 174, 132, 186, 8);
        seconds.widget.setEnabledIf(w -> kind.equals("countdown"));
        button("restart", 174, 132, 186, () -> {
            restart = !restart;
            changed();
        }).selectedIf(() -> restart)
            .setEnabledIf(w -> kind.equals("timer") && sameType());
        label(() -> tr("range"), 174, 158, 130);
        range = new Field("range", 311, 156, 49, 2);

        child(
            MiaoDraw
                .canvas(
                    (context, w, h, theme) -> UiBehaviors.drawFittedSingleLine(
                        message,
                        0,
                        0,
                        w,
                        h,
                        error ? skin.skin()
                            .palette()
                            .statusError()
                            : skin.skin()
                                .palette()
                                .textBody(),
                        false,
                        Alignment.CenterLeft))
                .name("holo_status")
                .pos(8, 179)
                .size(352, 15));
        button("preview", 8, 198, 62, this::togglePreview).label(() -> tr(preview == null ? "preview" : "edit"));
        button("here", 74, 198, 109, () -> {
            here = !here;
            changed();
        }).availableIf(() -> !pending && original != null)
            .selectedIf(() -> here || original == null);
        button("delete", 187, 198, 75, () -> request(HoloEditor.REMOVE)).variant(Variant.DANGER)
            .availableIf(
                () -> !pending && original != null
                    && id.text()
                        .equals(original.id));
        button("save", 266, 198, 94, this::save).variant(Variant.SUCCESS);
        receive("", null);
    }

    @Override
    public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        MiaoTemplates.drawThemedPanelChrome(context, skin.skin(), 0, 0, WIDTH, HEIGHT, false, theme.getTheme());
    }

    private static String tr(String key) {
        return MiaoI18n.tr(PREFIX + key);
    }

    private MiaoDraw.Canvas label(Supplier<String> text, int x, int y, int width) {
        MiaoDraw.Canvas label = MiaoDraw.canvas(
            (context, w, h, theme) -> UiBehaviors.drawFittedSingleLine(
                text.get(),
                0,
                0,
                w,
                h,
                skin.skin()
                    .palette()
                    .textLabel(),
                false,
                Alignment.CenterLeft));
        child(
            label.pos(x, y)
                .size(width, 14));
        return label;
    }

    private MiaoButton button(String key, int x, int y, int width, Runnable action) {
        MiaoButton button = new MiaoButton(skin).label(() -> tr(key))
            .action(action)
            .availableIf(() -> !pending);
        child(
            button.name("holo_" + key)
                .pos(x, y)
                .size(width, 18));
        return button;
    }

    private final class Field {

        final MiaoTextField widget;
        String value = "";

        Field(String key, int x, int y, int width, int max) {
            widget = new MiaoTextField(skin, "", "", null);
            widget.value(new StringValue.Dynamic(() -> value, next -> {
                if (!value.equals(next)) {
                    value = next;
                    changed();
                }
            }))
                .setMaxLength(max)
                .name("holo_" + key)
                .pos(x, y)
                .size(width, 18);
            child(widget);
        }

        void set(String text) {
            value = text;
            widget.setTextSilent(text);
        }

        String text() {
            return value.trim();
        }
    }

    private boolean sameType() {
        return original != null && kind.equals(original.kind);
    }

    private String details() {
        if (kind.equals("countdown") && sameType()) return tr("secondsKeep");
        if (kind.equals("timer") && sameType() && !restart) return tr("timerKeep");
        return MiaoI18n.tr(PREFIX + "detail." + kind);
    }

    private void status(String text, boolean warning) {
        message = text;
        error = warning;
    }

    private void changed() {
        preview = null;
        confirmation = 0;
        dirty = true;
        status(tr("dirty"), false);
    }

    private void receive(String key, HoloView view) {
        pending = false;
        confirmation = 0;
        boolean deleted = key.equals(HoloEditor.KEY + "removed");
        if (view == null && !deleted && !key.isEmpty()) {
            status(MiaoI18n.tr(key), true);
            return;
        }
        String previous = original == null ? "" : original.id;
        preview = null;
        original = view;
        kind = view == null ? "text" : view.kind;
        here = restart = dirty = false;
        id.set(view == null ? "" : view.id);
        range.set(view == null ? "24" : Integer.toString(view.range));
        List<String> content = view == null ? Collections.emptyList() : view.lines;
        for (int i = 0; i < lines.length; i++) lines[i].set(i < content.size() ? content.get(i) : "");
        current.set(kind.equals("progress") ? Long.toString(view.value) : "0");
        total.set(kind.equals("progress") ? Long.toString(view.max) : "100");
        seconds.set(kind.equals("countdown") ? "0" : "60");
        yes.set(kind.equals("vote") ? view.yes : tr("yes"));
        no.set(kind.equals("vote") ? view.no : tr("no"));
        position = view == null ? tr("initial")
            : String.format(Locale.ROOT, "DIM %d   %.1f / %.1f / %.1f", view.dimension, view.x, view.y, view.z);
        status(
            key.isEmpty() ? tr(view == null ? "empty" : "loaded") : MiaoI18n.tr(key, deleted ? previous : view.id),
            false);
    }

    private boolean confirm(int action, String warning) {
        if (confirmation == action) return true;
        confirmation = action;
        status(tr(warning), true);
        return false;
    }

    private void request(int action) {
        if (action == HoloEditor.REMOVE) {
            if (!confirm(action, "confirmDelete")) return;
        } else if (dirty && !confirm(action, "discard")) return;
        if (action == -1) {
            receive("", null);
            return;
        }
        pending = true;
        sync.syncToServer(action, buf -> {
            buf.writeStringToBuffer(id.text());
            if (action == HoloEditor.REMOVE) buf.writeLong(original.revision);
        });
    }

    private void togglePreview() {
        if (preview != null) {
            preview = null;
            return;
        }
        try {
            preview = draft(true);
        } catch (IllegalArgumentException e) {
            status(tr("invalid"), true);
        }
    }

    private HoloView draft(boolean rendering) {
        List<String> content = new ArrayList<>();
        for (Field line : lines) if (!line.text()
            .isEmpty()) content.add(line.value);
        long a = 0;
        long b = 0;
        if (kind.equals("progress")) {
            a = Long.parseLong(current.text());
            b = Long.parseLong(total.text());
        } else if (kind.equals("timer")) {
            a = restart || !sameType() ? System.currentTimeMillis() : original.value;
        } else if (kind.equals("countdown")) {
            long duration = Long.parseLong(seconds.text());
            HoloView.check((sameType() && duration == 0) || (duration >= 1 && duration <= 31536000));
            a = duration == 0 ? original.value : System.currentTimeMillis() + 1000 * duration;
        } else if (kind.equals("vote") && original != null && original.samePoll(kind, content, yes.text(), no.text())) {
            a = original.value;
            b = original.max;
        }
        String name = rendering && id.text()
            .isEmpty() ? "preview" : id.text();
        return new HoloView(
            name,
            0,
            0,
            0,
            0,
            1,
            kind,
            content,
            Integer.parseInt(range.text()),
            a,
            b,
            yes.text(),
            no.text());
    }

    private void save() {
        if (original != null && !id.text()
            .equals(original.id)) {
            status(tr("different"), true);
            return;
        }
        HoloView draft;
        try {
            draft = draft(false);
        } catch (IllegalArgumentException e) {
            status(tr("invalid"), true);
            return;
        }
        if (original != null && original.kind.equals("vote")
            && !original.samePoll(kind, draft.lines, draft.yes, draft.no)
            && !confirm(HoloEditor.SAVE, "confirmPoll")) return;
        pending = true;
        sync.syncToServer(HoloEditor.SAVE, buf -> {
            buf.writeStringToBuffer(draft.id);
            buf.writeLong(original == null ? 0 : original.revision);
            buf.writeStringToBuffer(kind);
            buf.writeByte(draft.lines.size());
            for (String line : draft.lines) buf.writeStringToBuffer(line);
            buf.writeByte(draft.range);
            buf.writeLong(
                kind.equals("countdown") ? Long.parseLong(seconds.text())
                    : kind.equals("timer") ? (restart ? 1 : 0) : draft.value);
            buf.writeLong(draft.max);
            buf.writeStringToBuffer(draft.yes);
            buf.writeStringToBuffer(draft.no);
            buf.writeBoolean(here);
        });
    }
}
