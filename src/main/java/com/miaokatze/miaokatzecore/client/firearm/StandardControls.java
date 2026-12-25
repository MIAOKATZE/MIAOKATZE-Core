// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.firearm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;

import org.lwjgl.input.Keyboard;

import com.blamejared.controlling.keybinding.ComboKeyBinding;
import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;
import com.miaokatze.miaokatzecore.internal.firearm.GunControls;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.Loader;

/** Bound only if a provider explicitly registers an FPS script. No polling of raw buttons. */
final class StandardControls {

    private final KeyBinding reload = bind("reload", Keyboard.KEY_R);
    private final KeyBinding mode = bind("mode", Keyboard.KEY_V);
    private final KeyBinding ammo = bind("ammo", Keyboard.KEY_B);
    private final boolean chords = Loader.isModLoaded("controlling") && Chords.available(reload);

    private static final class Chords {

        static boolean available(KeyBinding key) {
            return key instanceof ComboKeyBinding;
        }

        static String label(KeyBinding key) {
            return ((ComboKeyBinding) key).controlling$getDisplayName();
        }
    }

    private int slot, dimension, held;
    private EntityPlayer owner;
    private Item weapon;
    private boolean down, aim;
    private float focus, previous;

    private static KeyBinding bind(String name, int key) {
        KeyBinding binding = new KeyBinding("miaokatzecore.firearm.key." + name, key, "MiaoGun");
        ClientRegistry.registerKeyBinding(binding);
        return binding;
    }

    String reloadKey() {
        return reload.getKeyCode() == 0 ? ""
            : chords ? Chords.label(reload) : GameSettings.getKeyDisplayString(reload.getKeyCode());
    }

    private void send(Button button) {
        GunControls.send(slot, weapon, dimension, button);
    }

    void select(EntityPlayer player, Item item) {
        if (owner == player && item == weapon
            && (player == null || slot == player.inventory.currentItem && dimension == player.dimension)) return;
        if (owner != null && owner == Minecraft.getMinecraft().thePlayer) send(Button.CANCEL);
        aim = down = false;
        previous = focus = 0;
        owner = player;
        weapon = item;
        if (player != null) {
            slot = player.inventory.currentItem;
            dimension = player.dimension;
        }
    }

    void tick(int aimTicks, boolean loading) {
        if ((down || aim) && ++held % 4 == 0) send(Button.KEEP);
        previous = focus;
        focus = Math.min(1, Math.max(0, focus + (aim && !loading ? 1f : -1f) / aimTicks));
    }

    float focus(float partial) {
        return previous + (focus - previous) * partial;
    }

    /** Controlling dispatches only accepted chords. Vanilla can dispatch only one binding per key. */
    private boolean edge(KeyBinding binding, int code) {
        if (code == 0 || binding.getKeyCode() != code) return false;
        boolean press = binding.isPressed();
        while (binding.isPressed()) {}
        return press || !chords;
    }

    void key(int code, boolean active) {
        boolean load = edge(reload, code), cycle = edge(mode, code), select = edge(ammo, code);
        if (!active) return;
        if (load) send(Button.RELOAD);
        else if (cycle) send(Button.MODE);
        else if (select) send(Button.AMMO);
    }

    void mouse(int button, boolean pressed) {
        if (button == 0) {
            if (pressed == down) return;
            held = 0;
            down = pressed;
            send(down ? Button.PRESS : Button.RELEASE);
        } else if (button == 1) {
            if (pressed && owner.isSneaking()) send(Button.FIT);
            else if (aim != pressed) {
                aim = pressed;
                send(aim ? Button.AIM : Button.LOWER);
            }
        }
    }
}
