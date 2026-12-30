// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.firearm;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.model.AdvancedModelLoader;
import net.minecraftforge.client.model.IModelCustom;
import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.firearm.FireMode;
import com.miaokatze.miaokatzecore.api.firearm.Firearms;
import com.miaokatze.miaokatzecore.api.firearm.Firearms.Action;
import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;
import com.miaokatze.miaokatzecore.api.firearm.ShotSpread;
import com.miaokatze.miaokatzecore.client.camera.WorldCameras;
import com.miaokatze.miaokatzecore.client.render.GlScope;
import com.miaokatze.miaokatzecore.internal.firearm.GunControls;
import com.miaokatze.miaokatzecore.internal.firearm.GunScript;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Only registered standard items participate. Specialized weapons keep their own event owners. */
public final class StandardDisplay implements IItemRenderer {

    private static final StandardDisplay INSTANCE = new StandardDisplay();
    private final Map<Item, Binding> guns = new IdentityHashMap<>();
    private final Map<Firearms, Map<String, PartModel>> parts = new IdentityHashMap<>();
    private final StandardModels models = new StandardModels(
        AdvancedModelLoader::loadModel,
        (path, failure) -> LogManager.getLogger("MiaoGun")
            .warn("Cannot load firearm model " + path, failure));
    private Binding current;
    private FirearmHud hud;
    private int loaded, spare;
    private float partial;
    private String title, ammo;
    private int capacity, slot;
    private FireMode mode;
    private StandardControls controls;
    private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
    private float verticalFov = 70;
    private final FirearmHud.Warning reserveWarning = new FirearmHud.Warning();
    private final FirearmHud.Warning warning = new FirearmHud.Warning();

    private StandardDisplay() {}

    private static final class PartModel {

        final GunScript.Attachment attachment;
        final ResourceLocation texture;

        PartModel(GunScript.Attachment attachment) {
            this.attachment = attachment;
            texture = attachment.texture == null ? null : new ResourceLocation(attachment.texture);
        }

        void draw(StandardModels models) {
            IModelCustom model = models.get(attachment.model);
            if (model == null) return;
            try (GlScope scope = new GlScope()) {
                bindTexture(texture);
                float[] p = attachment.pose;
                GL11.glTranslatef(p[0], p[1], p[2]);
                GL11.glRotatef(p[3], 1, 0, 0);
                GL11.glRotatef(p[4], 0, 1, 0);
                GL11.glRotatef(p[5], 0, 0, 1);
                model.renderAll();
            }
        }
    }

    private static final class Binding {

        final Firearms kit;
        final String speed;
        final int reload;
        final GunScript script;
        final ResourceLocation texture;

        Binding(Firearms kit, int rpm, GunScript script) {
            this.kit = kit;
            this.speed = rpm + " RPM";
            this.script = script;
            reload = script == null ? 20 : script.reloadTicks;
            texture = script == null || script.texture == null ? null : new ResourceLocation(script.texture);
        }

        float age(ItemStack stack, Action action, float partial) {
            long tick = kit.actionTick(stack, action);
            if (tick < 0 || Minecraft.getMinecraft().theWorld == null) return Float.POSITIVE_INFINITY;
            long elapsed = Minecraft.getMinecraft().theWorld.getTotalWorldTime() - tick;
            return elapsed < -20 ? Float.POSITIVE_INFINITY : Math.max(0, elapsed + partial);
        }
    }

    public static void bind(Firearms kit, Item item, String ammo, int capacity, int rpm, boolean automatic,
        GunScript script) {
        if (INSTANCE.guns.isEmpty()) {
            MinecraftForge.EVENT_BUS.register(INSTANCE);
            FMLCommonHandler.instance()
                .bus()
                .register(INSTANCE);
            if (Minecraft.getMinecraft()
                .getResourceManager() instanceof IReloadableResourceManager) {
                ((IReloadableResourceManager) Minecraft.getMinecraft()
                    .getResourceManager()).registerReloadListener(manager -> {
                        INSTANCE.current = null;
                        INSTANCE.models.reload();
                    });
            }
        }
        if (script != null && script.fps && INSTANCE.controls == null) INSTANCE.controls = new StandardControls();
        INSTANCE.guns.put(item, new Binding(kit, rpm, script));
        if (script != null) {
            Map<String, PartModel> models = INSTANCE.parts.computeIfAbsent(kit, key -> new HashMap<>());
            script.attachments.forEach((id, part) -> { if (part.model != null) models.put(id, new PartModel(part)); });
            MinecraftForgeClient.registerItemRenderer(item, INSTANCE);
        }
    }

