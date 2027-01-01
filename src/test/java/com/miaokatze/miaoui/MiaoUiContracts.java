// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.io.IOUtils;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.widgets.slot.FluidSlot;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.PhantomItemSlot;
import com.cleanroommc.modularui.widgets.textfield.TextEditorWidget;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.BuiltinSkins;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.skin.V8Skins;
import com.miaokatze.miaoui.template.MiaoTemplates.FullscreenWorkbenchShell;
import com.miaokatze.miaoui.widget.MiaoButton;
import com.miaokatze.miaoui.widget.MiaoSlots;

import codegt.mui2.v7.modules.AePatternSlotCard;
import codegt.mui2.v7.modules.EquipmentMaterialRow;
import codegt.mui2.v7.modules.HeroReadoutCard;
import codegt.mui2.v7.modules.MultiChannelVuMeter;
import codegt.mui2.v7.modules.NixieTubeDisplay;
import codegt.mui2.v7.modules.OptionalActionLight;
import codegt.mui2.v7.modules.PixelMetricGaugeCard;
import codegt.mui2.v7.modules.PixelMfdScreen;
import codegt.mui2.v7.modules.PixelScrollFrame;
import codegt.mui2.v7.modules.RadialWheelAppearance;
import codegt.mui2.v7.modules.ThermalZoneBar;
import codegt.mui2.v7.modules.TrafficLedDisplay;
import codegt.mui2.v7.modules.V7ModuleSkinAssets;
import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8HardwareShaders;
import codegt.mui2.v7.modules.VfdSegmentDisplay;
import cpw.mods.fml.common.asm.transformers.SideTransformer;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;

/** Focused construction and shader contracts with the physical client classes unavailable. */
public final class MiaoUiContracts {

