// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import net.minecraft.item.ItemStack;

/**
 * Opt in on a gun item, not on its ammunition or attachments. The provider supplies a nonzero item
 * enchantability and uses FirearmEnchantments at launch and payment. Looting is the vanilla enchantment.
 */
public interface EnchantableGun {

    /** Override for items that also represent non-gun variants. */
    default boolean isGun(ItemStack stack) {
        return true;
    }

    /** A non-ballistic gun can opt into Looting alone, leaving its own enchantments to its provider. */
    default boolean supportsBulletEnchantments(ItemStack stack) {
        return true;
    }
}
