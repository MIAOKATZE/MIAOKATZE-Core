// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.ui.hud;

import java.util.Arrays;
import java.util.Collections;
import java.util.Random;

import com.miaokatze.miaokatzecore.api.ui.component.UiRect;

public final class TopHudLayoutContracts {

    private TopHudLayoutContracts() {}

    private static int measure(String text) {
        int width = 0;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\u00a7' && i < text.length()) i++;
            else width += cp < 128 ? 6 : 9;
        }
        return width;
    }

    private static TopHudLayout place(MiaoTopHUD.Card card, UiRect view, UiRect... blocks) {
        return TopHudLayout.place(card, TopHudLayoutContracts::measure, view, Arrays.asList(blocks));
    }

    public static void main(String[] args) {
        UiRect area = new UiRect(10, 8, 320, 100);
        MiaoTopHUD.Card card = MiaoTopHUD.card()
            .title("Scan")
            .hint("Optional")
            .actions("Esc")
            .progress(2, 3)
            .build();
        TopHudLayout full = place(card, area);
        check(full.bounds.x == 138 && full.bounds.y == 8 && full.height == 43, "center and progress strip");
        TopHudLayout compact = place(card, new UiRect(10, 8, 320, 32));
        check(compact.rows.length == 2 && compact.rows[1].equals("Esc"), "drop hint before exit");
        check(place(card, area, area) == null, "no free lane");
        check(place(card, area, new UiRect(0, 0, 340, 30)).bounds.y == 34, "clear the upper tooltip");
        check(place(card, new UiRect(10, 8, 320, 26)).scale == .8, "bounded scaling");
        MiaoTopHUD.Card text = MiaoTopHUD.card()
            .title("蓝图\uD83D\uDE00现场投影")
            .build();
        TopHudLayout narrow = place(text, new UiRect(0, 8, 44, 60));
        check(narrow.rows.length == 3 && narrow.rows[1].startsWith("\u00a7b"), "wrapped color");
        check(narrow.rows[0].endsWith("\uD83D\uDE00"), "surrogate pair remains intact");
        check(place(text, new UiRect(0, 0, 16, 64)) == null, "reject unreadable width");
        randomReservations(card);
        System.out.println("TopHudLayoutContracts: PASS");
    }

    private static void randomReservations(MiaoTopHUD.Card card) {
        Random random = new Random(20261231);
        for (int i = 0; i < 500; i++) {
            UiRect view = new UiRect(4, 8, 64 + random.nextInt(600), 50 + random.nextInt(120));
            UiRect[] blocks = { new UiRect(0, 0, random.nextInt(220), 90),
                new UiRect(view.right() - 80, 4, 80, random.nextInt(120)),
                new UiRect(view.x + view.width * .4, 0, view.width * .2, random.nextInt(48)) };
            TopHudLayout layout = place(card, view, blocks);
            Collections.reverse(Arrays.asList(blocks));
            TopHudLayout reverse = place(card, view, blocks);
            check((layout == null) == (reverse == null), "consistent availability");
            if (layout == null) continue;
            UiRect box = layout.bounds;
            check(box.x == reverse.bounds.x && box.y == reverse.bounds.y, "reservation ordering");
            check(
                box.x >= view.x && box.y >= view.y && box.right() <= view.right() && box.bottom() <= view.bottom(),
                "inside view");
            check(layout.scale >= .8 && layout.scale <= 1, "readable");
            for (UiRect obstacle : blocks) check(
                box.intersect(obstacle)
                    .empty(),
                "occlusion");
            for (int width : layout.widths) check(width + 16 <= layout.width, "padding");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
