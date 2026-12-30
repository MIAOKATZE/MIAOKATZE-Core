// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;

import org.lwjgl.input.Keyboard;

import com.miaokatze.miaokatzecore.api.camera.CameraPose;

/** A camera gesture is scoped to one keyboard dispatch. A return flight owns no input or lease. */
final class CameraTransition {

    private static final long ENTER_NS = 950_000_000L, EXIT_NS = 680_000_000L;
    final String owner;
    final long epoch;
    private final Object player;
    private final Object world;
    final CameraLens lens;
    private WorldCameras.View target;
    private long start;
    private boolean started;
    private double progress, from;
    CameraFrame returning;
    CameraSettings settings;

    private CameraTransition(Minecraft mc, WorldCameras.Entry entry) {
        player = mc.thePlayer;
        world = mc.theWorld;
        owner = entry.owner;
        epoch = entry.epoch;
        Entity eye = mc.thePlayer;
        lens = new CameraLens(
            new CameraPose(
                eye.posX,
                eye.posY - (eye.yOffset - 1.62F),
                eye.posZ,
                eye.rotationYaw + 180.0,
                eye.rotationPitch),
            mc.gameSettings.fovSetting);
    }

    static boolean matchesBinding(Minecraft mc, WorldCameras.Entry entry, int key, boolean exiting) {
        if (entry == null || key <= 0 || mc.gameSettings == null) return false;
        // Resolve the live mapping only when ownership actually changes. Never poll or drain a KeyBinding.
        String description = "key." + entry.owner.replace(':', '.');
        for (KeyBinding binding : mc.gameSettings.keyBindings) {
            if (binding != null && description.equals(binding.getKeyDescription())) {
                if (key == Keyboard.KEY_ESCAPE) return exiting;
                if (key == binding.getKeyCode()) return true;
            }
        }
        return false;
    }

    private static boolean firstPerson(Minecraft mc) {
        return mc.theWorld != null && mc.thePlayer != null
            && mc.thePlayer.isEntityAlive()
            && mc.renderViewEntity == mc.thePlayer
            && mc.gameSettings.thirdPersonView == 0
            && mc.currentScreen == null
            && mc.inGameHasFocus
            && CameraSession.windowActive()
            && !WorldCameraHooks.isAutomaticPause();
    }

    static CameraTransition enter(Minecraft mc, WorldCameras.Entry entry) {
        return entry != null && entry.world == mc.theWorld && firstPerson(mc) ? new CameraTransition(mc, entry) : null;
    }

    static CameraTransition exit(Minecraft mc, WorldCameras.Entry entry, CameraFrameStore frames,
        CameraTransition flight) {
        CameraFrame last = frames.displayed();
        if (last == null || entry == null
            || last.ownerEpoch() != entry.epoch
            || entry.world != mc.theWorld
            || !firstPerson(mc)
            || last.displayWidth() != mc.displayWidth
            || last.displayHeight() != mc.displayHeight) return null;
        if (flight == null) {
            flight = new CameraTransition(mc, entry);
            flight.target = new WorldCameras.View(last.pose(), last.projection(), true);
            flight.progress = 1;
        } else if (flight.epoch != entry.epoch || flight.progress <= 0 || flight.target == null) return null;
        // Reversing mid-rise uses the original path at its displayed progress, never a second blended lens.
        flight.from = flight.progress;
        flight.started = false;
        flight.returning = last;
        flight.settings = frames.displayedSettings();
        return flight;
    }

    boolean valid(Minecraft mc) {
        if (mc.theWorld != world || mc.thePlayer != player || !firstPerson(mc)) return false;
        WorldCameras.Entry current = WorldCameras.entry();
        if (returning == null) return current != null && current.epoch == epoch;
        return current == null && returning.displayWidth() == mc.displayWidth
            && returning.displayHeight() == mc.displayHeight;
    }

    WorldCameras.View sample(long now, WorldCameras.View destination) {
        if (!started) {
            started = true;
            start = now;
        }
        long elapsed = Math.max(0, now - start);
        if (returning == null) {
            target = destination;
            progress = (double) elapsed / ENTER_NS;
            if (progress >= 1) return null;
        } else {
            progress = from - (double) elapsed / EXIT_NS;
            if (progress <= 0) return null;
        }
        return lens.sample(progress, target.pose, target.projection);
    }
}
