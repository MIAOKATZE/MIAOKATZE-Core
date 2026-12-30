// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.client.tooltip;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.BiFunction;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraftforge.common.MinecraftForge;

import com.miaokatze.miaokatzecore.api.tooltip.TooltipPages;
import com.miaokatze.miaokatzecore.api.tooltip.component.NativeTooltips;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipBlock;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipChart;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipGuide;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipInput;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipPageBody;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipQr;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipTable;
import com.slprime.chromatictooltips.api.ITooltipComponent;
import com.slprime.chromatictooltips.api.TooltipContext;
import com.slprime.chromatictooltips.api.TooltipModifier;
import com.slprime.chromatictooltips.api.TooltipTarget;
import com.slprime.chromatictooltips.component.InlineComponent;
import com.slprime.chromatictooltips.event.ItemInfoEnricherEvent;
import com.slprime.chromatictooltips.event.TextLinesConverterEvent;
import com.slprime.chromatictooltips.event.TooltipEnricherEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Optional rendering backend. Authored documents and actual rendered targets have separate lifetimes. */
public final class NativeTooltipClient implements NativeTooltips.Backend {

    private static final Map<Class<?>, BiFunction<String, TooltipBlock, ITooltipComponent>> renderers = new LinkedHashMap<>();
    // Weak, identity-based targets are owned by Chromatic contexts; ordinary rendering cannot retain a GUI/world.
    private static final Map<TooltipTarget, TooltipPageBody> renderedDocuments = new WeakHashMap<>();
    private final Thread clientThread = Thread.currentThread();
    // Chromatic preserves row objects. Index the component anchors themselves, so a second query
    // for the same item cannot steal the first query's chart, tier selector or links.
    private final Map<Object, Binding> anchors = new IdentityHashMap<>();
    private final ArrayDeque<Binding> recent = new ArrayDeque<>();

    private static final class Binding {

        final String item;
        final TooltipPageBody body;

        Binding(String item, TooltipPageBody body) {
            this.item = item;
            this.body = body;
        }
    }

    private static boolean installed;

