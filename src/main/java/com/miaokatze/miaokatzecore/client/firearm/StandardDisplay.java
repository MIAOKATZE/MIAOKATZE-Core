// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.firearm;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.model.AdvancedModelLoader;
import net.minecraftforge.client.model.IModelCustom;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.firearm.Firearms;
import com.miaokatze.miaokatzecore.api.firearm.Firearms.Action;
import com.miaokatze.miaokatzecore.client.camera.WorldCameraHooks;
import com.miaokatze.miaokatzecore.client.render.GlScope;
import com.miaokatze.miaokatzecore.internal.firearm.GunScript;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Only registered standard items participate. Specialized weapons keep their own event owners. */
public final class StandardDisplay implements IItemRenderer {

    private static final StandardDisplay INSTANCE = new StandardDisplay();
    private final Map<Item, Binding> guns = new IdentityHashMap<>();
    private Binding current;
    private FirearmHud hud;
    private int loaded, spare;
    private float partial;
    private String title;

    private StandardDisplay() {}

    private static final class Binding {

        final Firearms kit;
        final String ammo, speed, mode;
        final int capacity, reload;
        final GunScript script;
        final ResourceLocation texture;
        IModelCustom model;

        Binding(Firearms kit, String ammo, int capacity, int rpm, boolean automatic, GunScript script) {
            this.kit = kit;
            this.ammo = ammo;
            this.capacity = capacity;
            this.speed = rpm + " RPM";
            mode = automatic ? "auto" : "single";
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
                        INSTANCE.guns.values()
                            .forEach(binding -> binding.model = null);
                    });
            }
        }
        INSTANCE.guns.put(item, new Binding(kit, ammo, capacity, rpm, automatic, script));
        if (script != null) MinecraftForgeClient.registerItemRenderer(item, INSTANCE);
    }

    private Binding visible(Minecraft mc) {
        if (mc.thePlayer == null || mc.theWorld == null
            || mc.currentScreen != null
            || mc.gameSettings.hideGUI
            || mc.renderViewEntity != mc.thePlayer
            || WorldCameraHooks.hideHand()) return null;
        ItemStack stack = mc.thePlayer.getHeldItem();
        return stack == null ? null : guns.get(stack.getItem());
    }

    private static String label(String key) {
        return StatCollector.translateToLocal("miaokatzecore.firearm." + key);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Binding b = visible(mc);
        if (b == null) {
            current = null;
            return;
        }
        EntityPlayer player = mc.thePlayer;
        ItemStack stack = player.getHeldItem();
        int count = b.kit.loaded(stack);
        int remaining = b.kit.reserve(stack, player.inventory);
        String name = stack.getDisplayName();
        if (current == b && count == loaded && spare == remaining && name.equals(title)) return;
        current = b;
        title = name;
        loaded = count;
        spare = remaining;
        hud = new FirearmHud(
            title,
            label(b.mode),
            b.kit.stack(b.ammo)
                .getDisplayName(),
            b.speed,
            label("stock"),
            b.capacity,
            count,
            remaining,
            false);
    }

    @SubscribeEvent
    public void pre(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        Minecraft mc = Minecraft.getMinecraft();
        Binding b = visible(mc);
        if (b == null) return;
        event.setCanceled(true);
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (mc.gameSettings.thirdPersonView != 0 || b.age(stack, Action.RELOAD, event.partialTicks) < b.reload) return;
        int x = event.resolution.getScaledWidth() / 2, y = event.resolution.getScaledHeight() / 2;
        float age = b.age(stack, Action.SHOT, event.partialTicks);
        FirearmHud.reticle(
            x,
            y,
            FirearmHud.gap(0, age),
            4,
            b.age(stack, Action.HIT, event.partialTicks) < 4 ? 0xffad39 : 0xfffef1,
            true);
    }

    @SubscribeEvent
    public void post(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || current == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (current != visible(mc)) return;
        hud.draw(mc, event.resolution.getScaledWidth(), event.resolution.getScaledHeight(), false);
        float age = current.age(mc.thePlayer.getHeldItem(), Action.RELOAD, event.partialTicks);
        if (age < current.reload) hud.meter(label("reloading"), age / current.reload, 0xffce67);
        else if (loaded == 0) hud.hint(label(spare > 0 ? "load" : "empty"));
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) partial = event.renderTickTime;
    }

    @Override
    public boolean handleRenderType(ItemStack item, ItemRenderType type) {
        return type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        return false;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        Binding b = guns.get(stack.getItem());
        if (b == null || b.script == null) return;
        GunScript script = b.script;
        if (b.model == null) b.model = AdvancedModelLoader.loadModel(new ResourceLocation(script.model));
        float[] pose = type == ItemRenderType.EQUIPPED_FIRST_PERSON ? script.first : script.third;
        float kick = Math.max(0, 1 - b.age(stack, Action.SHOT, partial) / script.recoverTicks);
        kick *= kick;
        float reload = (float) Math.sin(Math.PI * Math.min(1, b.age(stack, Action.RELOAD, partial) / b.reload));
        try (GlScope scope = new GlScope()) {
            if (b.texture == null) {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glColor4f(.39f, .43f, .45f, 1);
            } else {
                Minecraft.getMinecraft()
                    .getTextureManager()
                    .bindTexture(b.texture);
                GL11.glColor4f(1, 1, 1, 1);
            }
            GL11.glTranslatef(pose[0], pose[1] - reload * script.lower, pose[2] + kick * script.kick);
            GL11.glRotatef(pose[3] + kick * script.rise, 1, 0, 0);
            GL11.glRotatef(pose[4], 0, 1, 0);
            GL11.glRotatef(pose[5] + reload * script.tilt, 0, 0, 1);
            GL11.glScalef(script.scale, script.scale, script.scale);
            b.model.renderAll();
        }
    }
}
