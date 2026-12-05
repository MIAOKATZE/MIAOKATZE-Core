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

import com.cleanroommc.modularui.widgets.slot.FluidSlot;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.PhantomItemSlot;
import com.cleanroommc.modularui.widgets.textfield.TextEditorWidget;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.BuiltinSkins;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.skin.V8Skins;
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
            "MiaoUI: five opt-in themes, seven optional controls, native slot and document construction, "
                + "shader off and unavailable");
    }

    public static final class CommonLayout {

        public CommonLayout() {
            for (UiSkin base : new UiSkin[] { BuiltinSkins.NEKO, BuiltinSkins.SCIFI, BuiltinSkins.INDUSTRIAL,
                BuiltinSkins.ENAMEL, BuiltinSkins.KRAFT }) {
                UiSkin v8 = V8Skins.of(base);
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
                    require(classic.surfaceBg == 0xFFFFF5D4 && classic.insetBg == 0xFFEBD29A, "Classic Neko paper");
                    require(
                        mounted.surfaceBg == 0xFFE4D7B7 && mounted.insetBg == 0xFFD3BE96
                            && mounted.accent == 0xFF85490C
                            && mounted.textMuted == 0xFF66421D,
                        "V9 Neko paper and ink");
                } else {
                    require(classic == mounted, "Shared palette for " + base.id());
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
