// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.holo;

import java.util.function.BiPredicate;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Immutable world-space panel. The owner chooses the world and authorizes actions. Render and hit testing use
 * the same centered plane, with positive Y pointing down on the screen.
 */
public final class HoloPanel {

    /** Size of the addressable pixel area inside the frame. */
    public static final int WIDTH = 128, HEIGHT = 48;
    public static final int GAME_WIDTH = 256, GAME_HEIGHT = 96;
    public static final int FRAME_WIDTH = 270, FRAME_HEIGHT = 184;
    public static final int ARCADE_FRAME_WIDTH = 270, ARCADE_FRAME_HEIGHT = 180;
    public static final int BUTTON_TOP = 54, BUTTON_HEIGHT = 31, MAX_BUTTONS = 5;
    public static final double SCALE = .01;
    public static final double GAME_SCALE = 1.0 / 60;
    public static final double ARCADE_SCALE = 1.0 / 37.5;
    public static final int ACTION_EDGE = 40, ACTION_GAP = 3, ACTION_HALF_HEIGHT = 6;
    public static final double ACTION_OFFSET = .60, ACTION_SCALE = .025;
    private static final int GAP = 6;

    public final double x, y, z;
    public final int face;
    public final boolean actions, arcade;
    public final int pixelWidth, pixelHeight;
    /** Blocks per layout unit, front visibility radius and maximum distance to the actual hit. */
    public final double scale, range, reach;
    private final int nx, nz;

    private enum Layout {

        PANEL(SCALE, 8, 4.5),
        GAME(GAME_SCALE, 12, 5.5),
        ACTIONS(ACTION_SCALE, 8, 4.5),
        ARCADE(ARCADE_SCALE, 16, 7);

        final double scale, range, reach;

        Layout(double scale, double range, double reach) {
            this.scale = scale;
            this.range = range;
            this.reach = reach;
        }
    }

    /** Center in world coordinates. Use vanilla faces 2 north, 3 south, 4 west, 5 east. */
    public HoloPanel(double x, double y, double z, int face) {
        this(x, y, z, face, Layout.PANEL);
    }

    /** A 4.5 by 3.067 block game panel centered at the given position, with a 256 by 96 pixel field. */
    public static HoloPanel game(double x, double y, double z, int face) {
        return new HoloPanel(x, y, z, face, Layout.GAME);
    }

    /** A native, camera-facing pair of actions. The face only provides a default approach for wayfinding. */
    public static HoloPanel actions(double x, double y, double z, int face) {
        return new HoloPanel(x, y, z, face, Layout.ACTIONS);
    }

    /** Fixed 7.2 by 4.8 block screen with distinct menu and in-game controls. */
    public static HoloPanel arcade(double x, double y, double z, int face) {
        return new HoloPanel(x, y, z, face, Layout.ARCADE);
    }

    private HoloPanel(double x, double y, double z, int face, Layout layout) {
        if (!(Math.abs(x) < 30000000 && Math.abs(z) < 30000000 && y >= 0 && y <= 256 && face >= 2 && face <= 5))
            throw new IllegalArgumentException("Invalid panel position or face");
        this.x = x;
        this.y = y;
        this.z = z;
        this.face = face;
        actions = layout == Layout.ACTIONS;
        arcade = layout == Layout.ARCADE;
        pixelWidth = arcade || layout == Layout.GAME ? GAME_WIDTH : WIDTH;
        pixelHeight = arcade || layout == Layout.GAME ? GAME_HEIGHT : HEIGHT;
        scale = layout.scale;
        range = layout.range;
        reach = layout.reach;
        nx = face == 5 ? 1 : face == 4 ? -1 : 0;
        nz = face == 3 ? 1 : face == 2 ? -1 : 0;
    }

    public static double buttonWidth(int count) {
        if (count < 1 || count > MAX_BUTTONS) throw new IllegalArgumentException("Invalid panel button count");
        return (2.0 * WIDTH + GAP) / count - GAP;
    }

    public static double buttonLeft(int index, int count) {
        return -WIDTH + (buttonWidth(count) + GAP) * index;
    }

    /** Arcade control bounds relative to the center of the frame. Odd dimensions use half-unit edges. */
    public static final class Key {

        public final int x, y, width, height;

        private Key(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        private boolean contains(double u, double v) {
            return u >= x - width * .5 && u < x + width * .5 && v >= y - height * .5 && v < y + height * .5;
        }
    }

