// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.miaokatze.miaokatzecore.internal.firearm.AutomaticUse;
import com.miaokatze.miaokatzecore.internal.firearm.GunControls;
import com.miaokatze.miaokatzecore.internal.firearm.GunScript;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Register a set of standard items in the calling mod's preInit. IDs are local registry names.
 * Each returned kit owns its compatibility rules and item identities.
 */
public final class Firearms {

    private final Map<String, Item> items;
    private final Map<String, ItemStack> references;
    private final FirearmCatalog<String, StandardGun, Item, Part> catalog;

    private Firearms(Builder builder) {
        items = new LinkedHashMap<>(builder.items);
        references = new LinkedHashMap<>(builder.references);
        references.forEach((id, stack) -> items.put(id, stack.getItem()));
        FirearmCatalog.Builder<String, StandardGun, Item, Part> rules = FirearmCatalog
            .builder(builder.guns, builder.rounds, builder.parts);
        builder.guns.forEach((name, gun) -> {
            if (!builder.rounds.containsKey(gun.ammo)) throw new IllegalArgumentException("Unknown ammo: " + gun.ammo);
            if (gun.script == null) return;
            gun.script.variants.forEach(variant -> rules.variant(gun.ammo, variant));
            gun.script.slots.forEach((slot, ids) -> {
                for (String id : ids) {
                    Part part = builder.parts.get(id);
                    if (part == null || !slot.equals(part.slot))
                        throw new IllegalArgumentException("Incompatible slot: " + name + "/" + slot + "/" + id);
                }
            });
        });
        builder.fittings.forEach((gun, parts) -> {
            parts.forEach(part -> rules.direct(gun, part));
            // Bound every possible assembly without enumerating combinations or multiplying mutually exclusive parts.
            Map<String, Double> additions = new LinkedHashMap<>();
            Map<String, Integer> extraRounds = new LinkedHashMap<>();
            Map<String, Double> scales = new LinkedHashMap<>();
            for (String id : parts) {
                Part part = builder.parts.get(id);
                if (part.script != null) extraRounds.merge(part.slot, part.script.capacityBonus, Math::max);
                additions.merge(part.slot, Math.abs(part.addend), Math::max);
                scales.merge(part.slot, Math.max(1, part.multiplier), Math::max);
            }
            long rounds = builder.guns.get(gun).capacity;
            for (int extra : extraRounds.values()) rounds += extra;
            if (rounds >= Integer.MAX_VALUE) throw new IllegalArgumentException("Capacity overflow: " + gun);
            double limit = Math.max(1, builder.guns.get(gun).damage);
            for (double extra : additions.values()) limit += extra;
            for (double scale : scales.values()) limit *= scale;
            if (limit > Float.MAX_VALUE) throw new IllegalArgumentException("Damage overflow: " + gun);
        });
        catalog = rules.build();
    }

    public static Builder builder(String modId) {
        return new Builder(modId, false);
    }

    public Item item(String name) {
        Item item = items.get(name);
        if (item == null) throw new IllegalArgumentException("Unknown item: " + name);
        return item;
    }

    public boolean allows(String gun, String attachment) {
        return catalog.direct(gun, attachment);
    }

    /** A fresh recipe stack including the metadata and NBT of an existing ammunition type. */
    public ItemStack stack(String name) {
        ItemStack sample = references.get(name);
        return sample == null ? new ItemStack(item(name)) : sample.copy();
    }

    boolean accepts(String ammo, ItemStack stack) {
        if (stack == null || stack.stackSize <= 0 || stack.getItem() != item(ammo)) return false;
        ItemStack sample = references.get(ammo);
        return sample == null
            || (sample.getItemDamage() == stack.getItemDamage() && ItemStack.areItemStackTagsEqual(sample, stack));
    }

    /** Effective capacity including installed parts. */
    public int capacity(ItemStack stack) {
        return gun(stack).capacity(stack);
    }

    public FireMode mode(ItemStack stack) {
        return gun(stack).mode(stack);
    }

    public String ammunition(ItemStack stack) {
        return gun(stack).ammunition(stack);
    }

    /** Server-confirmed half-angle of the previous paid shot in degrees. */
    public float lastSpread(ItemStack stack) {
        return gun(stack).lastSpread(stack);
    }

    public float zoom(ItemStack stack) {
        return gun(stack).modifier(stack, true);
    }

    public float recoil(ItemStack stack) {
        return gun(stack).modifier(stack, false);
    }

