// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MovementInput;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.client.camera.CameraOverlay;
import com.miaokatze.miaokatzecore.client.camera.internal.HudSprintBinding;

class HudPointerMovementTest {

    @Test
    void reboundInputsSlowBothAxesAndDoNotSynthesizePresses() {
        GameSettings keys = new GameSettings();
        keys.keyBindForward.setKeyCode(91);
        keys.keyBindSneak.setKeyCode(-97);
        keys.keyBindJump.setKeyCode(90);
        keys.keyBindSprint.setKeyCode(-96);
        KeyBinding.resetKeyBindingArrayAndHash();
        HudPointerScreen.ExtendedKeys hud = new HudPointerScreen.ExtendedKeys();
        MovementInput input = new MovementInput();
        Set<Integer> down = new HashSet<>();
        down.add(91);
        down.add(-97);
        down.add(90);
        down.add(-96);
        down.add(keys.keyBindLeft.getKeyCode());
        hud.sample(input, keys, k -> down.contains(k.getKeyCode()));
        assertTrue(input.jump && input.sneak);
        assertEquals(.3f, input.moveForward);
        assertEquals(.3f, input.moveStrafe);
        assertEquals(keys.keyBindSprint instanceof HudSprintBinding, keys.keyBindSprint.getIsKeyPressed());
        assertFalse(keys.keyBindSprint.isPressed());
        assertFalse(keys.keyBindAttack.getIsKeyPressed());
        down.remove(-97);
        down.remove(90);
        down.remove(-96);
        down.add(keys.keyBindRight.getKeyCode());
        hud.sample(input, keys, k -> down.contains(k.getKeyCode()));
        assertFalse(input.jump || input.sneak || keys.keyBindSprint.getIsKeyPressed());
        assertEquals(1f, input.moveForward);
        assertEquals(0f, input.moveStrafe);
        down.clear();
        hud.sample(input, keys, k -> down.contains(k.getKeyCode()));
        assertEquals(0f, input.moveForward);
        hud.release();
    }

    @Test
    void preservesPreexistingNativeSprintAndItsPendingClick() {
        GameSettings keys = new GameSettings();
        KeyBinding.resetKeyBindingArrayAndHash();
        HudPointerScreen.ExtendedKeys hud = new HudPointerScreen.ExtendedKeys();
        MovementInput input = new MovementInput();
        int code = keys.keyBindSprint.getKeyCode();
        KeyBinding.setKeyBindState(code, true);
        KeyBinding.onTick(code);
        hud.sample(input, keys, key -> key == keys.keyBindSprint);
        hud.release();
        assertTrue(keys.keyBindSprint.getIsKeyPressed());
        assertTrue(keys.keyBindSprint.isPressed());
        assertFalse(keys.keyBindSprint.isPressed());
        KeyBinding.setKeyBindState(code, false);
    }

    @Test
    void onlyTheNativeWinnerCanReceiveTheHudPress() {
        GameSettings keys = new GameSettings();
        KeyBinding sprint = keys.keyBindSprint;
        int e = keys.keyBindInventory.getKeyCode();
        sprint.setKeyCode(e);
        KeyBinding.resetKeyBindingArrayAndHash();
        HudPointerScreen.ExtendedKeys hud = new HudPointerScreen.ExtendedKeys();
        MovementInput input = new MovementInput();
        hud.sample(input, keys, key -> key == sprint || key == keys.keyBindForward);
        assertEquals(1f, input.moveForward);
        assertEquals(sprint instanceof HudSprintBinding, sprint.getIsKeyPressed());
        assertFalse(keys.keyBindInventory.getIsKeyPressed() || sprint.isPressed());
        hud.release();
        assertFalse(sprint.getIsKeyPressed());

        // A later binding owns the very same physical key. The HUD must not press either object.
        KeyBinding later = new KeyBinding("test.later", e, "key.categories.misc");
        KeyBinding.resetKeyBindingArrayAndHash();
        hud.sample(input, keys, key -> key.getKeyCode() == e);
        assertFalse(sprint.getIsKeyPressed() || later.getIsKeyPressed() || keys.keyBindInventory.getIsKeyPressed());
        hud.release();
    }

