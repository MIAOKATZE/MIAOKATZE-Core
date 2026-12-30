// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.item.ItemStack;

import gregtech.api.enums.ConfigCategories;
import gregtech.api.util.GTConfig;

/** Shared ballistic enchantments. Numeric IDs and config/translation keys must survive the change of owner. */
public final class FirearmEnchantments extends Enchantment {

    private static final String[] NAMES = { "piercing", "incendiary", "hollowPoint", "economy" };
    private static final List<Enchantment> BOOKS = new ArrayList<>();
    public static FirearmEnchantments piercing, incendiary, hollowPoint, economy;

    FirearmEnchantments(int id, String name) {
        super(id, 5, EnumEnchantmentType.weapon);
        setName("gtsr." + name);
    }

    /** Runs during Core init after GT preInit. Never auto-reassign IDs in a saved world. */
    public static void init() {
        if (piercing != null) return;
        if (GTConfig.sConfigFileIDs == null) throw new IllegalStateException("GT enchantment IDs are not ready");
        int[] ids = configuredIds();
        if (legacyOwner(ids)) return;
        requireAvailable(NAMES, ids);
        piercing = new FirearmEnchantments(ids[0], NAMES[0]);
        incendiary = new FirearmEnchantments(ids[1], NAMES[1]);
        hollowPoint = new FirearmEnchantments(ids[2], NAMES[2]);
        economy = new FirearmEnchantments(ids[3], NAMES[3]);
        registerBook(piercing);
        registerBook(incendiary);
        registerBook(hollowPoint);
        registerBook(economy);
        BOOKS.add(Enchantment.looting);
    }

    /** Preflight a provider's full set of legacy IDs before registering any of them. */
    public static int[] configuredIds() {
        int[] ids = new int[NAMES.length];
        for (int i = 0; i < ids.length; i++)
            ids[i] = GTConfig.addIDConfig(ConfigCategories.IDs.enchantments, "GTSR." + NAMES[i], 240 + i);
        return ids;
    }

    // Older providers already registered the full set during GT preInit. Do not replace live objects.
    private static boolean legacyOwner(int[] ids) {
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            if (id < 0 || id >= enchantmentsList.length) return false;
            Enchantment owner = enchantmentsList[id];
            if (owner == null || !("enchantment.gtsr." + NAMES[i]).equals(owner.getName())
                || !"com.miaokatze.gtsr.common.weapons.WeaponEnchantments".equals(
                    owner.getClass()
                        .getName()))
                return false;
        }
        return true;
    }

    public static void requireAvailable(String[] names, int[] ids) {
        if (names.length != ids.length) throw new IllegalArgumentException("Mismatched enchantment names and IDs");
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            boolean conflict = id < 0 || id >= enchantmentsList.length || enchantmentsList[id] != null;
            for (int j = 0; j < i; j++) conflict |= ids[j] == id;
            if (conflict) throw new IllegalStateException(
                "Firearm enchantment ID conflict in GregTech/IDs.cfg [enchantments] GTSR." + names[i] + "=" + id);
        }
    }

    /** Providers may include their own gun-only enchantments in the same native book lists. */
    public static void registerBook(Enchantment enchantment) {
        if (BOOKS.contains(enchantment)) return;
        Enchantment.addToBookList(enchantment);
        BOOKS.add(enchantment);
    }

    public static List<Enchantment> books() {
        return Collections.unmodifiableList(BOOKS);
    }

    public static boolean isGun(ItemStack stack) {
        return stack != null && stack.getItem() instanceof EnchantableGun
            && ((EnchantableGun) stack.getItem()).isGun(stack);
    }

    @Override
    public boolean canApply(ItemStack stack) {
        return isGun(stack) && ((EnchantableGun) stack.getItem()).supportsBulletEnchantments(stack);
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return canApply(stack);
    }

    @Override
    public boolean canApplyTogether(Enchantment other) {
        return other != this && (!(other instanceof FirearmEnchantments) || this == economy || other == economy);
    }

    @Override
    public int getMaxLevel() {
        return this == economy ? 5 : 3;
    }

    @Override
    public int getMinEnchantability(int level) {
        return 8 + level * 8;
    }

    @Override
    public int getMaxEnchantability(int level) {
        return getMinEnchantability(level) + 20;
    }

    /** Clamp untrusted NBT and honor the provider's current eligibility even for existing stacks. */
    public static int level(ItemStack gun, Enchantment enchantment) {
        if (gun == null || enchantment == null || !gun.isItemEnchanted() || !enchantment.canApply(gun)) return 0;
        return Math.max(
            0,
            Math.min(enchantment.getMaxLevel(), EnchantmentHelper.getEnchantmentLevel(enchantment.effectId, gun)));
    }

    public static float damage(ItemStack gun, float base) {
        int ap = level(gun, piercing);
        int fire = ap == 0 ? level(gun, incendiary) : 0;
        int hp = ap == 0 && fire == 0 ? level(gun, hollowPoint) : 0;
        return (float) (base * (1 + .05 * (ap + fire) + .25 * hp));
    }

    public static float penetration(ItemStack gun, float base) {
        int ap = level(gun, piercing);
        int hp = ap == 0 && level(gun, incendiary) == 0 ? level(gun, hollowPoint) : 0;
        return (float) (base * (1 + .2 * ap - .1 * hp));
    }

    public static int fireSeconds(ItemStack gun) {
        return level(gun, piercing) == 0 ? 5 * level(gun, incendiary) : 0;
    }

    /** Apply once per paid round. Never refund waived units on an unload. */
    public static boolean saveRound(ItemStack gun, Random random) {
        int rank = level(gun, economy);
        return rank > 0 && random.nextFloat() < .1f * rank;
    }

    public static int paidUnits(int units, int rank, Random random) {
        if (rank <= 0) return Math.max(0, units);
        float chance = .1f * Math.min(5, rank);
        int paid = 0;
        for (int i = 0; i < units; i++) if (random.nextFloat() >= chance) paid++;
        return paid;
    }
}
