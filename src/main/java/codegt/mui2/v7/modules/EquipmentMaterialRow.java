// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.FluidStack;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 9: {@code EquipmentMaterialRow}.
 *
 * <p>
 * Selectable device/material row displaying a real {@link ItemStack} or {@link FluidStack} icon
 * (rendered through native Minecraft/Forge texture pipelines), localized name, stock/required or rate
 * metric badge, status LED, and 5-skin editable row chrome ({@code row_*.png}).
 *
 * <p>
 * Pairs directly with {@link AsyncFormController.StableSelectionList} so sorting/filtering keeps
 * the active business ID selected.
 */
public final class EquipmentMaterialRow extends Widget<EquipmentMaterialRow> implements Interactable {

    public enum StatusTone {
        OK,
        WARN,
        ERROR,
        INFO
    }

    private final UiSkin.Context skin;
    private final String businessId;
    private Supplier<ItemStack> itemSupplier;
    private Supplier<FluidStack> fluidSupplier;
    private IDrawable fallbackDrawable;
    private Supplier<String> titleSupplier;
    private Supplier<String> metricSupplier;
    private Supplier<String> subBadgeSupplier;
    private Supplier<StatusTone> toneSupplier = () -> StatusTone.INFO;
    private BooleanSupplier selectedSupplier = () -> false;
    private Runnable onSelect;

    public EquipmentMaterialRow(UiSkin.Context skin, String name, String businessId) {
        this.skin = skin;
        this.businessId = businessId == null ? name : businessId;
        name(name);
        size(160, 22);
    }

    public String businessId() {
        return businessId;
    }

    public EquipmentMaterialRow item(Supplier<ItemStack> itemSupplier) {
        this.itemSupplier = itemSupplier;
        return this;
    }

    public EquipmentMaterialRow fluid(Supplier<FluidStack> fluidSupplier) {
        this.fluidSupplier = fluidSupplier;
        return this;
    }

    public EquipmentMaterialRow fallbackIcon(IDrawable drawable) {
        this.fallbackDrawable = drawable;
        return this;
    }

    public EquipmentMaterialRow title(Supplier<String> titleSupplier) {
        this.titleSupplier = titleSupplier;
        return this;
    }

    public EquipmentMaterialRow metric(Supplier<String> metricSupplier) {
        this.metricSupplier = metricSupplier;
        return this;
    }

    public EquipmentMaterialRow subBadge(Supplier<String> subBadgeSupplier) {
        this.subBadgeSupplier = subBadgeSupplier;
        return this;
    }

    public EquipmentMaterialRow tone(Supplier<StatusTone> toneSupplier) {
        this.toneSupplier = toneSupplier == null ? () -> StatusTone.INFO : toneSupplier;
        return this;
    }

    public EquipmentMaterialRow selectedIf(BooleanSupplier selectedSupplier) {
        this.selectedSupplier = selectedSupplier == null ? () -> false : selectedSupplier;
        return this;
    }

    public EquipmentMaterialRow onSelect(Runnable onSelect) {
        this.onSelect = onSelect;
        return this;
    }

    public EquipmentMaterialRow withAutoTooltip() {
        tooltip(t -> {
            if (titleSupplier != null) t.addLine(IKey.dynamic(titleSupplier));
            if (metricSupplier != null) t.addLine(IKey.dynamic(metricSupplier));
            if (subBadgeSupplier != null) {
                String s = subBadgeSupplier.get();
                if (s != null && !s.isEmpty()) t.addLine(IKey.str(s));
            }
        });
        return this;
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (mouseButton != 0) return Result.IGNORE;
        Interactable.playButtonClickSound();
        if (onSelect != null) onSelect.run();
        return Result.SUCCESS;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 40 || h < 16) return;

        V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        boolean sel = selectedSupplier.getAsBoolean();
        boolean hov = isHovering();

        UITexture bg = sel ? assets.rowSelected : (hov ? assets.rowHover : assets.rowNormal);
        bg.draw(context, 0, 0, w, h, widgetTheme.getTheme());

        // Left status LED
        int ledCol = resolveToneColor(toneSupplier.get(), skin);
        GuiDraw.drawRect(3, (h - 8) / 2, 3, 8, ledCol);

