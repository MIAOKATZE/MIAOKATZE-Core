// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.tooltip;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.apache.logging.log4j.LogManager;

import com.miaokatze.miaokatzecore.api.io.AtomicFilePublisher;

import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.common.registry.GameRegistry;

/** Opt-in presentation state. No ItemStack, NBT, server state or translated label is used as storage. */
public final class TooltipPages {

    private static final Properties prefs = new Properties();
    private static final Set<String> introductoryItems = ConcurrentHashMap.newKeySet();
    private static final java.util.Map<String, Long> firstShown = new ConcurrentHashMap<>();
    private static Path file;
    private static boolean dirty;

    private static Supplier<String> detailLabel = () -> "V";
    private static Supplier<String> tierLabel = () -> "Z";

    private TooltipPages() {}

    public static String tierKeyLabel() {
        return tierLabel.get();
    }

    public static String detailKeyLabel() {
        return detailLabel.get();
    }

    public static void bindLabels(Supplier<String> details, Supplier<String> effects) {
        detailLabel = details;
        tierLabel = effects;
    }

    public static void load(Path path) {
        file = path;
        dirty = false;
        firstShown.clear();
        prefs.clear();
        if (Files.isRegularFile(path)) try (java.io.InputStream in = Files.newInputStream(path)) {
            prefs.load(in);
        } catch (IOException | IllegalArgumentException e) {
            LogManager.getLogger("MIAOKATZE-Core")
                .warn("Cannot read local tooltip preferences", e);
        }
    }

    public static String identity(ItemStack stack) {
        if (stack == null) return "";
        Item item = stack.getItem();
        // Forge 1.7.10's unique identifier lookup assumes the item already has a registry name.
        if (item == null || GameData.getItemRegistry()
            .getNameForObject(item) == null) return "";
        GameRegistry.UniqueIdentifier id = GameRegistry.findUniqueIdentifierFor(item);
        if (id == null) return "";
        int meta = stack.getHasSubtypes() || "gregtech:gt.blockmachines".equals(id.toString()) ? stack.getItemDamage()
            : 0;
        return id + "@" + meta;
    }

    public static String warning(ItemStack stack, String message) {
        long phase = TooltipAnimationClock.nowNanos() / 1000000L % 2400L;
        String color = animation(identity(stack)) && phase >= 700 && phase < 1700 ? "§e" : "§6";
        return color + "» §l" + message + "§r";
    }

    /** Building item text (including NEI indexing) must never count as seeing it. */
    public static String firstLook(ItemStack stack, String line) {
        String key = identity(stack);
        if (key.isEmpty()) return line;
        introductoryItems.add(key);
        return introductoryColor(key) + line;
    }

    public static void rendered(String key) {
        if (file != null && introductoryItems.contains(key) && animation(key)) beginFirstLook(key);
    }

    static void controlRendered(String id) {
        if (file != null) beginFirstLook("control." + id);
    }

    static String controlLabel(String id, String label) {
        return introductoryColor("control." + id) + label + "§r";
    }

    private static void beginFirstLook(String key) {
        if (prefs.getProperty("seen." + key) != null) return;
        prefs.setProperty("seen." + key, "true");
        firstShown.put(key, TooltipAnimationClock.nowNanos());
        dirty = true;
    }

    private static String introductoryColor(String key) {
        Long start = firstShown.get(key);
        if (start == null || !animation(key)) return "";
        long age = TooltipAnimationClock.nowNanos() - start;
        if (age >= 1000000000L) {
            firstShown.remove(key, start);
            return "";
        }
        return age < 600000000L ? "§e" : "§6";
    }

    /** Shared read-only animation policy for text, native components and art. */
    public static boolean animationEnabled(String key) {
        return animation(key);
    }

    static boolean animation(String key) {
        return !"false".equals(prefs.getProperty("animation." + key));
    }

    /** Coalesce observation-only marks at the existing GUI lifecycle; rendering never writes files. */
    public static void flush() {
        if (dirty && file != null) save();
    }

    private static void save() {
        dirty = true;
        try (java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            prefs.store(out, "Local tooltip preferences; missing entries are enabled");
            Files.createDirectories(file.getParent());
            AtomicFilePublisher.publishAtomic(file, out.toByteArray());
            dirty = false;
        } catch (IOException e) {
            LogManager.getLogger("MIAOKATZE-Core")
                .warn("Cannot save local tooltip preferences", e);
        }
    }
}
