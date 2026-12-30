// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.internal.firearm;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.miaokatze.miaokatzecore.api.animation.ResourceId;
import com.miaokatze.miaokatzecore.api.firearm.FireMode;

/** Common-side, data-only firearm definition. Model bytes stay on the client. */
public final class GunScript {

    public String model, texture, icon, ammo, fireSound, reloadSound;
    public int capacity = 30, rpm = 600, reloadTicks = 20;
    public boolean automatic = true;
    public double damage = 6, range = 64;
    public float scale = 1, kick = .10f, rise = 5, recoverTicks = 4, tilt = 38, lower = .28f;
    public float[] first = { 0, 0, 0, 0, 0, 0 }, third = { 0, 0, 0, 0, 0, 0 };

    public boolean fps, direct;
    public float zoom = 1.5f;
    public float hipSpread, aimSpread;
    public int aimTicks = 4, burst = 3;
    public String drySound = "random.click";
    public float[] aim;
    public final List<FireMode> modes = new ArrayList<>();
    public final List<String> variants = new ArrayList<>();
    public final Map<String, Set<String>> slots = new LinkedHashMap<>();
    public final Map<String, Attachment> attachments = new LinkedHashMap<>();

    public static final class Attachment {

        public String slot, model, texture, icon;
        public float zoom, damageBonus, damageMultiplier = 1, recoilMultiplier = 1;
        public int capacityBonus;
        public final float[] pose = new float[6];

        private Attachment(JsonReader input) throws IOException {
            Set<String> fields = new HashSet<>();
            input.beginObject();
            while (input.hasNext()) {
                String key = input.nextName();
                if (!fields.add(key)) throw new IllegalArgumentException("Duplicate attachment field " + key);
                switch (key) {
                    case "slot":
                        slot = string(input);
                        break;
                    case "model":
                        model = resource(input);
                        break;
                    case "texture":
                        texture = resource(input);
                        break;
                    case "icon":
                        icon = resource(input);
                        break;
                    case "pose":
                        pose(input, pose);
                        break;
                    case "zoom":
                        zoom = number(input, 1, 16);
                        break;
                    case "damageBonus":
                        damageBonus = number(input, -Float.MAX_VALUE, Float.MAX_VALUE);
                        break;
                    case "damageMultiplier":
                        damageMultiplier = number(input, 0, Float.MAX_VALUE);
                        break;
                    case "recoilMultiplier":
                        recoilMultiplier = number(input, 0, 4);
                        break;
                    case "capacityBonus":
                        capacityBonus = integer(input, 0, 65535);
                        break;
                    default:
                        throw new IllegalArgumentException("Unknown attachment field " + key);
                }
            }
            input.endObject();
            if (slot == null || (model != null && !model.endsWith(".obj"))
                || (texture != null && (model == null || !texture.endsWith(".png"))))
                throw new IllegalArgumentException("Expected slot, optional OBJ and PNG");
        }
    }

    private static Set<String> names(JsonReader input) throws IOException {
        input.beginArray();
        Set<String> names = new LinkedHashSet<>();
        while (input.hasNext()) {
            String value = string(input);
            if (!names.add(value)) throw new IllegalArgumentException("Duplicate entry " + value);
        }
        input.endArray();
        if (names.isEmpty()) throw new IllegalArgumentException("Empty list");
        return names;
    }

    private GunScript(String owner, String id) {
        model = owner + ":models/firearms/" + id + ".obj";
        ammo = id + "_round";
        fireSound = "random.explode";
        reloadSound = "random.click";
    }

    public static GunScript load(String owner, String name) {
        return load(owner, name, false);
    }