    private static final Key[] MENU_TWO = { new Key(-24, 57, 40, 24), new Key(24, 57, 40, 24) };
    private static final Key[] MENU_THREE = { new Key(-46, 57, 40, 24), new Key(0, 57, 40, 24),
        new Key(46, 57, 40, 24) };
    private static final Key[] MENU_FOUR = { new Key(-75, 57, 48, 24), new Key(-27, 57, 40, 24),
        new Key(19, 57, 40, 24), new Key(63, 57, 38, 24) };
    private static final Key FINISH = new Key(-108, 58, 30, 24);
    private static final Key[] PLAY_FOUR = { new Key(-37, 59, 32, 26), new Key(0, 59, 32, 26), new Key(37, 59, 32, 26),
        FINISH };
    private static final Key[] PLAY_FIVE = { new Key(-39, 71, 23, 21), new Key(-13, 46, 23, 21),
        new Key(-13, 71, 23, 21), new Key(13, 71, 23, 21), FINISH };
    private static final Key[] PLAY_SEVEN = { new Key(-69, 71, 23, 21), new Key(-43, 46, 23, 21),
        new Key(-43, 71, 23, 21), new Key(-17, 71, 23, 21), new Key(19, 59, 30, 28), new Key(54, 59, 30, 28), FINISH };

    private static Key[] keys(int count, boolean playing) {
        if (playing) return count == 4 ? PLAY_FOUR : count == 5 ? PLAY_FIVE : count == 7 ? PLAY_SEVEN : null;
        return count == 2 ? MENU_TWO : count == 3 ? MENU_THREE : count == 4 ? MENU_FOUR : null;
    }

    /** Shared rendering and hit geometry. The last in-game key is always separated on the far left. */
    public static Key key(int index, int count, boolean playing) {
        Key[] keys = keys(count, playing);
        if (keys == null || index < 0 || index >= keys.length) throw new IllegalArgumentException("Invalid arcade key");
        return keys[index];
    }

    /** World-space center of a rendered button, ordered left to right as seen from the front. */
    public Vec3 buttonCenter(int index, int count) {
        if (index < 0 || index >= count) throw new IllegalArgumentException("Invalid panel button index");
        if (arcade) return center(key(index, count, false));
        if (actions) {
            if (count != 2) throw new IllegalArgumentException("Expected two actions");
            double u = (index - .5) * (ACTION_GAP + ACTION_EDGE) * ACTION_SCALE;
            return point(u, ACTION_OFFSET);
        }
        double u = (buttonLeft(index, count) + buttonWidth(count) / 2) * scale;
        return point(u, (BUTTON_TOP + BUTTON_HEIGHT / 2.0) * scale);
    }

    /** World-space center of an in-game arcade control. Use buttonCenter for the menu. */
    public Vec3 keyCenter(int index, int count) {
        if (!arcade) throw new IllegalStateException("Expected an arcade panel");
        return center(key(index, count, true));
    }

    private Vec3 center(Key key) {
        return point(key.x * scale, key.y * scale);
    }

    private Vec3 point(double right, double down) {
        return Vec3.createVectorHelper(x + right * nz, y - down, z - right * nx);
    }

    public boolean visibleFrom(double ex, double ey, double ez) {
        double dx = ex - x, dy = ey - y, dz = ez - z;
        return (actions || dx * nx + dz * nz > 0) && dx * dx + dy * dy + dz * dz <= range * range;
    }

    /** Recompute on the server using the live player and the current server-owned button count. */
    public int pick(EntityPlayer player, int buttonCount) {
        return pick(player, buttonCount, false);
    }

    /** Recompute in-game controls separately from the menu, even if both have four keys. */
    public int pickKey(EntityPlayer player, int count) {
        return arcade ? pick(player, count, true) : -1;
    }

    private int pick(EntityPlayer player, int buttonCount, boolean playing) {
        if (player == null || player instanceof FakePlayer || !player.isEntityAlive() || player.isPlayerSleeping())
            return -1;
        World world = player.worldObj;
        if (world == null) return -1;
        // Match Forge EntityPlayer.getPosition(1) on the client. On the server posY is at the feet.
        double ey = player.posY + (player.getEyeHeight() - (world.isRemote ? player.getDefaultEyeHeight() : 0));
        Vec3 eye = Vec3.createVectorHelper(player.posX, ey, player.posZ);
        return pick(
            eye,
            player.getLook(1),
            buttonCount,
            playing,
            Math.toRadians(player.rotationYaw),
            Math.toRadians(player.rotationPitch),
            (start, end) -> clear(world, start, end));
    }

    private static boolean clear(World world, Vec3 eye, Vec3 end) {
        int sx = (int) Math.floor(eye.xCoord), sz = (int) Math.floor(eye.zCoord);
        int tx = (int) Math.floor(end.xCoord), tz = (int) Math.floor(end.zCoord);
        return world.checkChunksExist(Math.min(sx, tx), 0, Math.min(sz, tz), Math.max(sx, tx), 255, Math.max(sz, tz))
            && world.rayTraceBlocks(eye, end) == null;
    }

    /** Geometry only. The player overload also checks live-world occlusion. */
    public int pick(Vec3 eye, Vec3 ray, int buttonCount) {
        if (!actions) return button(eye, ray, intersect(eye, ray), buttonCount, false);
        double horizontal = Math.hypot(ray.xCoord, ray.zCoord);
        double yaw = horizontal == 0 ? Math.atan2(nx, -nz) : Math.atan2(-ray.xCoord, ray.zCoord);
        return pick(eye, ray, buttonCount, false, yaw, Math.atan2(-ray.yCoord, horizontal), null);
    }

