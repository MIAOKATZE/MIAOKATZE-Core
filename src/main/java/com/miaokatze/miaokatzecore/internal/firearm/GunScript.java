// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.internal.firearm;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.miaokatze.miaokatzecore.api.animation.ResourceId;

/** Common-side, data-only firearm definition. Model bytes stay on the client. */
public final class GunScript {

    public String model, texture, icon, ammo, fireSound, reloadSound;
    public int capacity = 30, rpm = 600, reloadTicks = 20;
    public boolean automatic = true;
    public double damage = 6, range = 64;
    public float scale = 1, kick = .10f, rise = 5, recoverTicks = 4, tilt = 38, lower = .28f;
    public float[] first = { 0, 0, 0, 0, 0, 0 }, third = { 0, 0, 0, 0, 0, 0 };

    private GunScript(String owner, String id) {
        model = owner + ":models/firearms/" + id + ".obj";
        ammo = id + "_round";
        fireSound = "random.explode";
        reloadSound = "random.click";
    }

    public static GunScript load(String owner, String name) {
        String path = "/assets/" + owner + "/firearms/" + name + ".json";
        InputStream data = GunScript.class.getResourceAsStream(path);
        if (data == null) throw new IllegalArgumentException("Missing firearm definition " + path);
        try (JsonReader input = new JsonReader(new InputStreamReader(data, StandardCharsets.UTF_8))) {
            GunScript script = new GunScript(owner, name);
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
