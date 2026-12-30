// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.util.Vec3;

import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.RayInterval;

class InsetPointerMathTest {

    @Test
    void picksAndPanRoundTripThroughTheRenderMatrix() {
        double cx = 27123.25, cy = 62.125, cz = -78901.75;
        for (int width : new int[] { 1, 37, 320 }) for (int height : new int[] { 1, 57, 200 })
            for (double yaw : new double[] { 0, .31, 2.09, -2.52, -.81, Math.PI / 2 })
                for (double pitch : new double[] { -Math.PI / 2, -.87, 0, .64, Math.PI / 2 }) {
                    // Deliberate non-square pixels: the presentation can stretch the framebuffer.
                    double hx = width * .43, hy = height * .26, depth = Math.max(256, hx * 4);
                    InsetFrustum view = new InsetFrustum(cx, cy, cz, hx, hy, yaw, pitch, Double.POSITIVE_INFINITY);
                    Matrix4d render = new Matrix4d().ortho(-hx, hx, -hy, hy, -depth, depth)
                        .rotateX(pitch)
                        .rotateY(-yaw);
                    for (double x : new double[] { 0, .5, width * .5, width - .25 })
                        for (double y : new double[] { 0, .5, height * .5, height - .25 }) {
                            RayInterval span = view.textureRay(x, y, width, height);
                            assertNotNull(span);
                            assertEquals(0, span.minDistance());
                            assertEquals(2 * depth, span.maxDistance());
                            CameraRay ray = span.ray();
                            for (double t : new double[] { 0, depth * .71, span.maxDistance() }) {
                                Vector3d point = new Vector3d(
                                    ray.originX() - cx + t * ray.directionX(),
                                    ray.originY() - cy + t * ray.directionY(),
                                    ray.originZ() - cz + t * ray.directionZ());
                                render.transformPosition(point);
                                assertEquals(x, (point.x + 1) * width * .5, 2e-9);
                                assertEquals(y, (1 - point.y) * height * .5, 2e-9);
                                assertEquals(t / depth - 1, point.z, 1e-10);
                            }
                        }
                    Vec3 delta = view.pixelDelta(-4.75, 7.25, width, height);
                    Vector3d displacement = render
                        .transformDirection(new Vector3d(delta.xCoord, delta.yCoord, delta.zCoord));
                    assertEquals(-4.75, displacement.x * width * .5, 1e-10);
                    assertEquals(7.25, -displacement.y * height * .5, 1e-10);
                    assertEquals(0, displacement.z, 1e-10);
                }
    }

    @Test
    void xrayClipsTheIntervalNotItsOriginOrAHiddenBlock() {
        for (double pitch : new double[] { -1, -.3, .4, 1, Math.PI / 2 }) {
            RayInterval full = cut(pitch, Double.POSITIVE_INFINITY);
            CameraRay ray = full.ray();
            double endY = ray.originY() + full.maxDistance() * ray.directionY();
            double minY = Math.min(ray.originY(), endY), maxY = Math.max(ray.originY(), endY);
            assertNull(cut(pitch, minY - 1));
            double ceiling = 61.375;
            RayInterval visible = cut(pitch, ceiling);
            assertNotNull(visible);
            assertEquals(
                ray.originY(),
                visible.ray()
                    .originY());
            double crossing = ray.directionY() > 0 ? visible.maxDistance() : visible.minDistance();
            assertEquals(ceiling, ray.originY() + crossing * ray.directionY(), 1e-10);
            assertEquals(
                ray.directionY() > 0 ? 0 : full.maxDistance(),
                ray.directionY() > 0 ? visible.minDistance() : visible.maxDistance());
            assertEquals(0, cut(pitch, maxY + 1).minDistance());
            assertEquals(full.maxDistance(), cut(pitch, maxY + 1).maxDistance());
        }
        // At a horizontal integer cut there is no ray into the kept layer. One ULP below still works.
        assertNull(cut(0, 64));
        assertNull(cut(0, Math.nextDown(64.0)));
        assertNotNull(cut(0, Math.nextUp(64.0)));
        assertNull(new InsetFrustum(0, 0, 0, 5, 3, 0, 1, 64).textureRay(10, 1, 10, 6));
        assertNull(new InsetFrustum(0, 0, 0, 5, 3, 0, 1, 64).textureRay(1, -.5, 10, 6));
    }

    @Test
    void aCeilingExactlyAtEitherDepthEndpointStillHitsTheCap() {
        for (int i = 0; i < 512; i++) {
            double half = (256 + i % 89 * 3.234) / 4, pitch = (.01 + i % 100 * .015) * (i % 2 == 0 ? 1 : -1);
            double y = 64.25 * (i % 13);
            RayInterval full = new InsetFrustum(5, y, 7, half, 10, .73, pitch, Double.POSITIVE_INFINITY)
                .textureRay(1, 1, 2, 2);
            CameraRay ray = full.ray();
            double end = ray.originY() + full.maxDistance() * ray.directionY();
            double cap = Math.min(ray.originY(), end);
            InsetFrustum at = new InsetFrustum(5, y, 7, half, 10, .73, pitch, cap);
            RayInterval hit = at.textureRay(1, 1, 2, 2);
            assertNotNull(hit, "depth endpoint " + i);
            assertEquals(hit.minDistance(), hit.maxDistance(), 2e-10);
            assertNull(new InsetFrustum(5, y, 7, half, 10, .73, pitch, Math.nextDown(cap)).textureRay(1, 1, 2, 2));
        }
    }

    private static RayInterval cut(double pitch, double ceiling) {
        return new InsetFrustum(10, 64, -9, 5, 3, .8, pitch, ceiling).textureRay(5, 3, 10, 6);
    }
}
