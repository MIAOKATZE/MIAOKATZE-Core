// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.holo;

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
    public static final int BUTTON_TOP = 54, BUTTON_HEIGHT = 31, MAX_BUTTONS = 5;
    public static final double SCALE = .01;
    public static final double GAME_SCALE = 1.0 / 60;
    private static final int GAP = 6;

    public final double x, y, z;
    public final int face;
    public final int pixelWidth, pixelHeight;
    /** Blocks per layout unit, front visibility radius and maximum distance to the actual hit. */
    public final double scale, range, reach;
    private final int nx, nz;

    /** Center in world coordinates. Use vanilla faces 2 north, 3 south, 4 west, 5 east. */
    public HoloPanel(double x, double y, double z, int face) {
        this(x, y, z, face, false);
    }

    /** A 4.5 by 3.067 block game panel centered at the given position, with a 256 by 96 pixel field. */
    public static HoloPanel game(double x, double y, double z, int face) {
        return new HoloPanel(x, y, z, face, true);
    }

    private HoloPanel(double x, double y, double z, int face, boolean game) {
        if (!(Math.abs(x) < 30000000 && Math.abs(z) < 30000000 && y >= 0 && y <= 256 && face >= 2 && face <= 5))
            throw new IllegalArgumentException("Invalid panel position or face");
        this.x = x;
        this.y = y;
        this.z = z;
        this.face = face;
        pixelWidth = game ? GAME_WIDTH : WIDTH;
        pixelHeight = game ? GAME_HEIGHT : HEIGHT;
        scale = game ? GAME_SCALE : SCALE;
        range = game ? 12 : 8;
        reach = game ? 5.5 : 4.5;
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

    /** World-space center of a rendered button, ordered left to right as seen from the front. */
    public Vec3 buttonCenter(int index, int count) {
        if (index < 0 || index >= count) throw new IllegalArgumentException("Invalid panel button index");
        double u = (buttonLeft(index, count) + buttonWidth(count) / 2) * scale;
        return Vec3.createVectorHelper(x + u * nz, y - (BUTTON_TOP + BUTTON_HEIGHT / 2.0) * scale, z - u * nx);
    }

    public boolean visibleFrom(double ex, double ey, double ez) {
        double dx = ex - x, dy = ey - y, dz = ez - z;
        return dx * nx + dz * nz > 0 && dx * dx + dy * dy + dz * dz <= range * range;
    }

    /** Recompute on the server using the live player and the current server-owned button count. */
    public int pick(EntityPlayer player, int buttonCount) {
        if (player == null || player instanceof FakePlayer || !player.isEntityAlive() || player.isPlayerSleeping())
            return -1;
        World world = player.worldObj;
        if (world == null) return -1;
        // Match Forge EntityPlayer.getPosition(1) on the client. On the server posY is at the feet.
        double ey = player.posY + (player.getEyeHeight() - (world.isRemote ? player.getDefaultEyeHeight() : 0));
        Vec3 eye = Vec3.createVectorHelper(player.posX, ey, player.posZ);
        Vec3 ray = player.getLook(1);
        double t = intersect(eye, ray);
        int index = button(eye, ray, t, buttonCount);
        if (index < 0) return -1;
        Vec3 end = eye.addVector(ray.xCoord * t, ray.yCoord * t, ray.zCoord * t);
        int sx = (int) Math.floor(eye.xCoord), sz = (int) Math.floor(eye.zCoord);
        int tx = (int) Math.floor(end.xCoord), tz = (int) Math.floor(end.zCoord);
        if (!world.checkChunksExist(Math.min(sx, tx), 0, Math.min(sz, tz), Math.max(sx, tx), 255, Math.max(sz, tz)))
            return -1;
        return world.rayTraceBlocks(eye, end) == null ? index : -1;
    }

    /** Geometry only. The player overload also checks live-world occlusion. */
    public int pick(Vec3 eye, Vec3 ray, int buttonCount) {
        return button(eye, ray, intersect(eye, ray), buttonCount);
    }

    private double intersect(Vec3 eye, Vec3 ray) {
        double depth = (eye.xCoord - x) * nx + (eye.zCoord - z) * nz;
        double approach = -(ray.xCoord * nx + ray.zCoord * nz);
        if (!(depth > 0 && approach > 0)) return -1;
        double t = depth / approach;
        double dx = ray.xCoord * t, dy = ray.yCoord * t, dz = ray.zCoord * t;
        return dx * dx + dy * dy + dz * dz <= reach * reach ? t : -1;
    }

    private int button(Vec3 eye, Vec3 ray, double t, int count) {
        if (t <= 0 || count < 1 || count > MAX_BUTTONS) return -1;
        double v = (y - eye.yCoord - ray.yCoord * t) / scale;
        if (!(v >= BUTTON_TOP && v < BUTTON_TOP + BUTTON_HEIGHT)) return -1;
        double u = ((eye.xCoord - x + ray.xCoord * t) * nz - (eye.zCoord - z + ray.zCoord * t) * nx) / scale;
        for (int i = 0; i < count; i++) {
            double left = buttonLeft(i, count);
            if (u >= left && u < left + buttonWidth(count)) return i;
        }
        return -1;
    }
}
