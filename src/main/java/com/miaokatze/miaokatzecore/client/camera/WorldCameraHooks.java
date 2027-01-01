// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera;

import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovementInput;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.api.camera.ProjectedPoint;
import com.miaokatze.miaokatzecore.api.camera.RayInterval;
import com.miaokatze.miaokatzecore.client.camera.slice.SliceBackend;

/** Client facade; ownership, frame values, reversible rendering and pointer capture have separate lifetimes. */
public final class WorldCameraHooks {

    private static final CameraSession SESSION = new CameraSession();
    private static final CameraFrameStore FRAMES = new CameraFrameStore();
    private static final CameraInputState INPUT = new CameraInputState();
    private static final CameraPauseLifecycle PAUSE = new CameraPauseLifecycle();
    private static CameraRenderScope renderScope;

    private static CameraTransition flight;
    private static int keyEvent;
    private static WorldCameras.Lease explicitExit;

    static {
        WorldCameras.onChange(WorldCameraHooks::activated, WorldCameraHooks::invalidate);
    }

    private WorldCameraHooks() {}

    /** Scoped to one iteration of the native keyboard queue, including raw handlers. */
    public static void beginKeyEvent(int code, boolean pressed, boolean repeat) {
        keyEvent = pressed && !repeat && code > 0 ? code : 0;
    }

    public static void endKeyEvent() {
        keyEvent = 0;
    }

    public static void worldChanging() {
        IsometricCamera.leaveWorld();
        endKeyEvent();
        flight = null;
    }

    private static void activated(WorldCameras.Entry entry) {
        Minecraft mc = Minecraft.getMinecraft();
        flight = CameraTransition.matchesBinding(mc, entry, keyEvent, false) ? CameraTransition.enter(mc, entry) : null;
    }

    /** For polling clients only, immediately after a successful player toggle. Never use for recovery. */
    public static void enterFromKey(WorldCameras.Lease lease) {
        if (lease != null && lease == WorldCameras.entry()) {
            flight = CameraTransition.enter(Minecraft.getMinecraft(), WorldCameras.entry());
        }
    }

    /** Release immediately. Only the displayed pose survives for the return to first person. */
    public static void exitFromKey(WorldCameras.Lease lease) {
        if (lease == null || lease != WorldCameras.entry()) return;
        explicitExit = lease;
        try {
            lease.close();
        } finally {
            explicitExit = null;
        }
    }

    public static boolean transitioning(String ownerId) {
        return flight != null && flight.owner.equals(ownerId);
    }

    static boolean transitioning() {
        return flight != null;
    }

    /** Tick policy boundary, before vanilla/Forge receives any mouse event. */
    public static void lifecycle(Minecraft mc) {
        endKeyEvent();
        CameraClientEvents.install();
        IsometricCamera.tick(mc);
        PAUSE.observe(mc.currentScreen, mc.theWorld);
        SliceBackend.tick(mc);
        SESSION.sample(mc);
        validate(mc);
        INPUT.maintain(mc, SESSION, displayed(mc));
    }

    public static void endTick() {
        endKeyEvent();
        INPUT.endTick();
    }

    /** Called only around vanilla's automatic lost-focus pause, with the native focus value unchanged. */
    public static void pauseOnLostFocus(Minecraft mc, Runnable openMenu) {
        PAUSE.pause(mc.theWorld, openMenu, () -> mc.currentScreen instanceof GuiIngameMenu ? mc.currentScreen : null);
    }

    /** During GuiOpenEvent, distinguishes the automatic pause menu from a user's explicit exit. */
    public static boolean isAutomaticPause() {
        return PAUSE.automatic();
    }

