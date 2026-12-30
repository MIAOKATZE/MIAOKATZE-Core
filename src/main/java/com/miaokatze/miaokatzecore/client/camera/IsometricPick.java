// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.util.List;
import java.util.function.BiFunction;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.util.Vec3;

import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.RayInterval;
import com.miaokatze.miaokatzecore.api.camera.VoxelRay;

/** The cursor nominates a target. Only an uncut vanilla ray from the player's eyes can confirm it. */
final class IsometricPick {

    private IsometricPick() {}

    static MovingObjectPosition pick(Minecraft mc, CameraFrame frame, int pixelX, int pixelY) {
        if (frame == null || mc.thePlayer == null
            || mc.theWorld == null
            || mc.playerController == null
            || mc.renderViewEntity != mc.thePlayer
            || pixelX < 0
            || pixelY < 0
            || pixelX >= frame.displayWidth()
            || pixelY >= frame.displayHeight()
            || WorldCameraHooks.frame(frame.ownerId(), mc.theWorld) != frame) return miss();
        RayInterval interval = WorldCameraHooks.pixelRayInterval(frame.ownerId(), mc.theWorld, pixelX, pixelY);
        if (interval == null) return miss();

        Vec3 eye = mc.thePlayer.getPosition(1F);
        double blocks = mc.playerController.getBlockReachDistance();
        double entities = mc.playerController.extendedReach() ? 6 : Math.min(3, blocks);
        if (!(blocks > 0) || !Double.isFinite(blocks)) return miss();
        interval = nearby(interval, eye, Math.max(blocks, entities));
        if (interval == null) return miss();
        VoxelRay.Result<MovingObjectPosition> trace = CameraBlockPick
            .trace(mc.theWorld, interval, frame.displayedSlice(), pixelX, pixelY);
        if (trace == null || !trace.available) return miss();

        double range = entities + 1;
        List<Entity> local = mc.theWorld
            .getEntitiesWithinAABBExcludingEntity(mc.thePlayer, mc.thePlayer.boundingBox.expand(range, range, range));
        Entity mount = mc.thePlayer.ridingEntity;
        MovingObjectPosition candidate = firstHit(
            along(interval.ray(), interval.minDistance()),
            along(interval.ray(), interval.maxDistance()),
            local,
            mount,
            trace.hit);
        if (candidate == null) return miss();
        return confirm(candidate, eye, blocks, entities, local, mount, mc.theWorld::rayTraceBlocks);
    }

    // Reject distant pixels before touching chunks. Keep the foreground so zooming/panning cannot skip a wall.
    // The margin admits the far face of a block whose near face the player can still reach.
    static RayInterval nearby(RayInterval interval, Vec3 eye, double reach) {
        CameraRay ray = interval.ray();
        double depth = (eye.xCoord - ray.originX()) * ray.directionX() + (eye.yCoord - ray.originY()) * ray.directionY()
            + (eye.zCoord - ray.originZ()) * ray.directionZ();
        double closest = Math.max(interval.minDistance(), Math.min(depth, interval.maxDistance()));
        double radius = reach + 2;
        if (along(ray, closest).squareDistanceTo(eye) > radius * radius) return null;
        double end = Math.min(interval.maxDistance(), depth + radius);
        return end <= interval.minDistance() ? null : new RayInterval(ray, interval.minDistance(), end);
    }

    static MovingObjectPosition confirm(MovingObjectPosition candidate, Vec3 eye, double blockReach, double entityReach,
        List<Entity> local, Entity mount, BiFunction<Vec3, Vec3, MovingObjectPosition> trace) {
        Vec3 delta = eye.subtract(candidate.hitVec);
        double length = Math.sqrt(delta.dotProduct(delta));
        if (!(length > 0) || !Double.isFinite(length)) return miss();
        // Vanilla advances the start to the next voxel before testing its shape. A ray ending exactly on that
        // face would have zero length there. Cross it and enforce the actual hit distance below.
        double reach = candidate.typeOfHit == MovingObjectType.ENTITY ? entityReach : blockReach;
        double scale = (reach + .001) / length;
        Vec3 end = eye.addVector(delta.xCoord * scale, delta.yCoord * scale, delta.zCoord * scale);
        // World.rayTraceBlocks advances its first argument in place.
        MovingObjectPosition block = trace.apply(eye.addVector(0, 0, 0), end);
        if (!local.isEmpty() && reach > entityReach) {
            scale = entityReach / length;
            end = eye.addVector(delta.xCoord * scale, delta.yCoord * scale, delta.zCoord * scale);
        }
        MovingObjectPosition hit = firstHit(eye, end, local, mount, block);
        if (hit == null || hit.typeOfHit != candidate.typeOfHit || !(hit.hitVec.squareDistanceTo(eye) <= reach * reach))
            return miss();
        if (hit.typeOfHit == MovingObjectType.ENTITY) return hit.entityHit == candidate.entityHit ? hit : miss();
        // Keep the eye-visible face, Forge subHit and hitInfo, including when the cursor saw the back of the block.
        return hit.blockX == candidate.blockX && hit.blockY == candidate.blockY && hit.blockZ == candidate.blockZ ? hit
            : miss();
    }

    private static MovingObjectPosition firstHit(Vec3 start, Vec3 end, List<Entity> local, Entity mount,
        MovingObjectPosition block) {
        MovingObjectPosition first = block;
        double nearest = block == null ? Double.POSITIVE_INFINITY : start.squareDistanceTo(block.hitVec);
        for (Entity entity : local) {
            if (!entity.canBeCollidedWith() || entity == mount && !entity.canRiderInteract()) continue;
            double border = entity.getCollisionBorderSize();
            AxisAlignedBB box = entity.boundingBox.expand(border, border, border);
            MovingObjectPosition intercept = box.calculateIntercept(start, end);
            if (intercept == null) continue;
            double distance = start.squareDistanceTo(intercept.hitVec);
            if (distance < nearest) {
                nearest = distance;
                first = new MovingObjectPosition(entity, intercept.hitVec);
            }
        }
        return first;
    }

    private static Vec3 along(CameraRay ray, double t) {
        return Vec3.createVectorHelper(
            ray.originX() + t * ray.directionX(),
            ray.originY() + t * ray.directionY(),
            ray.originZ() + t * ray.directionZ());
    }

    private static MovingObjectPosition miss() {
        return new MovingObjectPosition(0, 0, 0, -1, Vec3.createVectorHelper(0, 0, 0), false);
    }
}
