// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.holo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

/** Immutable public projection. Voter identities never enter the display protocol. */
public final class HoloView {

    static final String INVALID = "miaokatzecore.holo.invalid";
    static final List<String> KINDS = Collections.unmodifiableList(
        Arrays.asList("text", "notice", "log", "progress", "clock", "gameclock", "countdown", "timer", "vote"));
    static final int LINE_LIMIT = 6;
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    public final String id, kind, yes, no;
    /** Only present on caller-owned action labels. This does not add a world directory type. */
    public final String actionHint;
    public final int dimension, range;
    public final double x, y, z;
    public final long revision, value, max;
    public final List<String> lines;

    /**
     * An unregistered countdown for a caller-owned world renderer. Reuse it until the text, deadline or range
     * changes. The caller supplies the camera-relative anchor at draw time.
     */
    public static HoloView localCountdown(List<String> lines, long endMillis, int range) {
        return new HoloView("local", 0, 0, 0, 0, 1, "countdown", lines, range, endMillis, 0, "", "");
    }

    /**
     * Private, camera-facing action label. No vote counts or player state enter the global registry.
     * Retain the immutable snapshot until the content changes.
     */
    public static HoloView localActions(List<String> lines, String hint, String left, String right, int range) {
        checkText(hint, 64);
        checkText(left, 8);
        checkText(right, 8);
        check(
            !left.trim()
                .equals(right.trim()));
        return new HoloView("local", 0, 0, 0, 0, 1, "text", lines, range, 0, 0, left, right, hint);
    }

    HoloView(String id, int dimension, double x, double y, double z, long revision, String kind, List<String> lines,
        int range, long value, long max, String yes, String no) {
        this(id, dimension, x, y, z, revision, kind, lines, range, value, max, yes, no, null);
    }

    private HoloView(String id, int dimension, double x, double y, double z, long revision, String kind,
        List<String> lines, int range, long value, long max, String yes, String no, String actionHint) {
        check(
            id != null && ID.matcher(id)
                .matches() && KINDS.contains(kind));
        check(Math.abs(x) < 30000000 && Math.abs(z) < 30000000 && y >= 0 && y <= 256);
        check(revision > 0 && range >= 4 && range <= 96);
        check(lines != null && !lines.isEmpty() && lines.size() <= LINE_LIMIT);
        for (String line : lines) checkText(line, 64);
        if ("progress".equals(kind)) check(value >= 0 && value <= max && max > 0 && max <= 1000000000);
        if ("vote".equals(kind)) {
            checkText(yes, 8);
            checkText(no, 8);
            check(
                !yes.trim()
                    .equals(no.trim()) && value >= 0 && max >= 0);
        }
        if ("countdown".equals(kind) || "timer".equals(kind)) check(value > 0);
        this.id = id;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.revision = revision;
        this.range = range;
        this.kind = kind;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
        this.value = value;
        this.max = max;
        this.actionHint = actionHint;
        boolean pair = actionHint != null || "vote".equals(kind);
        this.yes = pair ? yes : "";
        this.no = pair ? no : "";
    }

    static void check(boolean valid) {
        if (!valid) throw new IllegalArgumentException(INVALID);
    }

    private static void checkText(String text, int size) {
        check(
            text != null && !text.trim()
                .isEmpty() && text.length() <= size);
        for (int i = 0; i < text.length(); i++) check(!Character.isISOControl(text.charAt(i)));
    }

    int chunkX() {
        return (int) Math.floor(x) >> 4;
    }

    int chunkZ() {
        return (int) Math.floor(z) >> 4;
    }

    boolean samePoll(String type, List<String> content, String a, String b) {
        return "vote".equals(kind) && kind.equals(type) && lines.equals(content) && yes.equals(a) && no.equals(b);
    }

    HoloView counted(boolean support) {
        return new HoloView(
            id,
            dimension,
            x,
            y,
            z,
            revision,
            kind,
            lines,
            range,
            value + (support ? 1 : 0),
            max + (support ? 0 : 1),
            yes,
            no);
    }

    NBTTagCompound encode() {
        check(actionHint == null);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("id", id);
        tag.setString("kind", kind);
        tag.setInteger("dim", dimension);
        tag.setDouble("x", x);
        tag.setDouble("y", y);
        tag.setDouble("z", z);
        tag.setLong("rev", revision);
        tag.setInteger("range", range);
        tag.setLong("value", value);
        tag.setLong("max", max);
        tag.setString("yes", yes);
        tag.setString("no", no);
        NBTTagList content = new NBTTagList();
        for (String line : lines) content.appendTag(new NBTTagString(line));
        tag.setTag("lines", content);
        return tag;
    }

    static HoloView decode(NBTTagCompound tag) {
        NBTTagList content = tag.getTagList("lines", 8);
        check(content.tagCount() <= LINE_LIMIT);
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < content.tagCount(); i++) lines.add(content.getStringTagAt(i));
        return new HoloView(
            tag.getString("id"),
            tag.getInteger("dim"),
            tag.getDouble("x"),
            tag.getDouble("y"),
            tag.getDouble("z"),
            tag.getLong("rev"),
            tag.getString("kind"),
            lines,
            tag.getInteger("range"),
            tag.getLong("value"),
            tag.getLong("max"),
            tag.getString("yes"),
            tag.getString("no"));
    }
}