    /** True only for the actual automatic pause-menu instance in the world that opened it. */
    public static boolean isAutomaticPauseScreen() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.currentScreen instanceof GuiIngameMenu && PAUSE.screen(mc.currentScreen, mc.theWorld);
    }

    public static void guiOpened() {
        Minecraft mc = Minecraft.getMinecraft();
        SESSION.sample(mc);
        // KEEP preserves the picture. A real GUI always revokes world-pointer ownership.
        INPUT.cancel();
        validate(mc);
    }

    private static void validate(Minecraft mc) {
        if (flight != null && !flight.valid(mc)) flight = null;
        CameraFrame old = FRAMES.displayed();
        if (!SESSION.visible(mc) || old != null && !SESSION.matches(old, mc)) {
            FRAMES.clear();
            INPUT.cancel();
            SliceBackend.release();
        }
    }

    public static void beginWorldRender(Minecraft mc, float partialTicks) {
        endWorldRender(mc);
        SESSION.sample(mc);
        validate(mc);
        if (flight != null && flight.returning != null) {
            WorldCameras.View returning = flight.sample(System.nanoTime(), null);
            if (returning == null) flight = null;
            else beginFrame(mc, partialTicks, flight.returning, returning, flight.settings);
            return;
        }
        if (!SESSION.visible(mc) || mc.renderViewEntity == null) return;
        WorldCameras.Entry owner = SESSION.owner();
        ScaledResolution scaled = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        WorldCameras.View view = owner.source.sample(partialTicks, scaled.getScaledWidth(), scaled.getScaledHeight());
        if (view == null || !owner.active() || !SESSION.visible(mc) || SESSION.owner() != owner) {
            flight = null;
            FRAMES.clear();
            INPUT.cancel();
            SliceBackend.release();
            return;
        }
        if (flight != null) {
            WorldCameras.View mixed = flight.sample(System.nanoTime(), view);
            if (mixed == null) flight = null;
            else view = mixed;
        }
        CameraSettings settings = SESSION.settings();
        long revision = FRAMES.transformRevision(
            view,
            mc.displayWidth,
            mc.displayHeight,
            scaled.getScaledWidth(),
            scaled.getScaledHeight());
        CameraBasis basis = FRAMES.basis(view, revision);
        boolean automatic = settings.automatic() != CameraSettings.Automatic.OFF && !settings.slice()
            .enabled();
        SliceBackend.Snapshot slice = SliceBackend.freeze(
            mc,
            owner.epoch,
            settings.slice(),
            settings.automatic(),
            basis,
            view.projection,
            revision,
            automatic ? owner.source.cutawayFocus() : null,
            automatic && (flight != null || INPUT.captured() || owner.source.holdCutaway()),
            settings.automaticLighting());
        CameraFrame snapshot = new CameraFrame(
            owner.owner,
            owner.epoch,
            view.pose,
            view.projection,
            basis,
            mc.displayWidth,
            mc.displayHeight,
            scaled.getScaledWidth(),
            scaled.getScaledHeight(),
            revision,
            slice.geometryRevision,
            slice.requestedRevision,
            slice.displayedRevision,
            slice.committedRevision,
            slice.requested,
            slice.displayed,
            slice.committed,
            slice.state,
            flight == null && slice.pickReady,
            slice.supported,
            slice.unavailableReason);
        // Source callbacks have completed; only now may this invocation mutate the real view entity.
        if (!owner.active() || !SESSION.visible(mc) || SESSION.owner() != owner) return;
        beginFrame(mc, partialTicks, snapshot, view, settings);
        SliceBackend.beginWorldFrame(snapshot);
    }

    private static void beginFrame(Minecraft mc, float partialTicks, CameraFrame snapshot, WorldCameras.View view,
        CameraSettings settings) {
        Entity entity = mc.renderViewEntity;
        double realX = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks;
        double realY = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks;
        double realZ = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks;
        double originX = view.anchorDriven ? view.pose.anchorX() : realX;
        double originY = view.anchorDriven ? view.pose.anchorY() : realY;
        double originZ = view.anchorDriven ? view.pose.anchorZ() : realZ;
        FRAMES.begin(snapshot, view, settings, originX, originY, originZ, realX, realY, realZ);
        renderScope = new CameraRenderScope(
            settings.render()
                .disableCull(),
            settings.render()
                .disableFog());
        if (view.anchorDriven) renderScope.anchor(entity, originX, originY, originZ);
    }

    public static void applyProjection(Minecraft mc) {
        CameraFrameStore.Candidate f = candidate(mc);
        if (f == null) return;
        OrthographicProjection p = f.view.projection;
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glLoadIdentity();
        if (flight != null) flight.lens.apply();
        else GL11.glOrtho(-p.halfWidth(), p.halfWidth(), -p.halfHeight(), p.halfHeight(), p.near(), p.far());
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glLoadIdentity();
        GL11.glTranslated(0, 0, -p.depthOffset());
        GL11.glRotated(f.view.pose.pitchDegrees(), 1, 0, 0);
        GL11.glRotated(f.view.pose.yawDegrees(), 0, 1, 0);
        GL11.glTranslated(
            f.originX - f.view.pose.anchorX(),
            f.originY - f.view.pose.anchorY(),
            f.originZ - f.view.pose.anchorZ());
        if (f.settings.render()
            .disableCull()) GL11.glDisable(GL11.GL_CULL_FACE);
        f.applied = true;
    }

    public static void beforeWorldLast(Minecraft mc) {
        beforeWorldLast(mc, 0);
    }

    public static void beforeWorldLast(Minecraft mc, float partialTicks) {
        CameraFrameStore.Candidate f = candidate(mc);
        boolean original = renderScope != null && renderScope.restoreEntity(mc.renderViewEntity);
        if (f == null || !f.applied || f.worldLast) return;
        if (f.view.anchorDriven) {
            if (!original) return;
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glTranslated(f.realX - f.originX, f.realY - f.originY, f.realZ - f.originZ);
            renderScope.worldLastOrigin(f.realX, f.realY, f.realZ);
        }
        f.worldLast = true;
        // Draw the reference behind the player silhouette. Solid walls still own their original depth.
        SliceBackend.renderRoof(mc, partialTicks, f.realX, f.realY, f.realZ);
        if ((flight == null || flight.lens.clearOfPlayer()) && f.settings.render()
            .renderPlayerBody()) {
            HeightSlice slice = f.frame.displayedSlice();
            CameraPlayerBody.render(mc, partialTicks, slice.automatic() && slice.hasUpper());
        }
    }

    /** Avoid an earlier third-person copy at a temporarily anchored view-entity position. */
    public static boolean deferPlayerBody(Entity entity) {
        Minecraft mc = Minecraft.getMinecraft();
        CameraFrameStore.Candidate f = candidate(mc);
        return entity == mc.thePlayer && f != null
            && f.applied
            && !f.worldLast
            && f.settings.render()
                .renderPlayerBody();
    }

    /** Promote only after original rendering and all restoration have succeeded. */
    public static void completeWorldRender(Minecraft mc) {
        if (candidate(mc) == null || flight != null && flight.returning != null) FRAMES.abort();
        else FRAMES.complete();
    }

    public static void abortWorldRender() {
        FRAMES.abort();
    }

    public static void endWorldRender(Minecraft mc) {
        try {
            SliceBackend.endWorldFrame();
        } finally {
            CameraRenderScope old = renderScope;
            renderScope = null;
            if (old != null) old.close();
        }
    }

    private static void invalidate(WorldCameras.Entry closing) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean requested = closing != null
            && (closing == explicitExit || CameraTransition.matchesBinding(mc, closing, keyEvent, true));
        flight = requested ? CameraTransition.exit(mc, closing, FRAMES, flight) : null;
        FRAMES.clear();
        SESSION.clear();
        INPUT.cancel();
        try {
            endWorldRender(null);
        } finally {
            try {
                SliceBackend.release();
            } finally {
                INPUT.restoreCursor(Minecraft.getMinecraft());
            }
        }
    }

    private static CameraFrameStore.Candidate candidate(Minecraft mc) {
        CameraFrameStore.Candidate f = FRAMES.candidate;
        if (f != null && flight != null && flight.returning == f.frame && flight.valid(mc)) return f;
        return f != null && SESSION.matches(f.frame, mc) ? f : null;
    }

    private static CameraFrame displayed(Minecraft mc) {
        CameraFrame f = FRAMES.displayed();
        return f != null && SESSION.matches(f, mc) ? f : null;
    }

    /** Last successfully displayed values; retaining the value grants no input authority. */
    public static CameraFrame frame() {
        return displayed(Minecraft.getMinecraft());
    }

    public static CameraFrame frame(String ownerId, Object worldToken) {
        Minecraft mc = Minecraft.getMinecraft();
        return SESSION.matches(ownerId, worldToken, mc) ? displayed(mc) : null;
    }

    public static CameraSettings settings() {
        return displayed(Minecraft.getMinecraft()) != null ? FRAMES.displayedSettings() : null;
    }

    public static CameraControls controls() {
        return SESSION.valid(Minecraft.getMinecraft()) ? SESSION.controls() : CameraControls.NONE;
    }

    public static boolean pointerCaptured() {
        return INPUT.captured();
    }

    /** Called before ForgeHooksClient.postMouseEvent, independent of event-subscriber order. */
    public static boolean rawMouseEvent(Minecraft mc) {
        return INPUT.event(mc, SESSION, displayed(mc), FRAMES.displayedSettings());
    }

    public static boolean orthographicActive() {
        return candidate(Minecraft.getMinecraft()) != null;
    }

    public static boolean skipCullFaceEnable() {
        CameraFrameStore.Candidate f = candidate(Minecraft.getMinecraft());
        return f != null && f.settings.render()
            .disableCull();
    }

    public static boolean disableVanillaFrustum() {
        CameraFrameStore.Candidate f = candidate(Minecraft.getMinecraft());
        return f != null && f.settings.render()
            .disableVanillaFrustum();
    }

    private static BooleanSupplier handMask;

    /** Register once during client initialization. A mask must be false whenever its own view is closed. */
    public static void addHandMask(BooleanSupplier mask) {
        BooleanSupplier previous = handMask;
        handMask = previous == null ? mask : () -> previous.getAsBoolean() || mask.getAsBoolean();
    }

    public static boolean hideHand() {
        if (handMask != null && handMask.getAsBoolean()) return true;
        Minecraft mc = Minecraft.getMinecraft();
        CameraFrameStore.Candidate f = candidate(mc);
        return f != null ? f.settings.render()
            .hideHand()
            : SESSION.visible(mc) && SESSION.settings()
                .render()
                .hideHand();
    }

    private static CameraSettings inputSettings(Minecraft mc) {
        return SESSION.interactive(mc) ? SESSION.settings() : null;
    }

    public static boolean consumeHotbarScroll() {
        CameraSettings s = inputSettings(Minecraft.getMinecraft());
        return s != null && s.input()
            .consumeHotbarScroll();
    }

    public static boolean blockDebugReloads() {
        CameraSettings s = inputSettings(Minecraft.getMinecraft());
        return s != null && s.input()
            .blockDebugReloads();
    }

    public static boolean freezeMouseLook(Entity entity) {
        Minecraft mc = Minecraft.getMinecraft();
        CameraSettings s = inputSettings(mc);
        return entity == mc.thePlayer && (flight != null || s != null && s.input()
            .freeCursor());
    }

    public static boolean setupFog() {
        CameraFrameStore.Candidate f = candidate(Minecraft.getMinecraft());
        if (f == null || !f.settings.render()
            .disableFog()) return false;
        GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_LINEAR);
        GL11.glFogf(GL11.GL_FOG_START, 1.0E8F);
        GL11.glFogf(GL11.GL_FOG_END, 2.0E8F);
        GL11.glDisable(GL11.GL_FOG);
        return true;
    }

    public static void filterMovement(MovementInput input) {
        if (flight != null) {
            input.moveForward = input.moveStrafe = 0;
            input.jump = input.sneak = false;
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        if (client.currentScreen instanceof com.miaokatze.miaokatzecore.client.camera.hud.HudPointerScreen)
            ((com.miaokatze.miaokatzecore.client.camera.hud.HudPointerScreen) client.currentScreen).movement(input);
        CameraSettings s = inputSettings(client);
        if (s != null && SESSION.owner().source instanceof IsometricCamera) {
            IsometricCamera.movement(input);
            return;
        }
        if (s == null || s.input()
            .movement() == WorldCameras.MovementPolicy.NONE) return;
        input.moveForward = input.moveStrafe = 0;
        if (s.input()
            .movement() == WorldCameras.MovementPolicy.ALL) input.jump = input.sneak = false;
    }

    public static boolean allowKey(int keyCode) {
        Minecraft mc = Minecraft.getMinecraft();
        return keyCode == 0 || !SESSION.interactive(mc) || SESSION.owner().source.allowKey(keyCode);
    }

    /** Raw queue filtering also suppresses FML KeyInputEvent and vanilla hard-coded shortcuts. */
    public static boolean allowRawKey(int keyCode) {
        Minecraft mc = Minecraft.getMinecraft();
        CameraSettings settings = inputSettings(mc);
        return settings == null || !settings.input()
            .exclusiveKeyboard() || SESSION.owner().source.allowRawKey(keyCode);
    }

    static CameraFrame pickingFrame(String ownerId, Object worldToken) {
        Minecraft mc = Minecraft.getMinecraft();
        CameraFrame f = frame(ownerId, worldToken);
        return f != null && SESSION.interactive(mc)
            && !INPUT.captured()
            && f.pickReady()
            && f.requestedSlice()
                .equals(
                    SESSION.settings()
                        .slice())
            && SliceBackend.canPick(f) ? f : null;
    }

    /** Original normalized near-plane ray; the slice never changes its origin. */
    public static CameraRay mouseRay(String ownerId, Object worldToken, double displayX, double displayY) {
        CameraFrame f = pickingFrame(ownerId, worldToken);
        return f == null ? null : f.ray(displayX, displayY);
    }

    /** Continuous bottom-left display coordinates, preserving the original near-plane ray and slice interval. */
    public static RayInterval rayInterval(String ownerId, Object worldToken, double displayX, double displayY) {
        CameraFrame f = pickingFrame(ownerId, worldToken);
        return f == null ? null
            : new RayInterval(
                f.ray(displayX, displayY),
                0,
                f.projection()
                    .far()
                    - f.projection()
                        .near()).clip(f.displayedSlice());
    }

    /** Integer framebuffer pixels sample their fragment center, matching GLSL gl_FragCoord. */
    public static RayInterval pixelRayInterval(String ownerId, Object worldToken, int displayX, int displayY) {
        return rayInterval(ownerId, worldToken, displayX + .5, displayY + .5);
    }

    /** NDC output: Y upward. WorldLast uses that invocation's frozen transform. */
    public static ProjectedPoint projectWorld(String ownerId, Object worldToken, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (flight != null || !SESSION.matches(ownerId, worldToken, mc)) return null;
        CameraFrameStore.Candidate c = candidate(mc);
        CameraFrame f = c != null && c.applied ? c.frame : displayed(mc);
        return f == null ? null : f.project(x, y, z);
    }
}