    /** Geometry only for in-game arcade controls. */
    public int pickKey(Vec3 eye, Vec3 ray, int count) {
        return arcade ? button(eye, ray, intersect(eye, ray), count, true) : -1;
    }

    /** Camera angles in radians. Only the geometry-only overload omits the live line of sight. */
    int pick(Vec3 eye, Vec3 ray, int count, boolean playing, double yaw, double pitch, BiPredicate<Vec3, Vec3> sight) {
        if (playing && !arcade) return -1;
        double t;
        int index;
        if (actions) {
            if (count != 2) return -1;
            double hit = actionHit(eye, ray, yaw, pitch);
            if (hit == 0) return -1;
            t = Math.abs(hit);
            index = hit < 0 ? 0 : 1;
        } else {
            t = intersect(eye, ray);
            index = button(eye, ray, t, count, playing);
        }
        if (index < 0 || sight == null) return index;
        Vec3 end = eye.addVector(ray.xCoord * t, ray.yCoord * t, ray.zCoord * t);
        return sight.test(eye, end) ? index : -1;
    }

    /** Signed ray parameter, negative on the left. Invert the same yaw, pitch and X flip as the billboard. */
    private double actionHit(Vec3 eye, Vec3 ray, double yaw, double pitch) {
        double sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
        double x0 = eye.xCoord - x, y0 = eye.yCoord - (y - ACTION_OFFSET), z0 = eye.zCoord - z;
        double depth = y0 * sp - (z0 * cy - x0 * sy) * cp;
        double approach = (ray.zCoord * cy - ray.xCoord * sy) * cp - ray.yCoord * sp;
        if (!(depth > .05 && approach > 0)) return 0;
        double t = depth / approach;
        double dx = ray.xCoord * t, dy = ray.yCoord * t, dz = ray.zCoord * t;
        if (!(dx * dx + dy * dy + dz * dz <= reach * reach)) return 0;
        double right = -(x0 + dx) * cy - (z0 + dz) * sy;
        double up = (y0 + dy) * cp + ((z0 + dz) * cy - (x0 + dx) * sy) * sp;
        if (Math.abs(right) < ACTION_GAP * ACTION_SCALE || Math.abs(right) > ACTION_EDGE * ACTION_SCALE
            || Math.abs(up) > ACTION_HALF_HEIGHT * ACTION_SCALE) return 0;
        return Math.copySign(t, right);
    }

    /** A cabinet may cover the hand only within reach, ahead of the current block/entity hit. */
    public boolean focusesArcade(World world, Vec3 eye, Vec3 ray, double hitDistanceSq) {
        return world != null && focusesArcade(eye, ray, hitDistanceSq, (a, b) -> clear(world, a, b));
    }

    boolean focusesArcade(Vec3 eye, Vec3 ray, double hitDistanceSq, BiPredicate<Vec3, Vec3> visible) {
        if (!arcade) return false;
        double t = intersect(eye, ray);
        if (t <= 0 || t * t * ray.dotProduct(ray) >= hitDistanceSq) return false;
        double u = (eye.xCoord - x + ray.xCoord * t) * nz - (eye.zCoord - z + ray.zCoord * t) * nx;
        double v = y - eye.yCoord - ray.yCoord * t;
        return Math.abs(u) <= ARCADE_FRAME_WIDTH * scale / 2 && Math.abs(v) <= ARCADE_FRAME_HEIGHT * scale / 2
            && visible.test(eye, eye.addVector(t * ray.xCoord, t * ray.yCoord, t * ray.zCoord));
    }

    private double intersect(Vec3 eye, Vec3 ray) {
        double depth = (eye.xCoord - x) * nx + (eye.zCoord - z) * nz;
        double approach = -(ray.xCoord * nx + ray.zCoord * nz);
        if (!(depth > 0 && approach > 0)) return -1;
        double t = depth / approach;
        double dx = ray.xCoord * t, dy = ray.yCoord * t, dz = ray.zCoord * t;
        return dx * dx + dy * dy + dz * dz <= reach * reach ? t : -1;
    }

    private int button(Vec3 eye, Vec3 ray, double t, int count, boolean playing) {
        if (t <= 0) return -1;
        double v = (y - eye.yCoord - ray.yCoord * t) / scale;
        double u = ((eye.xCoord - x + ray.xCoord * t) * nz - (eye.zCoord - z + ray.zCoord * t) * nx) / scale;
        if (arcade) {
            Key[] keys = keys(count, playing);
            if (keys == null) return -1;
            for (int i = 0; i < keys.length; i++) {
                if (keys[i].contains(u, v)) return i;
            }
            return -1;
        }
        if (count < 1 || count > MAX_BUTTONS || !(v >= BUTTON_TOP && v < BUTTON_TOP + BUTTON_HEIGHT)) return -1;
        for (int i = 0; i < count; i++) {
            double left = buttonLeft(i, count);
            if (u >= left && u < left + buttonWidth(count)) return i;
        }
        return -1;
    }
}
