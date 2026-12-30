// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.util.MovementInput;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.cleanroommc.modularui.factory.ClientGUI;
import com.miaokatze.miaokatzecore.client.camera.internal.IsometricUse;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;

/** Lowest-priority world view. A tool can temporarily own the camera without owning this toggle. */
public final class IsometricCamera implements WorldCameras.Source, CameraControls {

    private static final String OWNER = "miaokatzecore:isometric";
    private static IsometricCamera instance;
    private final KeyBinding toggle = new KeyBinding(
        "miaokatzecore.camera.key.toggle",
        Keyboard.KEY_NONE,
        "miaokatzecore.camera.key.category");
    private IsometricPreferences prefs;
    private IsometricView view;
    private EntityClientPlayerMP player;
    private WorldCameras.Lease lease;
    private CameraSettings settings;

    private IsometricCamera() {}

    public static void install() {
        if (instance != null) return;
        instance = new IsometricCamera();
        ClientRegistry.registerKeyBinding(instance.toggle);
        FMLCommonHandler.instance()
            .bus()
            .register(instance);
    }

    @SubscribeEvent
    public void key(InputEvent.KeyInputEvent event) {
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) toggle(Keyboard.getEventKey());
    }

    @SubscribeEvent
    public void mouse(InputEvent.MouseInputEvent event) {
        if (Mouse.getEventButtonState()) toggle(Mouse.getEventButton() - 100);
    }

    private void toggle(int code) {
        if (code == Keyboard.KEY_NONE || toggle.getKeyCode() != code || !toggle.isPressed()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!playing(mc)) return;
        if (lease != null) {
            exit();
            return;
        }
        if (WorldCameras.entry() != null || player != null) return;
        if (prefs == null) prefs = IsometricPreferences.load(mc.mcDataDir);
        player = mc.thePlayer;
        view = new IsometricView(player.rotationYaw, prefs.follow());
        configure();
        acquire(mc);
        if (lease == null) exit();
        else if (prefs.smooth()) WorldCameraHooks.enterFromKey(lease);
    }

    private static boolean playing(Minecraft mc) {
        return mc.currentScreen == null && mc.inGameHasFocus
            && mc.theWorld != null
            && mc.thePlayer != null
            && mc.thePlayer.isEntityAlive()
            && mc.renderViewEntity == mc.thePlayer
            && CameraSession.windowActive();
    }

    private void acquire(Minecraft mc) {
        lease = WorldCameras.tryAcquire(OWNER, mc.theWorld, Integer.MIN_VALUE, this, () -> lease = null);
    }

    private void exit() {
        WorldCameras.Lease active = lease;
        player = null;
        view = null;
        settings = null;
        prefs.resetSession();
        if (active == null) return;
        if (prefs.smooth()) WorldCameraHooks.exitFromKey(active);
        else active.close();
    }

    static void tick(Minecraft mc) {
        IsometricCamera camera = instance;
        if (camera == null || camera.player == null) return;
        if (camera.player != mc.thePlayer || camera.player.worldObj != mc.theWorld || !camera.player.isEntityAlive()) {
            camera.exit();
            return;
        }
        if (camera.lease == null && WorldCameras.entry() == null && playing(mc)) camera.acquire(mc);
    }

    static void leaveWorld() {
        if (instance != null && instance.player != null) instance.exit();
    }

    private void configure() {
        if (view == null) return;
        view.follow(prefs.follow());
        settings = CameraSettings.builder()
            .render(
                CameraSettings.Render.builder()
                    .renderPlayerBody(true)
                    .hideHand(true)
                    .disableFog(true)
                    .disableCull(true)
                    .disableVanillaFrustum(true)
                    .build())
            .input(
                CameraSettings.Input.builder()
                    .freeCursor(true)
                    .exclusiveKeyboard(true)
                    .build())
            .hud(
                CameraSettings.Hud.builder()
                    .crosshair(CameraSettings.Hud.Crosshair.HIDDEN)
                    .build())
            .navigation(
                CameraSettings.Navigation.builder()
                    .pan(true)
                    .yaw(true)
                    .pitch(true)
                    .zoom(true)
                    .panExcludesControl(true)
                    .rotateDrag(1, 0)
                    .rotateExcludesControl(true)
                    .rotationClickThreshold(3)
                    .rotationDegreesPerPixel(.35 * prefs.rotateSpeed())
                    .wheelZoom(CameraSettings.Navigation.WheelZoom.DIRECT_EXCEPT_ALT)
                    .wheelDeltaUnit(CameraSettings.Navigation.WheelDeltaUnit.AUTO)
                    .wheelSensitivity(1.5 * prefs.zoomSpeed())
                    .wheelZoomLimit(1.4)
                    .pitchRange(IsometricView.MIN_PITCH, IsometricView.MAX_PITCH)
                    .scaleRange(IsometricView.MIN_SCALE, IsometricView.MAX_SCALE)
                    .build())
            .guiPolicy(WorldCameras.GuiPolicy.KEEP)
            .automatic(prefs.automatic())
            .automaticLighting(prefs.light())
            .slice(prefs.slice())
            .build();
    }

    @Override
    public CameraSettings settings() {
        return settings;
    }

    @Override
    public CameraControls controls() {
        return this;
    }

    @Override
    public WorldCameras.View sample(float partial, int width, int height) {
        if (player == null || player != Minecraft.getMinecraft().thePlayer) return null;
        return view.sample(
            player.lastTickPosX + (player.posX - player.lastTickPosX) * partial,
            player.lastTickPosY + (player.posY - player.lastTickPosY) * partial - player.yOffset + 1,
            player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partial,
            width,
            height,
            System.nanoTime(),
            prefs.smooth());
    }

    @Override
    public boolean holdCutaway() {
        return view.moving();
    }

    @Override
    public boolean supports(CameraControl control) {
        return control != CameraControl.SLICE;
    }

    @Override
    public boolean supportsSettings() {
        return true;
    }

    @Override
    public void openSettings() {
        ClientGUI.open(new IsometricSettingsScreen(prefs, this::configure, this::exit));
    }

    @Override
    public void panWorld(double dx, double dy, double dz) {
        view.panWorld(dx, dy, dz);
        prefs.following(view.following());
    }

    @Override
    public void rotate(double yaw, double pitch) {
        view.rotate(yaw, pitch);
    }

    @Override
    public void zoom(double factor) {
        view.zoom(factor);
    }

    @Override
    public void zoomAt(double factor, CameraFrame frame, int x, int y) {
        view.zoomAt(factor, frame, x, y);
    }

    @Override
    public void resetView() {
        view.reset();
        prefs.following(true);
    }

    @Override
    public boolean allowRawKey(int code) {
        if (code == toggle.getKeyCode() || !Keyboard.getEventKeyState()) return true;
        if (code != Keyboard.KEY_ESCAPE && code != Keyboard.KEY_F
            && code != Keyboard.KEY_HOME
            && code != Keyboard.KEY_END) return true;
        if (!Keyboard.isRepeatEvent()) {
            if (code == Keyboard.KEY_ESCAPE) exit();
            else if (code == Keyboard.KEY_HOME) view.home();
            else if (code == Keyboard.KEY_END) view.top();
            else {
                view.focus();
                prefs.following(true);
            }
        }
        return false;
    }

    static void movement(MovementInput input) {
        if (input.moveForward == 0 && input.moveStrafe == 0) return;
        CameraFrame frame = WorldCameraHooks.frame();
        if (frame == null) return;
        movement(
            input,
            frame.pose()
                .yawDegrees(),
            instance.player.rotationYaw);
    }

    // Screen up is (sin(camera), -cos(camera)). Vanilla converts local strafe/forward back to
    // world space using the player's own yaw. Invert that last rotation, preserving sneak speed.
    static void movement(MovementInput input, double cameraYaw, double playerYaw) {
        double angle = Math.toRadians(cameraYaw + 180 - playerYaw);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        float forward = input.moveForward, left = input.moveStrafe;
        input.moveForward = (float) (forward * cos + left * sin);
        input.moveStrafe = (float) (left * cos - forward * sin);
    }

    /** The native tick and renderer both query the target. Never use the pan anchor as an eye. */
    public static void mouseOver(Minecraft mc) {
        if (instance != null && instance.lease != null) instance.target(mc, Mouse.getX(), Mouse.getY());
    }

    private boolean target(Minecraft mc, int x, int y) {
        CameraFrame frame = WorldCameraHooks.pickingFrame(OWNER, mc.theWorld);
        mc.pointedEntity = null;
        if (frame == null || mc.thePlayer != player || mc.renderViewEntity != player) {
            mc.objectMouseOver = null;
            return false;
        }
        MovingObjectPosition hit = IsometricPick.pick(mc, frame, x, y);
        mc.objectMouseOver = hit;
        Entity entity = hit.entityHit;
        if (entity instanceof EntityLivingBase || entity instanceof EntityItemFrame) mc.pointedEntity = entity;
        return true;
    }

    @Override
    public void rotationClick(int button, int displayX, int displayY) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.keyBindUseItem.getKeyCode() != button - 100 || player.isUsingItem()
            || !target(mc, displayX, displayY)) return;
        face(mc.objectMouseOver);
        ((IsometricUse) mc).miaokatze$useTarget();
    }

    void worldPress(Minecraft mc, int button, int x, int y) {
        int code = button - 100;
        if ((code == mc.gameSettings.keyBindUseItem.getKeyCode() || code == mc.gameSettings.keyBindAttack.getKeyCode())
            && target(mc, x, y)) face(mc.objectMouseOver);
    }

    private void face(MovingObjectPosition hit) {
        if (hit == null || hit.typeOfHit == MovingObjectPosition.MovingObjectType.MISS) return;
        Vec3 eye = player.getPosition(1);
        Vec3 point = hit.hitVec;
        double dx = point.xCoord - eye.xCoord, dy = point.yCoord - eye.yCoord, dz = point.zCoord - eye.zCoord;
        double horizontal = Math.hypot(dx, dz);
        if (horizontal > 1e-6) player.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
    }
}
