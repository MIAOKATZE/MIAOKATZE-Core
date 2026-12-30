// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.bootstrap.CoreLoadingPlugin;

class SliceTileEntityGlowReplayTest {

    @AfterEach
    void resetSliceState() throws Exception {
        SliceShaders.endFrame();
        setStaticField("frame", null);
        setStaticField("currentDomain", null);
        setStaticField("enabledPrograms", 0);
    }

    @Test
    void glowReplayEntersAndExitsTileEntityDomainWithoutLeaking() throws Exception {
        activateSyntheticSliceFrame();
        assertNull(currentDomain());
        assertFalse(wantsEnabled());

        // Simulates renderBlockEntities(F)I wrapped by MixinSliceTileEntityDomain.
        try (SliceShaders.Scope ignored = SliceShaders.domain(SliceShaders.Domain.TILE_ENTITIES)) {
            assertEquals(SliceShaders.Domain.TILE_ENTITIES, currentDomain());
            assertTrue(wantsEnabled());
        }
        // Between renderBlockEntities and replayGlowDepth, domain is closed.
        assertNull(currentDomain());
        assertFalse(wantsEnabled());

        // Simulates replayGlowDepth(F)V wrapped by MixinSliceTileEntityGlowReplay.
        try (SliceShaders.Scope ignored = SliceShaders.domain(SliceShaders.Domain.TILE_ENTITIES)) {
            assertEquals(SliceShaders.Domain.TILE_ENTITIES, currentDomain());
            assertTrue(wantsEnabled());
        }
        assertNull(currentDomain());
        assertFalse(wantsEnabled());
    }

    @Test
    void exceptionDuringGlowReplayClosesScopeAndDoesNotPolluteNextFrame() throws Exception {
        activateSyntheticSliceFrame();
        assertThrows(IllegalStateException.class, () -> {
            try (SliceShaders.Scope ignored = SliceShaders.domain(SliceShaders.Domain.TILE_ENTITIES)) {
                assertEquals(SliceShaders.Domain.TILE_ENTITIES, currentDomain());
                throw new IllegalStateException("simulated replayTE failure");
            }
        });
        assertNull(currentDomain());
        assertFalse(wantsEnabled());

        // Next frame without slice active must remain disabled.
        SliceShaders.endFrame();
        try (SliceShaders.Scope ignored = SliceShaders.domain(SliceShaders.Domain.TILE_ENTITIES)) {
            assertNull(currentDomain());
            assertFalse(wantsEnabled());
        }
        assertNull(currentDomain());
    }

    @Test
    void bootstrapMethodProbeDetectsAngelica2253GlowReplay() {
        ClassLoader loader = getClass().getClassLoader();
        assertTrue(
            CoreLoadingPlugin.hasMethod(
                loader,
                "com/gtnewhorizons/angelica/rendering/celeritas/CeleritasWorldRenderer.class",
                "replayGlowDepth",
                "(F)V"));
        String renderer = "com/gtnewhorizons/angelica/rendering/celeritas/CeleritasWorldRenderer.class";
        for (String mismatch : new String[] { "()V", "(D)V", "(F)Z", "(FF)V" }) {
            assertFalse(CoreLoadingPlugin.hasMethod(loader, renderer, "replayGlowDepth", mismatch));
        }
        assertFalse(
            CoreLoadingPlugin.hasMethod(
                loader,
                "com/gtnewhorizons/angelica/rendering/celeritas/CeleritasWorldRenderer.class",
                "replayGlowDepthNonExistent",
                "(F)V"));
        assertFalse(
            CoreLoadingPlugin.hasMethod(
                loader,
                "com/gtnewhorizons/angelica/rendering/celeritas/NonExistentRenderer.class",
                "replayGlowDepth",
                "(F)V"));
    }

    @Test
    void renderSectionSubmissionTokenResolvesOnAngelica2253() {
        org.embeddedt.embeddium.impl.render.chunk.RenderSection section = new org.embeddedt.embeddium.impl.render.chunk.RenderSection(
            null,
            0,
            0,
            0);
        section.setLastSubmittedId(42);
        assertEquals(42, SliceMeshes.lastSubmittedToken(section));
    }

    private static void activateSyntheticSliceFrame() throws Exception {
        CameraPose pose = new CameraPose(0.0, 64.0, 0.0, 45.0, 35.0);
        OrthographicProjection projection = new OrthographicProjection(20.0, 15.0, 256.0, 0.05, 1024.0);
        SliceShaders.FrameData data = new SliceShaders.FrameData(
            true,
            60.0,
            72.0,
            1.0,
            pose,
            projection,
            0,
            0,
            1280,
            720);
        setStaticField("frame", data);
        setStaticField("currentDomain", null);
        setStaticField("enabledPrograms", 0);
    }

    private static void setStaticField(String name, Object value) throws Exception {
        Field field = SliceShaders.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static SliceShaders.Domain currentDomain() throws Exception {
        Field field = SliceShaders.class.getDeclaredField("currentDomain");
        field.setAccessible(true);
        return (SliceShaders.Domain) field.get(null);
    }

    private static boolean wantsEnabled() throws Exception {
        Method method = SliceShaders.class.getDeclaredMethod("wantsEnabled");
        method.setAccessible(true);
        return (Boolean) method.invoke(null);
    }
}
