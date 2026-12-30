// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.firearm;

import java.util.function.Consumer;

import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;

/** A release belongs to the gun only if it took the corresponding press. */
final class StandardButtons {

    private final Consumer<Button> send;
    private boolean left, right, aim;
    private int held;

    StandardButtons(Consumer<Button> send) {
        this.send = send;
    }

    boolean mouse(int button, boolean pressed, boolean canceled, boolean sneak) {
        if (button < 0 || button > 1 || pressed && canceled) return false;
        if (button == 0) {
            if (left == pressed) return pressed;
            left = pressed;
            send.accept(left ? Button.PRESS : Button.RELEASE);
        } else {
            if (right == pressed) return pressed;
            right = pressed;
            if (pressed) {
                aim = !sneak;
                send.accept(aim ? Button.AIM : Button.FIT);
            } else if (aim) {
                aim = false;
                send.accept(Button.LOWER);
            }
        }
        return !canceled;
    }

    void tick() {
        if ((left || aim) && ++held % 4 == 0) send.accept(Button.KEEP);
    }

    boolean aiming() {
        return aim;
    }

    void cancel(boolean connected) {
        left = right = aim = false;
        held = 0;
        if (connected) send.accept(Button.CANCEL);
    }
}
