// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.ui.hud;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.miaokatze.miaokatzecore.api.ui.component.UiRect;

/** Client-thread top cards. Consumers own input, translations and the actual availability of each action. */
public final class MiaoTopHUD {

    private MiaoTopHUD() {}

    public enum Priority {
        PASSIVE,
        TOOL,
        RESULT,
        ACTIVE,
        CRITICAL
    }

    public enum Tone {

        TITLE("b"),
        TEXT("f"),
        KEY("e"),
        VALUE("b"),
        MUTED("7"),
        SUCCESS("a"),
        WARNING("6"),
        ERROR("c"),
        DANGER("c\u00a7l");

        private final String color;

        Tone(String code) {
            color = "\u00a7" + code;
        }

        public String paint(String text) {
            return color + text + "\u00a7r";
        }
    }

    public static String key(String binding, String action) {
        return Tone.KEY.paint(binding) + " " + Tone.TEXT.paint(action);
    }

    public static String value(String label, Object number, String unit, Tone tone) {
        return Tone.TEXT.paint(label + " ") + tone.paint(String.valueOf(number)) + Tone.TEXT.paint(unit);
    }

    public static Builder card() {
        return new Builder();
    }

    public static final class Card {

        private final List<String> rows;
        private final BitSet optional;
        private final double progress;

        private Card(Builder builder) {
            rows = Collections.unmodifiableList(new ArrayList<>(builder.rows));
            optional = (BitSet) builder.optional.clone();
            progress = builder.progress;
        }

        public List<String> rows() {
            return rows;
        }

        public boolean optional(int index) {
            return optional.get(index);
        }

        public double progress() {
            return progress;
        }

        public boolean sameContent(Card other) {
            return other == this || other != null && progress == other.progress
                && optional.equals(other.optional)
                && rows.equals(other.rows);
        }
    }

    public static final class Builder {

        private final List<String> rows = new ArrayList<>();
        private final BitSet optional = new BitSet();
        private double progress = -1;

        private Builder() {}

        public Builder title(String title) {
            return status(Tone.TITLE, title);
        }

        public Builder status(Tone tone, String text) {
            return text == null || text.isEmpty() ? this : line(tone.paint(text));
        }

        public Builder line(String text) {
            if (text != null && !text.isEmpty()) rows.add(text);
            return this;
        }

        public Builder hint(String text) {
            if (text != null && !text.isEmpty()) optional.set(rows.size());
            return status(Tone.MUTED, text);
        }

        public Builder notice(Tone tone, String text) {
            return status(tone, text);
        }

        public Builder actions(String... actions) {
            return line(String.join(Tone.MUTED.paint(" · "), actions));
        }

        public Builder metrics(String... values) {
            return actions(values);
        }

        public Builder progress(long completed, long total) {
            progress = total <= 0 ? -1 : Math.max(0, Math.min(1, (double) completed / total));
            return this;
        }

        public Card build() {
            return new Card(this);
        }
    }

    private static final Map<String, Handle> sources = new LinkedHashMap<>();
    private static final List<UiRect> obstacles = new ArrayList<>();
    private static final List<UiRect> view = Collections.unmodifiableList(obstacles);
    private static boolean suppressed;
    private static Handle last;
    private static TopHudLayout layout;

    /** Open once per source. A replacement invalidates the old handle, including late close calls. */
    public static Handle open(String id) {
        if (id == null || id.indexOf(':') <= 0 || id.endsWith(":")) throw new IllegalArgumentException("modid:name");
        Handle handle = new Handle(id);
        Handle old = sources.put(id, handle);
        if (old != null) old.close();
        return handle;
    }

    public static final class Handle implements AutoCloseable {

        private final String id;
        private Priority priority;
        private Card card;
        private boolean persistent;
        private boolean closed;

        private Handle(String id) {
            this.id = id;
        }

        /** Submit an already composed card in this frame only, including for an explicit GUI surface. */
        public void offer(Priority priority, Card card, UiRect... reserved) {
            if (closed) return;
            this.priority = Objects.requireNonNull(priority);
            this.card = Objects.requireNonNull(card);
            persistent = false;
            if (reserved != null) for (UiRect rect : reserved) reserve(rect);
        }

        /** Persistent world-only prompt. Re-submit after a world change or resource reload. */
        public void show(Card card) {
            offer(Priority.TOOL, card);
            persistent = true;
        }

        public void hide() {
            card = null;
            persistent = false;
            if (last == this) {
                last = null;
                layout = null;
            }
        }

        public UiRect bounds() {
            return last == this && layout != null ? layout.bounds : null;
        }

        @Override
        public void close() {
            hide();
            closed = true;
            sources.remove(id, this);
        }
    }

    public static void reserve(UiRect rect) {
        if (rect != null && !rect.empty()) obstacles.add(rect);
    }

    /** An exclusive canvas paints its own local card using the same renderer. */
    public static void suppressFrame() {
        suppressed = true;
    }

    public static String lastOwner() {
        return last == null ? null : last.id;
    }

    public static TopHudLayout lastLayout() {
        return layout;
    }

    @FunctionalInterface
    public interface Painter {

        TopHudLayout draw(Card card, List<UiRect> reserved);
    }

    /** Core render driver. Deterministic ties do not depend on Forge listener registration order. */
    public static void finishFrame(boolean visible, boolean worldOnly, Painter painter) {
        Handle winner = null;
        for (Handle h : sources.values()) {
            if (h.card == null || h.card.rows.isEmpty() || h.persistent && !worldOnly) continue;
            if (winner == null || h.priority.ordinal() > winner.priority.ordinal()
                || h.priority == winner.priority && h.id.compareTo(winner.id) < 0) winner = h;
        }
        last = null;
        layout = null;
        try {
            if (winner != null && visible && !suppressed) {
                layout = painter.draw(winner.card, view);
                if (layout != null) last = winner;
            }
        } finally {
            reset(false);
        }
    }

    public static void reset(boolean discardPersistent) {
        suppressed = false;
        obstacles.clear();
        for (Handle h : sources.values()) {
            if (discardPersistent) h.hide();
            else if (!h.persistent) h.card = null;
        }
    }
}