    public static GunScript load(String owner, String name, boolean defaultFps) {
        String path = "/assets/" + owner + "/firearms/" + name + ".json";
        InputStream data = GunScript.class.getResourceAsStream(path);
        if (data == null) throw new IllegalArgumentException("Missing firearm definition " + path);
        try (JsonReader input = new JsonReader(new InputStreamReader(data, StandardCharsets.UTF_8))) {
            GunScript script = new GunScript(owner, name);
            script.fps = defaultFps;
            Set<String> fields = new HashSet<>();
            input.beginObject();
            while (input.hasNext()) {
                String field = input.nextName();
                if (!fields.add(field)) throw new IllegalArgumentException("Duplicate " + field);
                switch (field) {
                    case "model":
                        script.model = resource(input);
                        break;
                    case "texture":
                        script.texture = resource(input);
                        break;
                    case "icon":
                        script.icon = resource(input);
                        break;
                    case "fps":
                        script.fps = input.nextBoolean();
                        break;
                    case "direct":
                        script.direct = input.nextBoolean();
                        break;
                    case "variants":
                        script.variants.addAll(names(input));
                        break;
                    case "drySound":
                        script.drySound = resource(input);
                        break;
                    case "aim":
                        script.aim = new float[6];
                        pose(input, script.aim);
                        break;
                    case "hipSpread":
                        script.hipSpread = number(input, 0, 89);
                        break;
                    case "aimSpread":
                        script.aimSpread = number(input, 0, 89);
                        break;
                    case "aimTicks":
                        script.aimTicks = integer(input, 1, 60);
                        break;
                    case "zoom":
                        script.zoom = number(input, 1, 16);
                        break;
                    case "burst":
                        script.burst = integer(input, 2, 32);
                        break;
                    case "modes":
                        for (String value : names(input)) {
                            FireMode mode = "single".equals(value) ? FireMode.SEMI : FireMode.parse(value);
                            if (script.modes.contains(mode)) throw new IllegalArgumentException("Duplicate mode");
                            script.modes.add(mode);
                        }
                        break;
                    case "slots":
                        input.beginObject();
                        while (input.hasNext()) {
                            String slot = input.nextName();
                            if (script.slots.put(slot, names(input)) != null)
                                throw new IllegalArgumentException("Duplicate slot " + slot);
                        }
                        input.endObject();
                        break;
                    case "attachments":
                        input.beginObject();
                        while (input.hasNext()) {
                            String id = input.nextName();
                            if (script.attachments.put(id, new Attachment(input)) != null)
                                throw new IllegalArgumentException("Duplicate attachment " + id);
                        }
                        input.endObject();
                        break;
                    case "ammo":
                        script.ammo = string(input);
                        break;
                    case "fireSound":
                        script.fireSound = resource(input);
                        break;
                    case "reloadSound":
                        script.reloadSound = resource(input);
                        break;
                    case "capacity":
                        script.capacity = integer(input, 1, Integer.MAX_VALUE - 1);
                        break;
                    case "rpm":
                        script.rpm = integer(input, 1, 1200);
                        break;
                    case "automatic":
                        script.automatic = input.nextBoolean();
                        break;
                    case "damage":
                        script.damage = number(input, Float.MIN_NORMAL, Float.MAX_VALUE);
                        break;
                    case "range":
                        script.range = number(input, .01f, 96);
                        break;
                    case "reloadTicks":
                        script.reloadTicks = integer(input, 1, 1200);
                        break;
                    case "scale":
                        script.scale = number(input, .00001f, 128);
                        break;
                    case "kick":
                        script.kick = number(input, 0, 4);
                        break;
                    case "rise":
                        script.rise = number(input, -90, 90);
                        break;
                    case "recoverTicks":
                        script.recoverTicks = number(input, .25f, 40);
                        break;
                    case "tilt":
                        script.tilt = number(input, -180, 180);
                        break;
                    case "lower":
                        script.lower = number(input, 0, 4);
                        break;
                    case "first":
                        pose(input, script.first);
                        break;
                    case "third":
                        pose(input, script.third);
                        break;
                    default:
                        throw new IllegalArgumentException("Unknown field " + field);
                }
            }
            input.endObject();
            if (input.peek() != JsonToken.END_DOCUMENT || !script.model.endsWith(".obj")
                || (script.texture != null && !script.texture.endsWith(".png")))
                throw new IllegalArgumentException("Expected one definition with an OBJ and optional PNG");
            if (!script.fps && (!script.modes.isEmpty() || script.direct || !script.variants.isEmpty()))
                throw new IllegalArgumentException("modes, direct and variants require fps");
            if (!script.fps && (script.hipSpread != 0 || script.aimSpread != 0))
                throw new IllegalArgumentException("Spread requires fps");
            if (script.variants.contains(script.ammo)) throw new IllegalArgumentException("Duplicate base round");
            if (script.modes.isEmpty()) script.modes.add(script.automatic ? FireMode.AUTO : FireMode.SEMI);
            if (script.fps && !fields.contains("first")) script.first = new float[] { .20f, -.22f, -.87f, 0, 0, 0 };
            if (script.aim == null) script.aim = script.fps ? new float[] { 0, -.165f, -.87f, 0, 0, 0 } : script.first;
            return script;
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Invalid firearm definition " + path, e);
        }
    }

    private static String string(JsonReader input) throws IOException {
        if (input.peek() != JsonToken.STRING) throw new IllegalArgumentException("Expected a string");
        return input.nextString();
    }

    private static String resource(JsonReader input) throws IOException {
        return ResourceId.parse(string(input))
            .toString();
    }

    private static int integer(JsonReader input, int min, int max) throws IOException {
        if (input.peek() != JsonToken.NUMBER) throw new IllegalArgumentException("Expected an integer");
        int n = input.nextInt();
        if (n < min || n > max) throw new IllegalArgumentException("Out of range: " + n);
        return n;
    }

    private static float number(JsonReader input, float min, float max) throws IOException {
        if (input.peek() != JsonToken.NUMBER) throw new IllegalArgumentException("Expected a number");
        float n = (float) input.nextDouble();
        if (!(n >= min && n <= max)) throw new IllegalArgumentException("Out of range: " + n);
        return n;
    }

    private static void pose(JsonReader input, float[] result) throws IOException {
        input.beginArray();
        for (int i = 0; i < 6; i++) result[i] = number(input, -360, 360);
        input.endArray();
    }
}