    public static void install() {
        if (installed) return;
        installed = true;
        registerRenderer(TooltipTable.class, NativeTableComponent::new);
        registerRenderer(TooltipQr.class, NativeQrComponent::new);
        registerRenderer(TooltipInput.class, NativeInputComponent::new);
        registerRenderer(TooltipGuide.class, NativeGuideComponent::new);
        registerRenderer(TooltipChart.class, NativeChartComponent::new);
        NativeTooltipClient adapter = new NativeTooltipClient();
        NativeTooltips.install(adapter);
        MinecraftForge.EVENT_BUS.register(adapter);
        if (Minecraft.getMinecraft()
            .getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) Minecraft.getMinecraft()
                .getResourceManager()).registerReloadListener(manager -> {
                    adapter.anchors.clear();
                    adapter.recent.clear();
                    renderedDocuments.clear();
                    TooltipPinning.clear();
                });
        }
    }

    public static <T extends TooltipBlock> void registerRenderer(Class<T> type,
        BiFunction<String, T, ITooltipComponent> renderer) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(renderer);
        if (renderers.containsKey(type))
            throw new IllegalArgumentException("Duplicate tooltip renderer: " + type.getName());
        renderers.put(type, (item, block) -> renderer.apply(item, type.cast(block)));
    }

    @Override
    public boolean prepare(String item, TooltipPageBody body) {
        if (Thread.currentThread() != clientThread || body.fallbackLines()
            .isEmpty()) return false;
        List<String> rows = body.fallbackLines();
        Binding binding = new Binding(item, body);
        int from = 0;
        for (TooltipPageBody.Span span : body.spans) {
            for (; from < span.from; from++) if (rows.get(from)
                .contains("://")) anchors.put(rows.get(from), binding);
            anchors.put(rows.get(span.from), binding);
            from = span.to;
        }
        for (; from < rows.size(); from++) if (rows.get(from)
            .contains("://")) anchors.put(rows.get(from), binding);
        recent.addLast(binding);
        if (recent.size() > 128) {
            Binding oldest = recent.removeFirst();
            for (String row : oldest.body.fallbackLines()) anchors.remove(row, oldest);
        }
        return true;
    }

    /** Use the typed native item section before Chromatic splits, colours or wraps lines. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void itemInfo(ItemInfoEnricherEvent event) {
        if (Thread.currentThread() != clientThread) return;
        String item = TooltipPages.identity(event.target.getItem());
        if (item.isEmpty()) return;
        TooltipPageBody document = convertDocument(item, event.tooltip);
        if (document != null) renderedDocuments.put(event.target, document);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void convert(TextLinesConverterEvent event) {
        if (Thread.currentThread() != clientThread) return;
        String item = TooltipPages.identity(event.target.getItem());
        if (item.isEmpty()) return;
        TooltipPageBody document = convertDocument(item, event.list);
        if (document != null) renderedDocuments.put(event.target, document);
    }

    static TooltipPageBody document(TooltipContext context) {
        return context == null ? null : renderedDocuments.get(context.getTarget());
    }

    /** Public section insertion preserves upstream title/modifier trees and their revision tracking. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void positionHeader(TooltipEnricherEvent event) {
        if (Thread.currentThread() != clientThread) return;
        String item = TooltipPages.identity(event.context.getItem());
        if (item.isEmpty() && !event.context.getTarget()
            .isFluid()) return;
        List<ITooltipComponent> controls = new ArrayList<>();
        controls.add(new NativePinComponent(item));
        TooltipPageBody document = document(event.context);
        if (document != null && event.context.getActiveModifier() == TooltipModifier.NONE) {
            for (TooltipPageBody.Span span : document.spans) {
                if (span.block instanceof TooltipGuide && ((TooltipGuide) span.block).kind == TooltipGuide.Kind.TIER)
                    controls.add(new NativeGuideComponent(item, (TooltipGuide) span.block));
            }
        }
        addControls(event.context, controls);
    }

    static void addControls(TooltipContext context, List<ITooltipComponent> controls) {
        int afterHeader = context.getSections()
            .indexOf(context.getSection("header")) + 1;
        context.addSection(
            afterHeader,
            "miaokatzecore-controls",
            Collections.singletonList(new InlineComponent(Collections.singletonList(controls), 4, 0)));
    }

    void convert(String item, List<Object> lines) {
        convertDocument(item, lines);
    }

    private TooltipPageBody convertDocument(String item, List<Object> lines) {
        TooltipPageBody document = null;
        for (int start = lines.size() - 1; start >= 0; start--) {
            Object anchor = lines.get(start);
            Binding binding = anchors.get(anchor);
            if (binding == null || !binding.item.equals(item)) continue;
            TooltipPageBody body = binding.body;
            List<String> rows = body.fallbackLines();
            TooltipPageBody.Span span = null;
            for (TooltipPageBody.Span candidate : body.spans) {
                if (rows.get(candidate.from) == anchor) {
                    span = candidate;
                    break;
                }
            }
            if (span == null) {
                NativeLinkComponent.convert(lines.subList(start, start + 1));
                continue;
            }
            int end = start + span.to - span.from;
            if (end > lines.size()) continue;
            int i = start + 1;
            while (i < end && lines.get(i) == rows.get(span.from + i - start)) i++;
            if (i != end) continue;
            document = body;
            BiFunction<String, TooltipBlock, ITooltipComponent> factory = renderers.get(span.block.getClass());
            if (factory == null) continue;
            boolean tier = span.block instanceof TooltipGuide
                && ((TooltipGuide) span.block).kind == TooltipGuide.Kind.TIER;
            ITooltipComponent part = tier ? null : render(factory, item, span.block);
            if (!tier && part == null) continue;
            lines.subList(start, end)
                .clear();
            if (part != null) lines.add(start, part);
        }
        return document;
    }

    private static ITooltipComponent render(BiFunction<String, TooltipBlock, ITooltipComponent> factory, String item,
        TooltipBlock block) {
        try {
            return factory.apply(item, block);
        } catch (RuntimeException | LinkageError unavailable) {
            // Keep the complete original lines if a renderer or an optional client API is unavailable.
            return null;
        }
    }

}
