// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.tooltip;

import java.awt.Point;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.GuiScreenEvent.InitGuiEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.blamejared.controlling.keybinding.ComboKeyBinding;
import com.blamejared.controlling.keybinding.KeyModifier;
import com.cleanroommc.modularui.api.event.KeyboardInputEvent;
import com.cleanroommc.modularui.api.event.MouseInputEvent;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.RichTooltipEvent;
import com.gtnewhorizon.gtnhlib.client.event.RenderTooltipEvent;
import com.miaokatze.miaokatzecore.api.tooltip.TooltipPages;
import com.miaokatze.miaokatzecore.api.tooltip.component.NativeTooltipPage;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipPageBody;

import codechicken.nei.KeyManager;
import codechicken.nei.LayoutManager;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.item.ItemFluidDisplay;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class TooltipController {

    private static final String CATEGORY = "miaokatzecore.keys.tooltip.category";
    private final KeyBinding details = new KeyBinding("miaokatzecore.keys.details", Keyboard.KEY_V, CATEGORY);
    private final KeyBinding tier = new KeyBinding("miaokatzecore.keys.tier", Keyboard.KEY_Z, CATEGORY);
    private final KeyBinding select = new KeyBinding("miaokatzecore.keys.select", Keyboard.KEY_TAB, CATEGORY);
    private final KeyBinding pin = new KeyBinding("miaokatzecore.keys.pin", Keyboard.KEY_C, CATEGORY);
    private static TooltipController installed;
    private final boolean chromatic = Loader.isModLoaded("chromatictooltips");

    private GuiScreen screen;
    private GuiScreen currentGui;
    private String key = "";
    private int mouseX, mouseY;
    private long lastRender;
    private final TooltipButtonState buttons = new TooltipButtonState();
    private final boolean nei = Loader.isModLoaded("NotEnoughItems");
    private static java.util.function.BooleanSupplier tierHeld = () -> false;

    static boolean tierHeld() {
        return tierHeld.getAsBoolean();
    }

    public static void install() {
        TooltipController input = new TooltipController();
        installed = input;
        ClientRegistry.registerKeyBinding(input.details);
        ClientRegistry.registerKeyBinding(input.tier);
        ClientRegistry.registerKeyBinding(input.select);
        ClientRegistry.registerKeyBinding(input.pin);
        TooltipPages.bindLabels(() -> label(input.details), () -> label(input.tier));
        tierHeld = () -> held(input.tier) && matches(input.tier, input.tier.getKeyCode());
        MinecraftForge.EVENT_BUS.register(input);
        FMLCommonHandler.instance()
            .bus()
            .register(input);
        if (input.chromatic) {
            MinecraftForge.EVENT_BUS.register(new ChromaticHover());
            com.miaokatze.miaokatzecore.client.tooltip.NativeTooltipClient.install();
        }
    }

    private void hovered(GuiScreen gui, ItemStack stack) {
        if (chromatic) return;
        screen = gui;
        key = TooltipPages.identity(stack);
        TooltipPages.rendered(key);
        mouseX = Mouse.getX();
        mouseY = Mouse.getY();
        lastRender = com.miaokatze.miaokatzecore.api.tooltip.TooltipAnimationClock.nowNanos();
    }

    @SubscribeEvent
    public void newFrame(net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Pre event) {
        key = "";
        if (chromatic) {
            TooltipPinning.beginFrame(event.gui);
            NativeTooltipMouse.newFrame();
        }
    }

    @SubscribeEvent
    public void enterGui(InitGuiEvent.Post event) {
        TooltipPages.flush();
        if (chromatic) TooltipPinning.screen(Minecraft.getMinecraft().currentScreen);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        GuiScreen current = Minecraft.getMinecraft().currentScreen;
        if (chromatic) TooltipPinning.screen(current);
        buttons.screen(current);
        if (current != currentGui) {
            TooltipPages.flush();
            currentGui = current;
        }
        if (current == null || current != screen) {
            screen = null;
            key = "";
        }
    }

    @SubscribeEvent
    public void vanilla(RenderTooltipEvent event) {
        hovered(event.gui, event.itemStack);
    }

    @SubscribeEvent
    public void modular(RichTooltipEvent.PostText event) {
        hovered(Minecraft.getMinecraft().currentScreen, event.getItemStack());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void keyboard(KeyboardInputEvent.Pre event) {
        if (!Keyboard.getEventKeyState() || Keyboard.isRepeatEvent()) return;
        if (pressed(event.gui, Keyboard.getEventKey(), pointer())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void mouse(MouseInputEvent.Pre event) {
        int button = Mouse.getEventButton();
        if (button < 0) return;
        buttons.screen(event.gui);
        if (!Mouse.getEventButtonState()) {
            if (buttons.release(button)) event.setCanceled(true);
            return;
        }
        buttons.release(button);
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        Point mouse = new Point(
            Mouse.getEventX() * size.getScaledWidth() / mc.displayWidth,
            size.getScaledHeight() - Mouse.getEventY() * size.getScaledHeight() / mc.displayHeight - 1);
        int code = button - 100;
        boolean accepted = pressed(event.gui, code, mouse);
        if (!accepted && chromatic
            && !configured(code)
            && button == 0
            && !GuiScreen.isShiftKeyDown()
            && !GuiScreen.isCtrlKeyDown()
            && !alt()) {
            TooltipPinning.screen(event.gui);
            NativeTooltipMouse.Pointer hit = NativeTooltipMouse.pointerAt(event.gui, mouse);
            if (hit != null && TooltipPinning.interactive(hit.context) && hit.action != null)
                accepted = hit.action.getAsBoolean();
        }
        if (accepted) {
            buttons.claim(button);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void drawPinned(net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post event) {
        if (chromatic) TooltipPinning.drawPinned();
    }

    private static Point pointer() {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        return new Point(
            Mouse.getX() * size.getScaledWidth() / mc.displayWidth,
            size.getScaledHeight() - Mouse.getY() * size.getScaledHeight() / mc.displayHeight - 1);
    }

    private boolean configured(int code) {
        return matches(select, code) || matches(pin, code)
            || matches(tier, code)
            || matches(details, code)
            || nei && NeiInput.recognizes(code);
    }

    /** Only the upstream page-navigation call needs an adapter; ordinary context lookup is untouched. */
    public static Boolean navigatePinned(boolean forward) {
        if (installed == null || !installed.chromatic) return null;
        GuiScreen gui = Minecraft.getMinecraft().currentScreen;
        TooltipPinning.screen(gui);
        NativeTooltipMouse.Pointer hit = NativeTooltipMouse.pointerAt(gui, pointer());
        if (hit == null || !TooltipPinning.interactive(hit.context)) return null;
        if (installed.typing(gui)) return false;
        boolean changed = forward ? hit.context.nextTooltipPage() : hit.context.previousTooltipPage();
        if (changed) NativeTooltipMouse.clear();
        return changed;
    }

    private static String label(KeyBinding binding) {
        if (binding.getKeyCode() == Keyboard.KEY_NONE)
            return StatCollector.translateToLocal("miaokatzecore.keys.unbound");
        if (Loader.isModLoaded("controlling") && Chords.available(binding)) return Chords.label(binding);
        return GameSettings.getKeyDisplayString(binding.getKeyCode());
    }

    public static String pinKeyLabel() {
        return installed == null ? "C" : label(installed.pin);
    }

    public static String selectKeyLabel() {
        return installed == null ? "Tab" : label(installed.select);
    }

    public static boolean selectHeld() {
        return installed != null && held(installed.select);
    }

    public static boolean pinned() {
        return installed != null && installed.chromatic && TooltipPinning.pinned();
    }

    public static boolean isPinned(String item) {
        return pinned() && item.equals(TooltipPinning.key());
    }

    private static boolean alt() {
        return Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
    }

    private static boolean held(KeyBinding binding) {
        int code = binding.getKeyCode();
        return code > 0 ? Keyboard.isKeyDown(code) : code < 0 && Mouse.isButtonDown(code + 100);
    }

    private boolean pressed(GuiScreen gui, int code, Point mouse) {
        if (gui == null || gui != Minecraft.getMinecraft().currentScreen || code == Keyboard.KEY_NONE) return false;
        if (chromatic) TooltipPinning.screen(gui);
        if (chromatic && nei && NeiInput.recognizes(code) && TooltipPinning.active(gui)) {
            if (typing(gui)) return false;
            NativeTooltipMouse.Pointer hit = NativeTooltipMouse.pointerAt(gui, mouse);
            if (hit != null && TooltipPinning.interactive(hit.context)) {
                MaterialSprite.Material material = hit.material == null ? TooltipPinning.windowMaterial(hit.context)
                    : hit.material;
                if (material != null) {
                    // The material owns this query even if NEI finds no recipe. Never query a different item behind it.
                    NeiInput.open(code, material);
                    return true;
                }
            }
        }
        boolean choose = matches(select, code);
        boolean pinning = chromatic && matches(pin, code);
        boolean cycle = matches(details, code);
        boolean changeTier = matches(tier, code);
        if (!choose && !pinning && !cycle && !changeTier || typing(gui)) return false;
        Supplier<ItemStack> stackAtPointer = () -> mouse.equals(pointer()) && nei && gui instanceof GuiContainer
            ? NeiInput.stackAt((GuiContainer) gui)
            : null;
        if (pinning) return mouse.equals(pointer()) && TooltipPinning.toggle(gui, mouse, stackAtPointer);
        if (chromatic) TooltipPinning.screen(gui);
        boolean fixed = pinned();
        String item = chromatic ? TooltipPinning.inputKey(gui, mouse, stackAtPointer) : hoveredKey(gui, stackAtPointer);
        if (item.isEmpty()) return false;
        TooltipPageBody document = chromatic ? TooltipPinning.inputDocument(gui, mouse, stackAtPointer)
            : NativeTooltipPage.document(item);
        boolean page = document != null;
        if (page && Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) return false;
        if (choose) {
            boolean changed = page && NativeTooltipPage.act(document, NativeTooltipPage.Action.SELECT);
            if (changed && chromatic) {
                if (fixed) TooltipPinning.followSelected();
                else ChromaticHover.follow(item);
            }
            return changed;
        }
        boolean changed = page && NativeTooltipPage
            .act(document, changeTier ? NativeTooltipPage.Action.TIER : NativeTooltipPage.Action.VARIANT);
        if (changed && chromatic) TooltipPinning.refresh();
        return changed;
    }

    private String hoveredKey(GuiScreen gui, Supplier<ItemStack> stackAtPointer) {
        if (gui != screen || key.isEmpty()
            || com.miaokatze.miaokatzecore.api.tooltip.TooltipAnimationClock.nowNanos() - lastRender > 300000000L)
            return "";
        boolean stillPointed = mouseX == Mouse.getX() && mouseY == Mouse.getY()
            || key.equals(TooltipPages.identity(stackAtPointer.get()));
        return stillPointed ? key : "";
    }

    private boolean typing(GuiScreen gui) {
        ModularScreen modular = ModularScreen.getCurrent();
        return modular != null && modular.getContext()
            .getFocusedWidget() != null || nei && NeiInput.focused() || typingInVanillaField(gui);
    }

    private static boolean matches(KeyBinding binding, int code) {
        if (binding.getKeyCode() != code || code == Keyboard.KEY_NONE) return false;
        if (Loader.isModLoaded("controlling") && Chords.available(binding)) return Chords.matches(binding, code);
        return !GuiScreen.isCtrlKeyDown() && !GuiScreen.isShiftKeyDown() && !alt();
    }

    // Optional GTNH Controlling adapter. Match exactly the chord configured in the Controls screen.
    private static final class Chords {

        static boolean available(KeyBinding key) {
            return key instanceof ComboKeyBinding;
        }

        static String label(KeyBinding binding) {
            return ((ComboKeyBinding) binding).controlling$getDisplayName();
        }

        static boolean matches(KeyBinding binding, int code) {
            if (binding.getKeyCode() != code) return false;
            KeyModifier wanted = ((ComboKeyBinding) binding).controlling$getKeyModifier();
            for (KeyModifier modifier : KeyModifier.VALUES) {
                if (modifier == KeyModifier.NONE || modifier.matches(code)) continue;
                if (modifier.isActive() != (modifier == wanted)) return false;
            }
            return true;
        }
    }

    // Many inventory screens (including AE terminals) own vanilla text fields without exposing focus.
    // Inspect only on an eligible tooltip shortcut. Never take the key if focus cannot be determined.
    private static boolean typingInVanillaField(GuiScreen gui) {
        for (Class<?> type = gui.getClass(); type != GuiScreen.class && type != null; type = type.getSuperclass()) {
            java.lang.reflect.Field[] fields;
            try {
                fields = type.getDeclaredFields();
            } catch (LinkageError | SecurityException unavailable) {
                return true;
            }
            for (java.lang.reflect.Field field : fields) {
                if (!net.minecraft.client.gui.GuiTextField.class.isAssignableFrom(field.getType())) continue;
                try {
                    field.setAccessible(true);
                    net.minecraft.client.gui.GuiTextField text = (net.minecraft.client.gui.GuiTextField) field.get(gui);
                    if (text != null && text.isFocused()) return true;
                } catch (ReflectiveOperationException | SecurityException ex) {
                    return true;
                }
            }
        }
        return false;
    }

    // Kept in a separately loaded class: Core also runs without Chromatic Tooltips.
    public static final class ChromaticHover {

        @SubscribeEvent
        public void rendered(com.slprime.chromatictooltips.event.RenderTooltipEvent event) {
            TooltipPinning.rendered(event);
            ChartPointer.rendered(event);
        }

        static void follow(String key) {
            ChartPointer.follow(key);
        }
    }

    private static final class NeiInput {

        private static final String RECIPE = "recipe.recipe";
        private static final String USAGE = "recipe.usage";

        static boolean recognizes(int code) {
            return code != Keyboard.KEY_NONE && NEIClientConfig.isEnabled()
                && (code == KeyManager.getKeyCode(RECIPE) || code == KeyManager.getKeyCode(USAGE));
        }

        static void open(int code, MaterialSprite.Material material) {
            ItemStack stack = material.item == null ? ItemFluidDisplay.createStack(material.fluid, 0L)
                : new ItemStack(material.item, 1, material.meta);
            if (stack == null) return;
            if (code == KeyManager.getKeyCode(RECIPE)) GuiCraftingRecipe.openRecipeGui("item", stack);
            else GuiUsageRecipe.openRecipeGui("item", stack);
        }

        static ItemStack stackAt(GuiContainer gui) {
            return GuiContainerManager.getStackMouseOver(gui);
        }

        static boolean focused() {
            return LayoutManager.getInputFocused() != null;
        }
    }
}
