// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.ui.hud;

import com.miaokatze.miaokatzecore.api.ui.component.UiRect;
import com.miaokatze.miaokatzecore.api.ui.hud.MiaoTopHUD.Priority;

public final class TopHudContracts {

    private TopHudContracts() {}

    private static void expect(String id, int count, boolean visible, boolean world) {
        int[] draws = { 0 };
        MiaoTopHUD.finishFrame(visible, world, (card, blocked) -> {
            if (blocked.size() != count || ++draws[0] != 1) throw new AssertionError("duplicate or stale");
            return TopHudLayout.place(card, String::length, new UiRect(0, 0, 300, 100), blocked);
        });
        if (!java.util.Objects.equals(id, MiaoTopHUD.lastOwner()) || draws[0] != (id == null ? 0 : 1))
            throw new AssertionError("expected " + id + ", found " + MiaoTopHUD.lastOwner());
    }

    public static void main(String[] args) {
        MiaoTopHUD.Builder builder = MiaoTopHUD.card()
            .title("Site")
            .actions(MiaoTopHUD.key("Esc", "Exit"));
        MiaoTopHUD.Card card = builder.build();
        if (card.sameContent(
            builder.hint("extra")
                .build())
            || card.rows()
                .size() != 2)
            throw new AssertionError("mutable card");
        MiaoTopHUD.Handle old = MiaoTopHUD.open("mod:site");
        try (MiaoTopHUD.Handle a = MiaoTopHUD.open("mod:site"); MiaoTopHUD.Handle b = MiaoTopHUD.open("mod:tool")) {
            old.close();
            for (Priority left : Priority.values()) for (Priority right : Priority.values()) {
                for (int n = 0; n < 2; n++) {
                    if (n == 0) a.offer(left, card);
                    b.offer(right, card, new UiRect(1, 1, 4, 4));
                    if (n == 1) a.offer(left, card);
                    old.offer(Priority.CRITICAL, card);
                    expect(left.compareTo(right) >= 0 ? "mod:site" : "mod:tool", 1, true, true);
                    expect(null, 0, true, true);
                }
            }
            a.show(card);
            expect(null, 0, true, false);
            expect(null, 0, false, true);
            MiaoTopHUD.suppressFrame();
            expect(null, 0, true, true);
            expect("mod:site", 0, true, true);
            MiaoTopHUD.reset(true);
            expect(null, 0, true, true);
        }
    }
}