        // Native ItemStack or FluidStack icon in a 16x16 recessed well
        int iconX = 8;
        int iconY = (h - 16) / 2;
        if (V8ControlSurfaces.isMounted(skin)) {
            assets.slotOpen.draw(context, iconX - 1, iconY - 1, 18, 18, widgetTheme.getTheme());
        } else {
            GuiDraw.drawRect(iconX - 1, iconY - 1, 18, 18, tk.insetBg);
            GuiDraw.drawBorderInsideXYWH(iconX - 1, iconY - 1, 18, 18, tk.outline);
        }
        drawMediaIcon(context, iconX, iconY, 16, widgetTheme);

        // Right metric pill
        String metric = metricSupplier == null ? "" : metricSupplier.get();
        String sub = subBadgeSupplier == null ? "" : subBadgeSupplier.get();
        int metricW = metric == null || metric.isEmpty() ? 0 : Math.min(w / 2 - 8, Math.max(38, w < 150 ? 44 : 62));
        if (metricW > 0) {
            int mx = w - metricW - 4;
            int my = (h - 12) / 2;
            V7ModuleSkinAssets.drawBadgePill(context, skin, mx, my, metricW, 12, ledCol, widgetTheme.getTheme());
            UiBehaviors
                .drawFittedSingleLine(metric, mx + 2, my + 1, metricW - 4, 10, tk.badgeText, false, Alignment.Center);
        }

        // Title + optional subtitle/rate line
        int tx = iconX + 20;
        int tw = Math.max(16, w - tx - metricW - 8);
        String title = titleSupplier == null ? businessId : titleSupplier.get();
        if (sub != null && !sub.isEmpty() && h >= 22) {
            UiBehaviors.drawFittedSingleLine(title, tx, 2, tw, 9, tk.textPrimary, !tk.light, Alignment.CenterLeft);
            UiBehaviors.drawFittedSingleLine(sub, tx, 11, tw, 9, tk.textMuted, !tk.light, Alignment.CenterLeft);
        } else {
            UiBehaviors
                .drawFittedSingleLine(title, tx, (h - 10) / 2, tw, 10, tk.textPrimary, !tk.light, Alignment.CenterLeft);
        }
    }

    private void drawMediaIcon(ModularGuiContext context, int x, int y, int size, WidgetThemeEntry<?> widgetTheme) {
        ItemStack stack = itemSupplier == null ? null : itemSupplier.get();
        if (stack != null) {
            new ItemDrawable(stack).draw(context, x, y, size, size, widgetTheme.getTheme());
            return;
        }
        FluidStack fluid = fluidSupplier == null ? null : fluidSupplier.get();
        if (fluid != null && fluid.getFluid() != null) {
            drawNativeFluidIcon(fluid, x, y, size);
            return;
        }
        if (fallbackDrawable != null) {
            fallbackDrawable.draw(context, x, y, size, size, widgetTheme.getTheme());
        }
    }

    public static void drawNativeFluidIcon(FluidStack fluid, int x, int y, int size) {
        IIcon icon = fluid.getFluid()
            .getIcon(fluid);
        if (icon == null) icon = fluid.getFluid()
            .getStillIcon();
        int rgb = fluid.getFluid()
            .getColor(fluid);
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        if (icon == null) {
            GuiDraw.drawRect(x, y, size, size, 0xFF000000 | (rgb & 0xFFFFFF));
            return;
        }
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            GL11.glColor4f(r, g, b, 1.0f);
            float u0 = icon.getMinU();
            float u1 = icon.getMaxU();
            float v0 = icon.getMinV();
            float v1 = icon.getMaxV();
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(u0, v0);
            GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(u0, v1);
            GL11.glVertex2f(x, y + size);
            GL11.glTexCoord2f(u1, v1);
            GL11.glVertex2f(x + size, y + size);
            GL11.glTexCoord2f(u1, v0);
            GL11.glVertex2f(x + size, y);
            GL11.glEnd();
        } finally {
            GL11.glColor4f(1f, 1f, 1f, 1f);
            GL11.glPopAttrib();
        }
    }

    private static int resolveToneColor(StatusTone tone, UiSkin.Context skin) {
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        if (tone == StatusTone.OK) return tk.statusOnline;
        if (tone == StatusTone.WARN) return tk.statusWarn;
        if (tone == StatusTone.ERROR) return tk.statusError;
        return tk.statusInfo;
    }
}