    private Binding visible(Minecraft mc) {
        return FirearmHud.visible(mc) ? held(mc) : null;
    }

    private Binding held(Minecraft mc) {
        ItemStack stack = mc.thePlayer.getHeldItem();
        return stack == null ? null : guns.get(stack.getItem());
    }

    private Binding active(Minecraft mc) {
        if (controls == null || mc.thePlayer == null
            || mc.theWorld == null
            || mc.currentScreen != null
            || !mc.inGameHasFocus
            || mc.renderViewEntity != mc.thePlayer
            || !mc.thePlayer.isEntityAlive()
            || mc.thePlayer.isPlayerSleeping()
            || mc.gameSettings.debugCamEnable
            || WorldCameras.currentOwnerId() != null) return null;
        Binding b = held(mc);
        return b != null && b.script != null && b.script.fps ? b : null;
    }

    /** Same bounded input channel as the standard bindings. Only active FPS items accept commands. */
    public static void send(Button button) {
        Minecraft mc = Minecraft.getMinecraft();
        if (INSTANCE.active(mc) == null) return;
        EntityPlayer player = mc.thePlayer;
        GunControls.send(
            player.inventory.currentItem,
            player.getHeldItem()
                .getItem(),
            player.dimension,
            button);
    }

    private Binding select(Minecraft mc) {
        Binding b = active(mc);
        if (b == null) controls.select(null, null);
        else controls.select(
            mc.thePlayer,
            mc.thePlayer.getHeldItem()
                .getItem());
        return b;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void screen(GuiOpenEvent event) {
        if (controls != null && event.gui != null) controls.select(null, null);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void mouse(MouseEvent event) {
        if (controls == null || event.button < 0 || event.button > 1) return;
        if (select(Minecraft.getMinecraft()) == null) return;
        if (controls.mouse(event.button, event.buttonstate, event.isCanceled())) {
            event.setCanceled(true);
            KeyBinding.setKeyBindState(event.button - 100, false);
        }
    }

    @SubscribeEvent
    public void key(InputEvent.KeyInputEvent event) {
        shortcut(Keyboard.getEventKey(), Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent());
    }

    @SubscribeEvent
    public void mouseKey(InputEvent.MouseInputEvent event) {
        if (controls == null) return;
        // FML posts this event after vanilla has switched slots, even for two wheel steps within one tick.
        if (Mouse.getEventDWheel() != 0) select(Minecraft.getMinecraft());
        if (Mouse.getEventButton() > 1) shortcut(Mouse.getEventButton() - 100, Mouse.getEventButtonState());
    }

    private void shortcut(int code, boolean pressed) {
        if (controls == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        boolean handle = select(mc) != null && pressed;
        controls.key(code, handle);
    }

    @SubscribeEvent
    public void world(RenderWorldLastEvent event) {
        Binding b = visible(Minecraft.getMinecraft());
        if (b == null || b.script == null || (b.script.hipSpread == 0 && b.script.aimSpread == 0)) return;
        // Sample the actual world projection, including vanilla FOV interpolation and other camera modifiers.
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
        float cotangent = projection.get(5);
        if (cotangent > 0 && Float.isFinite(cotangent))
            verticalFov = (float) Math.toDegrees(2 * Math.atan(1 / cotangent));
    }

    @SubscribeEvent
    public void fov(FOVUpdateEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.entity != mc.thePlayer || mc.gameSettings.thirdPersonView != 0) return;
        Binding b = active(mc);
        if (b != null) event.newfov *= 1 - controls.focus(partial) * (1 - 1 / b.kit.zoom(mc.thePlayer.getHeldItem()));
    }

    private static String label(String key) {
        return StatCollector.translateToLocal("miaokatzecore.firearm." + key);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (controls != null) {
            Binding active = select(mc);
            if (active != null) controls
                .tick(active.script.aimTicks, active.age(mc.thePlayer.getHeldItem(), Action.RELOAD, 0) < active.reload);
        }
        Binding b = visible(mc);
        if (b == null) {
            current = null;
            warning.clear();
            reserveWarning.clear();
            return;
        }
        EntityPlayer player = mc.thePlayer;
        ItemStack stack = player.getHeldItem();
        int count = b.kit.loaded(stack);
        int remaining = b.kit.reserve(stack, player.inventory);
        int limit = b.kit.capacity(stack);
        boolean direct = b.script != null && b.script.direct;
        String name = stack.getDisplayName();
        String selected = b.kit.ammunition(stack);
        FireMode action = b.kit.mode(stack);
        if (current == b && slot == player.inventory.currentItem
            && count == loaded
            && spare == remaining
            && name.equals(title)
            && mode == action
            && capacity == limit
            && selected.equals(ammo)) return;
        if (current != b || slot != player.inventory.currentItem || !selected.equals(ammo)) {
            warning.clear();
            reserveWarning.clear();
        }
        reserveWarning.update(player.ticksExisted, remaining, direct ? -1 : limit);
        warning.update(player.ticksExisted, direct ? remaining : count, direct ? 0 : limit / 5);
        current = b;
        slot = player.inventory.currentItem;
        title = name;
        loaded = count;
        spare = remaining;
        capacity = limit;
        mode = action;
        ammo = selected;
        hud = new FirearmHud(
            title,
            label(mode == FireMode.SEMI ? "single" : mode == FireMode.AUTO ? "auto" : "burst"),
            b.kit.stack(ammo)
                .getDisplayName(),
            b.speed,
            label("stock"),
            capacity,
            loaded,
            spare,
            direct);
    }

    @SubscribeEvent
    public void pre(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        Binding b = held(mc);
        if (b == null) return;
        event.setCanceled(true);
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!FirearmHud.visible(mc) || b.age(stack, Action.RELOAD, event.partialTicks) < b.reload) return;
        int x = event.resolution.getScaledWidth() / 2, y = event.resolution.getScaledHeight() / 2;
        float age = b.age(stack, Action.SHOT, event.partialTicks);
        float focus = b.script != null && b.script.fps ? controls.focus(event.partialTicks) : 0;
        int gap = FirearmHud.gap(focus, age);
        if (b.script != null && (b.script.hipSpread > 0 || b.script.aimSpread > 0)) {
            double degrees = ShotSpread.angle(b.script.hipSpread, b.script.aimSpread, focus, age);
            gap = Math.max(
                2,
                (int) Math
                    .round(Math.min(y, ShotSpread.radius(degrees, event.resolution.getScaledHeight(), verticalFov))));
        }
        FirearmHud.reticle(x, y, gap, 4, 0xfffef1, true);
        FirearmHud.hit(x, y, b.age(stack, Action.HIT, event.partialTicks), 1);
        if (current == b && b.script != null && b.script.fps) {
            boolean empty = (b.script.direct ? spare : loaded) == 0;
            float primaryAge = warning.age(mc.thePlayer.ticksExisted, event.partialTicks);
            if (!empty && primaryAge >= FirearmHud.Warning.DURATION) FirearmHud.alert(
                x,
                y,
                gap + 4,
                reserveWarning.age(mc.thePlayer.ticksExisted, event.partialTicks),
                label(spare == 0 ? "none" : "reserve"),
                "",
                spare == 0 ? 0xff5549 : 0xffad39);
            boolean canLoad = !b.script.direct && spare > 0;
            FirearmHud.alert(
                x,
                y,
                gap + 4,
                primaryAge,
                label(empty ? canLoad ? "reload" : "empty" : "low"),
                canLoad ? controls.reloadKey() : "",
                empty ? 0xff5549 : 0xffad39);
        }
    }

    @SubscribeEvent
    public void post(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || current == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (current != visible(mc)) return;
        hud.draw(mc, event.resolution.getScaledWidth(), event.resolution.getScaledHeight(), false);
        float age = current.age(mc.thePlayer.getHeldItem(), Action.RELOAD, event.partialTicks);
        if (age < current.reload) hud.reload(label("reloading"), age / current.reload);
        else if (current.script != null && current.script.fps) {
            if (!current.script.direct && loaded == 0 && spare > 0) {
                String key = controls.reloadKey();
                hud.hint(key.isEmpty() ? label("reload") : "[" + key + "] " + label("reload"));
            }
        } else if (loaded == 0) hud.hint(label(spare > 0 ? "load" : "empty"));
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) partial = event.renderTickTime;
    }