    @Test
    void mappingTakenOverWhilePhysicallyHeldDoesNotClearTheNewOwnersStateOrClick() {
        GameSettings keys = new GameSettings();
        KeyBinding sprint = keys.keyBindSprint;
        int code = 93;
        sprint.setKeyCode(code);
        KeyBinding.resetKeyBindingArrayAndHash();
        HudPointerScreen.ExtendedKeys hud = new HudPointerScreen.ExtendedKeys();
        MovementInput input = new MovementInput();
        hud.sample(input, keys, key -> key == sprint);
        assertEquals(sprint instanceof HudSprintBinding, sprint.getIsKeyPressed());
        KeyBinding next = new KeyBinding("test.next", code, "key.categories.misc");
        KeyBinding.resetKeyBindingArrayAndHash();
        KeyBinding.setKeyBindState(code, true);
        KeyBinding.onTick(code);
        hud.sample(input, keys, key -> key == sprint);
        hud.release();
        assertFalse(sprint.getIsKeyPressed());
        assertTrue(next.getIsKeyPressed() && next.isPressed());
        assertFalse(next.isPressed());
        KeyBinding.setKeyBindState(code, false);
    }

    @Test
    void focusLossExitAndRevokedWalkingReleaseOnlyOurSamples() throws Exception {
        for (int stop = 0; stop < 5; stop++) {
            ExtendedScreen screen = new ExtendedScreen();
            screen.mc = identityOnlyClient();
            GameSettings keys = screen.mc.gameSettings = new GameSettings();
            screen.mc.currentScreen = screen;
            KeyBinding.resetKeyBindingArrayAndHash();
            MovementInput input = new MovementInput();
            // Inject held samples without an LWJGL window. The actual GUI and tick exit paths run below.
            HudPointerScreen.ExtendedKeys held = new HudPointerScreen.ExtendedKeys();
            Field slot = HudPointerScreen.class.getDeclaredField("extended");
            slot.setAccessible(true);
            slot.set(screen, held);
            held.sample(
                input,
                keys,
                k -> k == keys.keyBindJump || k == keys.keyBindSneak
                    || k == keys.keyBindForward
                    || k == keys.keyBindSprint);
            assertTrue(input.jump && input.sneak);
            assertEquals(keys.keyBindSprint instanceof HudSprintBinding, keys.keyBindSprint.getIsKeyPressed());
            if (stop <= 1) {
                // Both focus loss and close must release the original object even after its code disappears.
                keys.keyBindSprint.setKeyCode(0);
                KeyBinding.resetKeyBindingArrayAndHash();
            }
            if (stop == 0) {
                screen.focus = false;
                screen.updateScreen();
            } else if (stop == 1) screen.onGuiClosed();
            else if (stop == 2) {
                screen.walk = false;
                screen.movement(input);
            } else if (stop == 3) {
                screen.mc.currentScreen = null;
                screen.movement(input);
            } else {
                screen.extra = false;
                screen.updateScreen();
            }
            assertFalse(input.jump || input.sneak || keys.keyBindSprint.getIsKeyPressed(), "stop " + stop);
            assertEquals(0f, input.moveForward);
            assertEquals(0f, input.moveStrafe);
            input.jump = true;
            screen.onGuiClosed();
            assertTrue(input.jump);
        }
    }

    @Test
    void legacyWalkerOnlyReplacesTheTwoAxes() throws Exception {
        LegacyScreen screen = new LegacyScreen();
        screen.mc = identityOnlyClient();
        screen.mc.currentScreen = screen;
        GameSettings keys = screen.mc.gameSettings = new GameSettings();
        keys.keyBindForward.setKeyCode(0);
        keys.keyBindBack.setKeyCode(0);
        keys.keyBindLeft.setKeyCode(0);
        keys.keyBindRight.setKeyCode(0);
        MovementInput input = new MovementInput();
        input.jump = input.sneak = true;
        input.moveForward = input.moveStrafe = 1;
        assertFalse(screen.extendedMovement());
        screen.movement(input);
        assertTrue(input.jump && input.sneak);
        assertEquals(0f, input.moveForward);
        assertEquals(0f, input.moveStrafe);
        assertFalse(keys.keyBindSprint.getIsKeyPressed());
    }

    // Identity only: do not invoke Minecraft's constructor, open a window or start a world.
    private static Minecraft identityOnlyClient() throws Exception {
        Class<?> type = Class.forName("sun.misc.Unsafe");
        Field single = type.getDeclaredField("theUnsafe");
        single.setAccessible(true);
        return (Minecraft) type.getMethod("allocateInstance", Class.class)
            .invoke(single.get(null), Minecraft.class);
    }

    private static class LegacyScreen extends HudPointerScreen {

        boolean walk = true, focus = true;

        @Override
        protected boolean pointerFocused() {
            return focus;
        }

        @Override
        protected boolean walkWithPointer() {
            return walk;
        }

        @Override
        protected CameraOverlay overlayAt(int x, int y) {
            return null;
        }
    }

    private static class ExtendedScreen extends LegacyScreen {

        boolean extra = true;

        @Override
        protected boolean extendedMovement() {
            return extra;
        }
    }
}
