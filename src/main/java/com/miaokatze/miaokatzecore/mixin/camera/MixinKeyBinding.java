// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.camera;

import java.util.List;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.IntHashMap;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.miaokatze.miaokatzecore.client.camera.WorldCameraHooks;
import com.miaokatze.miaokatzecore.client.camera.internal.HudSprintBinding;

@Mixin(KeyBinding.class)
public abstract class MixinKeyBinding implements HudSprintBinding {

    @Shadow
    @Final
    private static IntHashMap hash;

    @Shadow
    @Final
    private static List<KeyBinding> keybindArray;

    @Shadow
    private boolean pressed;

    @Override
    public boolean miaokatze$isMappedSprint(int code) {
        return code != 0 && hash.lookup(code) == this;
    }

    @Override
    public boolean miaokatze$pressSprint(int code) {
        if (pressed || !miaokatze$isMappedSprint(code)) return false;
        // NEI's client patch broadcasts setKeyBindState to every same-code binding, even the losers.
        // In this one case run the same camera admission and set only the winning instance.
        for (KeyBinding other : keybindArray) {
            if (other != (Object) this && other.getKeyCode() == code) {
                if (!WorldCameraHooks.allowKey(code)) return false;
                pressed = true;
                return true;
            }
        }
        KeyBinding.setKeyBindState(code, true);
        return pressed;
    }

    @Override
    public void miaokatze$releaseSprint() {
        pressed = false;
    }

    @Inject(method = "setKeyBindState", at = @At("HEAD"), cancellable = true)
    private static void core$keyState(int keyCode, boolean pressed, CallbackInfo ci) {
        // Always let releases through, so pre-existing held keys cannot become stuck.
        if (pressed && !WorldCameraHooks.allowKey(keyCode)) ci.cancel();
    }

    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true)
    private static void core$keyTick(int keyCode, CallbackInfo ci) {
        if (!WorldCameraHooks.allowKey(keyCode)) ci.cancel();
    }
}
