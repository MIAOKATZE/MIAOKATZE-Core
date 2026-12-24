// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Register a set of standard items in the calling mod's preInit. IDs are local registry names.
 * Each returned kit owns its compatibility rules and item identities. No event or tick handler is required.
 */
public final class Firearms {

    private final Map<String, Item> items;
    private final FirearmCatalog<String, StandardGun, Item, Part> catalog;

    private Firearms(Builder builder) {
        items = new LinkedHashMap<>(builder.items);
        FirearmCatalog.Builder<String, StandardGun, Item, Part> rules = FirearmCatalog
            .builder(builder.guns, builder.rounds, builder.parts);
        builder.guns.forEach(
            (name, gun) -> {
                if (!builder.rounds.containsKey(gun.ammo))
                    throw new IllegalArgumentException("Unknown ammo: " + gun.ammo);
            });
        builder.fittings.forEach((gun, parts) -> {
            parts.forEach(part -> rules.direct(gun, part));
            // Bound every possible assembly without enumerating combinations or multiplying mutually exclusive parts.
            Map<String, Double> additions = new LinkedHashMap<>();
            Map<String, Double> scales = new LinkedHashMap<>();
            for (String id : parts) {
                Part part = builder.parts.get(id);
                additions.merge(part.slot, Math.abs(part.addend), Math::max);
                scales.merge(part.slot, Math.max(1, part.multiplier), Math::max);
            }
            double limit = Math.max(1, builder.guns.get(gun).damage);
            for (double extra : additions.values()) limit += extra;
            for (double scale : scales.values()) limit *= scale;
            if (limit > Float.MAX_VALUE) throw new IllegalArgumentException("Damage overflow: " + gun);
        });
        catalog = rules.build();
    }

    public static Builder builder(String modId) {
        return new Builder(modId);
    }

    public Item item(String name) {
        Item item = items.get(name);
        if (item == null) throw new IllegalArgumentException("Unknown item: " + name);
        return item;
    }

    public boolean allows(String gun, String attachment) {
        return catalog.direct(gun, attachment);
    }

    public int loaded(ItemStack stack) {
        return gun(stack).magazine(stack)
            .total();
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
        private final Map<String, Item> items = new LinkedHashMap<>();
        private final Map<String, StandardGun> guns = new LinkedHashMap<>();
        private final Map<String, Part> parts = new LinkedHashMap<>();
        private final Map<String, Item> rounds = new LinkedHashMap<>();
        private final Map<String, Set<String>> fittings = new LinkedHashMap<>();
        private CreativeTabs tab = CreativeTabs.tabCombat;
        private boolean registered;

        private Builder(String owner) {
            this.owner = identifier(owner);
        }

        public Builder tab(CreativeTabs tab) {
            this.tab = Objects.requireNonNull(tab);
            return this;
        }

        public Builder ammo(String name) {
            Item ammo = new Item();
            declare(name, ammo, "minecraft:flint");
            rounds.put(name, ammo);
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

        public Builder allow(String gun, String... attachments) {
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
            if (registered) throw new IllegalStateException("Already registered");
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
            registered = true;
            guns.values()
                .forEach(gun -> gun.kit = kit);
            items.forEach((name, item) -> GameRegistry.registerItem(item.setCreativeTab(tab), name));
            return kit;
        }

        private void declare(String name, Item item, String sprite) {
            if (registered) throw new IllegalStateException("Already registered");
            if (items.putIfAbsent(identifier(name), item) != null)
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
