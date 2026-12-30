// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.core;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/**
 * Dual-runtime localization helper:
 * 1. Uses native Minecraft I18n.format(key, args) directly when loaded by LanguageManager.
 * 2. Falls back to loading assets/miaoui/lang/<locale>.lang via ResourceManager/ClassLoader + en_US fallback.
 */
public final class MiaoI18n {

    private static final Map<String, Map<String, String>> CACHE = new HashMap<>();

    private MiaoI18n() {}

    public static synchronized void clearTranslations() {
        CACHE.clear();
    }

    public static String currentLocale() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.gameSettings != null
                && mc.gameSettings.language != null
                && !mc.gameSettings.language.trim()
                    .isEmpty()) {
                return mc.gameSettings.language;
            }
        } catch (Throwable ignored) {}
        return "zh_CN";
    }

    public static String tr(String key, Object... args) {
        if (key == null || key.isEmpty()) return "";
        Object[] safeArgs = args == null ? new Object[0] : args;
        try {
            String mcText = I18n.format(key, safeArgs);
            if (mcText != null && !mcText.equals(key) && !mcText.startsWith("Format error:")) {
                return mcText;
            }
        } catch (Throwable ignored) {}

        String raw = resolveRaw(key);
        if (safeArgs.length == 0) return raw;
        try {
            return String.format(raw, safeArgs);
        } catch (Throwable ignored) {
            return raw;
        }
    }

    private static String resolveRaw(String key) {
        String loc = currentLocale();
        String hit = loadLang(loc).get(key);
        if (hit != null) return hit;
        if (!"en_US".equals(loc)) {
            String en = loadLang("en_US").get(key);
            if (en != null) return en;
        }
        return key;
    }

    private static synchronized Map<String, String> loadLang(String locale) {
        Map<String, String> cached = CACHE.get(locale);
        if (cached != null) return cached;
        Map<String, String> map = new HashMap<>();
        InputStream in = null;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.getResourceManager() != null) {
                in = mc.getResourceManager()
                    .getResource(new ResourceLocation("miaoui", "lang/" + locale + ".lang"))
                    .getInputStream();
            }
        } catch (Throwable ignored) {}
        if (in == null) {
            ClassLoader cl = MiaoI18n.class.getClassLoader();
            if (cl != null) in = cl.getResourceAsStream("assets/miaoui/lang/" + locale + ".lang");
        }
        if (in != null) {
            try (InputStream closeMe = in;
                BufferedReader br = new BufferedReader(new InputStreamReader(closeMe, StandardCharsets.UTF_8))) {
                for (String line; (line = br.readLine()) != null;) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                    int eq = trimmed.indexOf('=');
                    if (eq > 0) map.put(
                        trimmed.substring(0, eq)
                            .trim(),
                        trimmed.substring(eq + 1));
                }
            } catch (Throwable ignored) {}
        }
        CACHE.put(locale, map);
        return map;
    }
}
