// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.client;

/** Extra ink for a V9 Chinese panel. A glyph keeps its normal advance and hit area. */
public final class V9TextInk {

    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private V9TextInk() {}

    public interface Pen {

        float v9PenX();

        void v9PenX(float x);

        float v9UnicodeGlyph(char letter, boolean italic);
    }

    public static boolean active() {
        return ACTIVE.get() != null;
    }

    public static float secondX(float x) {
        return x + 0.5F;
    }

    public static void withWeight(boolean bold, Runnable draw) {
        boolean previous = active();
        if (bold == previous) {
            draw.run();
            return;
        }
        setActive(bold);
        try {
            draw.run();
        } finally {
            setActive(previous);
        }
    }

    private static void setActive(boolean bold) {
        if (bold) ACTIVE.set(Boolean.TRUE);
        else ACTIVE.remove();
    }

    public static float overprint(float advance, Pen pen, char letter, boolean italic) {
        if (advance <= 0 || !active()) return advance;
        float x = pen.v9PenX();
        try {
            pen.v9PenX(secondX(x));
            pen.v9UnicodeGlyph(letter, italic);
        } finally {
            pen.v9PenX(x);
        }
        return advance;
    }
}
