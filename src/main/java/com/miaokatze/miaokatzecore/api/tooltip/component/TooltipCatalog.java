// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.api.tooltip.component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import net.minecraft.item.ItemStack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** A localized, explicit set of component definitions. No global text scanning. */
public final class TooltipCatalog {

    private final String domain;
    private final Map<String, Map<String, JsonObject>> locales = new HashMap<>();

    public TooltipCatalog(String domain) {
        this.domain = domain;
    }

    private Map<String, JsonObject> read(String locale) {
        String path = "/assets/" + domain + "/tooltip/" + locale + ".json";
        try (InputStream in = TooltipCatalog.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing " + path);
            JsonObject doc = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                .getAsJsonObject();
            Map<String, JsonObject> index = new HashMap<>();
            for (JsonElement e : doc.getAsJsonArray("items")) {
                JsonObject item = e.getAsJsonObject();
                String id = item.get("id")
                    .getAsString();
                if (index.put(id, item.getAsJsonObject("tiers")) != null)
                    throw new IllegalArgumentException("Duplicate tooltip: " + id);
            }
            if (doc.has("aliases")) for (Map.Entry<String, JsonElement> alias : doc.getAsJsonObject("aliases")
                .entrySet()) {
                    JsonObject tiers = index.get(
                        alias.getValue()
                            .getAsString());
                    if (tiers == null || index.put(alias.getKey(), tiers) != null)
                        throw new IllegalArgumentException("Invalid tooltip alias: " + alias.getKey());
                }
            return index;
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    public synchronized JsonObject tiers(String language, String id) {
        String locale = "zh_CN".equalsIgnoreCase(language) ? "zh_CN" : "en_US";
        JsonObject result = locales.computeIfAbsent(locale, this::read)
            .get(id);
        if (result == null) throw new IllegalArgumentException("Missing tooltip: " + domain + "/" + id);
        return result;
    }

    public static NativeTooltipPage begin(ItemStack stack, JsonObject tiers) {
        NativeTooltipPage page = NativeTooltipPage.forItem(stack);
        if (!tiers.has("quick")) return page.singleTier();
        return tiers.has("detail") ? page : page.twoTiers();
    }

    /** Append only owner-defined data blocks through the binding callback. */
    public static void render(NativeTooltipPage page, JsonObject tiers,
        BiConsumer<JsonObject, NativeTooltipPage> binding) {
        String tier = page.tier()
            .name()
            .toLowerCase(java.util.Locale.ROOT);
        for (JsonElement raw : tiers.getAsJsonArray(tier)) {
            JsonObject block = raw.getAsJsonObject();
            if (block.has("binding") || block.has("headerBinding") || !NativeTooltipBlocks.append(page, block))
                binding.accept(block, page);
        }
    }

    public NativeTooltipPage page(ItemStack stack, String language, String id,
        BiConsumer<JsonObject, NativeTooltipPage> binding) {
        JsonObject tiers = tiers(language, id);
        NativeTooltipPage page = begin(stack, tiers);
        render(page, tiers, binding);
        return page;
    }
}