    public int loaded(ItemStack stack) {
        return gun(stack).magazine(stack)
            .total();
    }

    /** Uses the same item, metadata and tag checks as the server's reload. */
    public int reserve(ItemStack stack, InventoryPlayer inventory) {
        String ammo = ammunition(stack);
        long count = 0;
        for (ItemStack slot : inventory.mainInventory) if (accepts(ammo, slot)) count += slot.stackSize;
        return (int) Math.min(Integer.MAX_VALUE, count);
    }

    public enum Action {
        SHOT,
        HIT,
        RELOAD,
        DRY
    }

    /** World tick of a server-accepted action, or -1 if none. */
    public long actionTick(ItemStack stack, Action action) {
        return gun(stack).actionTick(stack, action);
    }

    public double damage(ItemStack stack) {
        return gun(stack).damage(stack);
    }

    /** Local part ID, or an empty string for an unoccupied slot. */
    public String installed(ItemStack stack, String slot) {
        return gun(stack).installed(stack, slot);
    }

    private StandardGun gun(ItemStack stack) {
        if (stack != null && stack.getItem() instanceof StandardGun) {
            StandardGun gun = (StandardGun) stack.getItem();
            if (catalog.guns()
                .get(gun.name) == gun) return gun;
        }
        throw new IllegalArgumentException("Expected a gun from this kit");
    }

    Part fitting(String gun, String id) {
        return allows(gun, id) ? catalog.parts()
            .get(id) : null;
    }

    static final class Part extends Item {

        final String name, slot;
        final double addend, multiplier;
        GunScript.Attachment script;

        Part(String name, String slot, double addend, double multiplier) {
            this.name = name;
            this.slot = slot;
            this.addend = addend;
            this.multiplier = multiplier;
            setMaxStackSize(1);
        }
    }

    public static final class Builder {

        private final String owner;
        private final boolean fps;
        private final Map<String, Item> items = new LinkedHashMap<>();
        private final Map<String, StandardGun> guns = new LinkedHashMap<>();
        private final Map<String, Part> parts = new LinkedHashMap<>();
        private final Map<String, Item> rounds = new LinkedHashMap<>();
        private final Map<String, ItemStack> references = new LinkedHashMap<>();
        private final Map<String, Set<String>> fittings = new LinkedHashMap<>();
        private CreativeTabs tab = CreativeTabs.tabCombat;
        private boolean registered;

        Builder(String owner, boolean fps) {
            this.fps = fps;
            this.owner = identifier(owner);
        }

        public Builder tab(CreativeTabs tab) {
            checkOpen();
            this.tab = Objects.requireNonNull(tab);
            return this;
        }

        public Builder ammo(String name) {
            Item ammo = new Item();
            declare(name, ammo, "minecraft:flint");
            rounds.put(name, ammo);
            return this;
        }

        /** Bind one existing item variant without registering, renaming or changing the source item. */
        public Builder ammo(String name, ItemStack sample) {
            checkOpen();
            identifier(name);
            if (sample == null || sample.getItem() == null || sample.stackSize < 1)
                throw new IllegalArgumentException("Missing ammunition sample: " + name);
            if (items.containsKey(name) || references.containsKey(name))
                throw new IllegalArgumentException("Duplicate item: " + name);
            ItemStack copy = sample.copy();
            copy.stackSize = 1;
            references.put(name, copy);
            rounds.put(name, copy.getItem());
            return this;
        }

        /** Damage is (base + sum of addends) times the product of multipliers. One part per slot. */
        public Builder attachment(String name, String slot, double addend, double multiplier) {
            if (!(Math.abs(addend) <= Float.MAX_VALUE && multiplier >= 0 && multiplier <= Float.MAX_VALUE))
                throw new IllegalArgumentException("Invalid attachment modifier");
            Part part = new Part(name, identifier(slot), addend, multiplier);
            declare(name, part, "minecraft:iron_ingot");
            parts.put(name, part);
            return this;
        }

        /** Capacity includes the chamber. Range is in blocks. Reloading an empty gun takes 20 server ticks. */
        public Builder gun(String name, String ammo, int capacity, int rpm, double damage, double range) {
            if (capacity < 1 || capacity == Integer.MAX_VALUE
                || rpm < 1
                || rpm > 1200
                || !(damage > 0 && damage <= Float.MAX_VALUE)
                || !(range > 0 && range <= 96))
                throw new IllegalArgumentException("Invalid gun configuration: " + name);
            StandardGun gun = new StandardGun(name, identifier(ammo), capacity, rpm, damage, range);
            declare(name, gun, "minecraft:bow_standby");
            guns.put(name, gun);
            return this;
        }