    public static void main(String[] args) throws ReflectiveOperationException, IOException {
        List<URL> roots = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path")
            .split(File.pathSeparator)) {
            roots.add(
                new File(entry).toURI()
                    .toURL());
        }
        Field side = FMLLaunchHandler.class.getDeclaredField("side");
        side.setAccessible(true);
        side.set(null, Side.SERVER);
        try (CommonClasses loader = new CommonClasses(roots.toArray(new URL[0]), new SideTransformer())) {
            Class.forName("com.miaokatze.miaokatzecore.MiaokatzeCore", true, loader);
            loader.loadClass(CommonLayout.class.getName())
                .getConstructor()
                .newInstance();
            require(loader.denied.isEmpty(), "Common layout requested client classes " + loader.denied);
            loader.loadClass(ShaderModes.class.getName())
                .getConstructor()
                .newInstance();
        }
        System.out.println(
            "MiaoUI: five classic and six V8 themes, day/night transitions, native slots and documents, "
                + "shader off and unavailable");
    }

    public static final class CommonLayout {

        public CommonLayout() {
            UiSkin[] originals = { BuiltinSkins.NEKO, BuiltinSkins.SCIFI, BuiltinSkins.INDUSTRIAL, BuiltinSkins.ENAMEL,
                BuiltinSkins.KRAFT };
            String[] names = { "neko", "scifi", "industrial", "enamel", "kraft" };
            for (int i = 0; i < originals.length; i++) {
                UiSkin base = originals[i];
                UiSkin v8 = V8Skins.of(base);
                String id = names[i];
                require(
                    UiSkin.Registry.get(id) == base && ("miaoui:" + id).equals(base.themeId())
                        && ("miaoui:v8_" + id).equals(v8.themeId()),
                    "Stable classic and opt-in theme names for " + id);
                require(
                    base != v8 && base.id()
                        .equals(v8.id()),
                    "Separate skin identities");
                require(!base.isV8() && v8.isV8(), "Explicit opt-in");
                require(V8Skins.of(v8) == v8, "Stable variant");
                require(
                    V8Skins.fromTheme(base.themeId()) == null && V8Skins.fromTheme(v8.themeId()) == v8,
                    "Native theme isolation");

                UiSkin.Context context = new UiSkin.Context(v8);
                V7ModuleSkinAssets.Tokens classic = V7ModuleSkinAssets.tokens(new UiSkin.Context(base));
                V7ModuleSkinAssets.Tokens mounted = V7ModuleSkinAssets.tokens(context);
                if (base == BuiltinSkins.NEKO) {
                    require(
                        classic.surfaceBg == 0xFFFFF5D4 && classic.insetBg == 0xFFEBD29A
                            && classic.accent == 0xFFD47A10
                            && classic.textMuted == 0xFF6B461E,
                        "Classic Neko paper and ink");
                    require(
                        classic != mounted && mounted.light
                            && mounted.surfaceBg == 0xFFF2E5C7
                            && mounted.insetBg == 0xFFDCC59F
                            && mounted.accent == 0xFF92541F
                            && mounted.textMuted == 0xFF6B4C32,
                        "Daytime Neko surfaces and ink");
                } else {
                    require(classic == mounted, "Shared palette for " + base.id());
                }
                controls(context);
            }
            UiSkin night = BuiltinSkins.NEKO_NIGHT;
            require(
                night.isV8() && "nekonight".equals(night.id())
                    && "miaoui:v8_nekonight".equals(night.themeId())
                    && UiSkin.Registry.get("nekonight") == night
                    && V8Skins.of(night) == night
                    && V8Skins.fromTheme(night.themeId()) == night
                    && V8Skins.fromTheme("miaoui:nekonight") == null,
                "Night Neko has one native V8 identity");
            UiSkin.Context evening = new UiSkin.Context(night);
            V7ModuleSkinAssets.Tokens dark = V7ModuleSkinAssets.tokens(evening);
            require(
                !dark.light && dark.surfaceBg == 0xFF1C2946
                    && dark.insetBg == 0xFF111B33
                    && dark.accent == 0xFFFFCF77
                    && dark.textMuted == 0xFFBED3E4,
                "Nighttime Neko surfaces and ink");
            controls(evening);
            clock(V8Skins.of(BuiltinSkins.NEKO), night);
        }

        private static void clock(UiSkin day, UiSkin night) {
            // Also exercise negative time, overflow of a signed int, sleeping across midnight and rewinding.
            for (long epoch : new long[] { -24000L, 0L, 24000L * Integer.MAX_VALUE }) {
                for (int tick = 0; tick < 24000; tick++) {
                    long time = epoch + tick;
                    if (V8Skins.nekoAt(time) != (tick < 12000 ? day : night))
                        throw new AssertionError("Unexpected Neko theme at world time " + time);
                }
            }
            UiSkin.Context changing = new UiSkin.Context(day);
            UiSkin.Context other = new UiSkin.Context(day);
            List<UiSkin> transitions = new ArrayList<>();
            changing.onChange(transitions::add);
            other.onChange(ignored -> { throw new AssertionError("An independent screen changed skin"); });
            UITexture daySlot = V8ControlSurfaces.texture(changing, V8ControlSurfaces.Surface.SLOT);
            V7ModuleSkinAssets.Tokens dayInk = V7ModuleSkinAssets.tokens(changing);
            for (long time : new long[] { 11999, 12000, 12000, 23999, 24000, 24001, 23999, 11999 }) {
                UiSkin skin = V8Skins.nekoAt(time);
                changing.setSkin(skin);
                require(changing.skin() == skin && other.skin() == day, "Independent screen contexts");
                require(
                    (V8ControlSurfaces.texture(changing, V8ControlSurfaces.Surface.SLOT) == daySlot) == (skin == day)
                        && (V7ModuleSkinAssets.tokens(changing) == dayInk) == (skin == day),
                    "The same context resolves its current slot surface and ink");
            }
            require(transitions.equals(java.util.Arrays.asList(night, day, night, day)), "One event per transition");
        }

        private static double linear(int component) {
            double c = (component & 255) / 255.0;
            return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
        }

        private static double luminance(int rgb) {
            return .2126 * linear(rgb >> 16) + .7152 * linear(rgb >> 8) + .0722 * linear(rgb);
        }

        private static double contrast(int a, int b) {
            double x = luminance(a), y = luminance(b);
            return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
        }

        private static void controls(UiSkin.Context context) {
            FullscreenWorkbenchShell shell = new FullscreenWorkbenchShell("fullscreen", context);
            require(
                !shell.resizer()
                    .hasFixedSize(),
                "Fullscreen layout must follow the viewport");
            require(!shell.isDraggable(), "A viewport-anchored panel must never start a drag");
            V7ModuleSkinAssets.Tokens ink = V7ModuleSkinAssets.tokens(context);
            for (int background : new int[] { ink.surfaceBg, ink.insetBg }) {
                require(
                    contrast(ink.textPrimary, background) >= 4.5 && contrast(ink.textMuted, background) >= 4.5
                        && contrast(ink.accent, background) >= 3,
                    "Readable text and marks for " + context.skin()
                        .themeId());
            }
            for (MiaoSlots.Kind kind : MiaoSlots.Kind.values()) {
                ItemSlot nativeSlot = new ItemSlot();
                require(
                    MiaoSlots.skinItemSlot(context, nativeSlot, kind, null, null) == nativeSlot,
                    "Retain native slot for " + kind);
                ItemSlot first = MiaoSlots.itemSlot(
                    context,
                    kind,
                    () -> { throw new AssertionError("Read-only state queried during assembly"); },
                    null);
                ItemSlot second = MiaoSlots.itemSlot(context, kind, null, null);
                require(
                    first != second && !first.isSynced() && !second.isSynced(),
                    "Independent native slots before server sync for " + kind);
            }
            List<? extends IWidget> slots = MiaoSlots.playerInventory(context)
                .getChildren();
            require(slots.size() == 36, "Native player inventory and hotbar");
            for (int i = 0; i < slots.size(); i++) {
                require(
                    slots.get(i) instanceof ItemSlot && ("slot_" + i).equals(
                        slots.get(i)
                            .getName()),
                    "Native player slot identity " + i);
            }
            ItemSlot item = new ItemSlot();
            PhantomItemSlot pattern = new PhantomItemSlot();
            FluidSlot fluid = new FluidSlot();
            require(MiaoSlots.skinItemSlot(context, item) == item, "Native item slot");
            require(MiaoSlots.skinPhantomSlot(context, pattern) == pattern, "Native phantom slot");
            require(MiaoSlots.skinFluidSlot(context, fluid) == fluid, "Native fluid slot");
            new AePatternSlotCard(context, "pattern", item).outputItem(() -> null)
                .outputFluid(() -> null);
            new EquipmentMaterialRow(context, "material", "entry").item(() -> null)
                .fluid(() -> null);
            TextEditorWidget document = new TextEditorWidget();
            require(V8ControlSurfaces.skinInput(context, document) == document, "Native document");

            new TrafficLedDisplay(context, "traffic");
            new NixieTubeDisplay(context, "nixie");
            new VfdSegmentDisplay(context, "pressure").value(() -> "148.2")
                .unit(() -> "bar");
            new PixelMfdScreen(context, "crt").primary(() -> "1430", () -> "K")
                .subChannelRatios(() -> 0.25, () -> 0.8);
            for (HeroReadoutCard.ReadoutStyle style : HeroReadoutCard.ReadoutStyle.values()) {
                new HeroReadoutCard(context, "value").readoutStyle(style);
            }
            new MultiChannelVuMeter(context, "channels");
            new ThermalZoneBar(context, "thermal");
            new PixelMetricGaugeCard(context, "gauge");
            new PixelScrollFrame(context, "scroll");
            new RadialWheelAppearance.RadialWheelWidget(context, "wheel", Collections::emptyList, null, null, null);
            new OptionalActionLight(context);

            MiaoButton control = new MiaoButton(context).availableIf(() -> false)
                .action(() -> { throw new AssertionError("Disabled action invoked"); });
            require(!control.triggerIfAvailable(), "Disabled button action");
        }
    }

    public static final class ShaderModes {

        public ShaderModes() {
            UiClock.setShadersEnabled(false);
            require(UiShaders.status() == UiShaders.Status.DISABLED, "V7 shader preference");
            require(!V8HardwareShaders.isAvailable(), "V8 shader preference");
            UiClock.setShadersEnabled(true);
            V8HardwareShaders.setSimulatedNoGl20(true);
            require(V8HardwareShaders.isSimulatedNoGl20() && !V8HardwareShaders.isAvailable(), "V9 GL fallback");
            V8HardwareShaders.setSimulatedNoGl20(false);
            require(UiShaders.status() == UiShaders.Status.UNSUPPORTED, "V7 absent GL20");
            require(!V8HardwareShaders.isAvailable(), "V8 absent GL20");
        }
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static final class CommonClasses extends URLClassLoader {

        private final List<String> denied = new ArrayList<>();
        private final SideTransformer transformer;

        private CommonClasses(URL[] roots, SideTransformer transformer) {
            super(
                roots,
                ClassLoader.getSystemClassLoader()
                    .getParent());
            this.transformer = transformer;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("net.minecraft.client.") || name.startsWith("org.lwjgl.")
                || name.equals("com.cleanroommc.modularui.screen.ModularScreen")
                || name.equals("com.miaokatze.miaoui.client.MiaoUiClient")) {
                denied.add(name);
                throw new ClassNotFoundException(name);
            }
            return super.loadClass(name, resolve);
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (!name.startsWith("com.cleanroommc.modularui.") && !name.startsWith("com.miaokatze.")
                && !name.startsWith("codegt.mui2.")
                && !name.startsWith("net.minecraft.")
                && !name.startsWith("net.minecraftforge.")) {
                return super.findClass(name);
            }
            URL source = findResource(name.replace('.', '/') + ".class");
            if (source == null) throw new ClassNotFoundException(name);
            try (InputStream stream = source.openStream()) {
                byte[] bytecode = transformer.transform(name, name, IOUtils.toByteArray(stream));
                return defineClass(name, bytecode, 0, bytecode.length);
            } catch (IOException exception) {
                throw new ClassNotFoundException(name, exception);
            }
        }
    }
}
