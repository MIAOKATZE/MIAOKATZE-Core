// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import net.minecraft.block.Block;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.RayInterval;
import com.miaokatze.miaokatzecore.api.camera.SliceSurfaceRule;
import com.miaokatze.miaokatzecore.api.camera.VoxelRay;

/** Read-only engineering pointer. Vanilla interaction and server permissions remain unchanged. */
public final class CameraBlockPick {

    private static final double FACE_EPSILON = 1.0E-7;

    private CameraBlockPick() {}

    public interface NativeFaces {

        MovingObjectPosition trace(double from, double to);
    }

    /** Trace loaded voxels in order, preserving uncut walls between disjoint foreground windows. */
    public static VoxelRay.Result<MovingObjectPosition> trace(World world, RayInterval interval, HeightSlice slice,
        int pixelX, int pixelY) {
        RayInterval visible = interval.clip(HeightSlice.between(0, world.getHeight(), 0));
        if (visible != null) visible = visible.clip(slice);
        if (visible == null) return null;
        CameraRay ray = interval.ray();
        return VoxelRay
            .trace(ray, visible.minDistance(), visible.maxDistance(), world::blockExists, (x, y, z, from, to) -> {
                if (!slice.containsBlock(x, y, z)) return null;
                Block block = world.getBlock(x, y, z);
                if (!block.canCollideCheck(world.getBlockMetadata(x, y, z), false)) return null;
                return firstVisibleNativeSurface(
                    ray,
                    from,
                    to,
                    slice,
                    pixelX,
                    pixelY,
                    (a, b) -> block.collisionRayTrace(world, x, y, z, along(ray, a), along(ray, b)));
            });
    }

    private static Vec3 along(CameraRay ray, double t) {
        return Vec3.createVectorHelper(
            ray.originX() + t * ray.directionX(),
            ray.originY() + t * ray.directionY(),
            ray.originZ() + t * ray.directionZ());
    }

    /** Filters an actual native collision face; never synthesizes a surface at the slice plane. */
    public static boolean visibleSurface(HeightSlice slice, MovingObjectPosition hit, int pixelX, int pixelY) {
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || hit.hitVec == null
            || !slice.containsBlock(hit.blockX, hit.blockY, hit.blockZ)) return false;
        ForgeDirection face = ForgeDirection.getOrientation(hit.sideHit);
        return face != ForgeDirection.UNKNOWN
            && SliceSurfaceRule.keeps(slice, hit.hitVec.yCoord, face.offsetY, pixelX, pixelY);
    }

    /** A feather-discarded entrance can reveal a real exit face of the same native collision shape. */
    public static MovingObjectPosition firstVisibleNativeSurface(CameraRay ray, double start, double end,
        HeightSlice slice, int pixelX, int pixelY, NativeFaces faces) {
        double from = start;
        for (int attempt = 0; attempt < 16 && from <= end; attempt++) {
            // Reconstructing a DDA boundary can round both endpoints into the block. Pad the native
            // intersection query only, keeping the original interval for validation and traversal.
            MovingObjectPosition candidate = faces.trace(from - FACE_EPSILON, end + FACE_EPSILON);
            if (candidate == null || candidate.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || candidate.hitVec == null) return null;
            double distance = (candidate.hitVec.xCoord - ray.originX()) * ray.directionX()
                + (candidate.hitVec.yCoord - ray.originY()) * ray.directionY()
                + (candidate.hitVec.zCoord - ray.originZ()) * ray.directionZ();
            if (!Double.isFinite(distance) || distance < from - FACE_EPSILON || distance > end + FACE_EPSILON)
                return null;
            if (visibleSurface(slice, candidate, pixelX, pixelY)) return candidate;
            from = Math.max(from + 1.0E-6, distance + 1.0E-6);
        }
        return null;
    }
}