    @Override
    public boolean handleRenderType(ItemStack item, ItemRenderType type) {
        if (type != ItemRenderType.EQUIPPED && type != ItemRenderType.EQUIPPED_FIRST_PERSON) return false;
        Binding b = guns.get(item.getItem());
        // Declining the renderer here lets Forge draw the item's ordinary sprite with its native transform.
        return b != null && b.script != null && models.get(b.script.model) != null;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        Binding b = guns.get(stack.getItem());
        return type == ItemRenderType.EQUIPPED_FIRST_PERSON && helper == ItemRendererHelper.EQUIPPED_BLOCK
            && b != null
            && b.script != null
            && b.script.fps;
    }

    private static void bindTexture(ResourceLocation texture) {
        if (texture == null) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(.39f, .43f, .45f, 1);
        } else {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(texture);
            GL11.glColor4f(1, 1, 1, 1);
        }
    }

    private static float lerp(float[] pose, float[] aim, int index, float focus) {
        return pose[index] + (aim[index] - pose[index]) * focus;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        Binding b = guns.get(stack.getItem());
        if (b == null || b.script == null) return;
        GunScript script = b.script;
        IModelCustom model = models.get(script.model);
        if (model == null) return;
        float[] pose = type == ItemRenderType.EQUIPPED_FIRST_PERSON ? script.first : script.third;
        float kick = Math.max(0, 1 - b.age(stack, Action.SHOT, partial) / script.recoverTicks);
        kick *= kick * b.kit.recoil(stack);
        boolean first = script.fps && type == ItemRenderType.EQUIPPED_FIRST_PERSON;
        float focus = first ? controls.focus(partial) : 0;
        float reload = (float) Math.sin(Math.PI * Math.min(1, b.age(stack, Action.RELOAD, partial) / b.reload));
        try (GlScope scope = new GlScope()) {
            bindTexture(b.texture);
            if (first) {
                // Undo Forge's equipped-block origin and vanilla's fixed hand pose. Preserve equip animation.
                GL11.glTranslatef(.5f, .5f, .5f);
                GL11.glScalef(2.5f, 2.5f, 2.5f);
                GL11.glRotatef(-45, 0, 1, 0);
                GL11.glTranslatef(-.56f, .52f, .72f);
            }
            GL11.glTranslatef(
                lerp(pose, script.aim, 0, focus),
                lerp(pose, script.aim, 1, focus) - reload * script.lower,
                lerp(pose, script.aim, 2, focus) + kick * script.kick);
            GL11.glRotatef(lerp(pose, script.aim, 3, focus) + kick * script.rise, 1, 0, 0);
            GL11.glRotatef(lerp(pose, script.aim, 4, focus), 0, 1, 0);
            GL11.glRotatef(lerp(pose, script.aim, 5, focus) + reload * script.tilt, 0, 0, 1);
            GL11.glScalef(script.scale, script.scale, script.scale);
            model.renderAll();
            Map<String, PartModel> attachments = parts.get(b.kit);
            if (!attachments.isEmpty()) {
                for (String slot : script.slots.keySet()) {
                    PartModel part = attachments.get(b.kit.installed(stack, slot));
                    if (part != null) part.draw(models);
                }
            }
        }
    }
}