        /**
         * Load assets/&lt;owner&gt;/firearms/&lt;name&gt;.json and install the model, motion, sounds and HUD.
         * Declare a custom ammo binding first, or let this method create the round automatically.
         */
        public Builder standard(String name) {
            checkOpen();
            GunScript script = GunScript.load(owner, identifier(name), fps);
            if (name.equals(script.ammo) || items.containsKey(name) || references.containsKey(name))
                throw new IllegalArgumentException("Duplicate item: " + name);
            if (!rounds.containsKey(script.ammo)) ammo(script.ammo);
            for (String id : script.variants) if (!rounds.containsKey(id)) ammo(id);
            script.attachments.forEach((id, part) -> {
                attachment(id, part.slot, part.damageBonus, part.damageMultiplier);
                parts.get(id).script = part;
                if (part.icon != null) texture(id, part.icon);
            });
            script.slots.values()
                .forEach(ids -> ids.forEach(id -> allow(name, id)));
            gun(name, script.ammo, script.capacity, script.rpm, script.damage, script.range);
            if (!script.fps && script.automatic) automatic(name);
            if (script.icon != null) texture(name, script.icon);
            guns.get(name).script = script;
            return this;
        }

        /** Hold use to fire at the configured rate. The default is one attempt per vanilla use action. */
        public Builder automatic(String name) {
            checkOpen();
            StandardGun gun = guns.get(name);
            if (gun == null) throw new IllegalArgumentException("Unknown gun: " + name);
            gun.automatic = true;
            return this;
        }

        public Builder allow(String gun, String... attachments) {
            checkOpen();
            for (String id : attachments) fittings.computeIfAbsent(gun, key -> new LinkedHashSet<>())
                .add(id);
            return this;
        }

        /** Give a declared item a sprite such as "example:carbine" from textures/items/carbine.png. */
        public Builder texture(String name, String resource) {
            if (registered || !items.containsKey(name)
                || resource == null
                || !resource.matches("[a-z0-9_.-]+:[a-z0-9_.-]+(/[a-z0-9_.-]+)*")
                || resource.contains("..")) throw new IllegalArgumentException("Invalid item texture: " + name);
            items.get(name)
                .setTextureName(resource);
            return this;
        }

        public Firearms register() {
            checkOpen();
            ModContainer mod = Loader.instance()
                .activeModContainer();
            if (mod == null || !owner.equals(mod.getModId())
                || !Loader.instance()
                    .isInState(LoaderState.PREINITIALIZATION))
                throw new IllegalStateException("Register firearms from " + owner + " preInit");
            Firearms kit = new Firearms(this);
            for (String name : items.keySet()) {
                if (GameRegistry.findItem(owner, name) != null)
                    throw new IllegalArgumentException("Duplicate registry name: " + owner + ":" + name);
            }
            if (guns.values()
                .stream()
                .anyMatch(gun -> gun.automatic)) AutomaticUse.install();
            if (guns.values()
                .stream()
                .anyMatch(StandardGun::fps)) GunControls.install(StandardGun::tick);
            registered = true;
            guns.values()
                .forEach(gun -> gun.kit = kit);
            items.forEach((name, item) -> GameRegistry.registerItem(item.setCreativeTab(tab), name));
            guns.values()
                .forEach(
                    gun -> AutomaticUse.bind(kit, gun, gun.ammo, gun.capacity, gun.rpm, gun.automatic, gun.script));
            rounds.forEach((name, item) -> MobFirearms.bind(kit, name, item));
            return kit;
        }

        private void checkOpen() {
            if (registered) throw new IllegalStateException("Already registered");
        }

        private void declare(String name, Item item, String sprite) {
            checkOpen();
            if (references.containsKey(name) || items.putIfAbsent(identifier(name), item) != null)
                throw new IllegalArgumentException("Duplicate item: " + name);
            item.setUnlocalizedName(owner + "." + name)
                .setTextureName(sprite);
        }

        private static String identifier(String id) {
            if (id == null || !id.matches("[a-zA-Z0-9_][a-zA-Z0-9_.-]*"))
                throw new IllegalArgumentException("Invalid local name: " + id);
            return id;
        }
    }
}
