// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.UnaryOperator;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.widget.MiaoDraw;

/**
 * Checklist Module 5: {@code TimelinePanel} (Revised & Expanded).
 *
 * <p>
 * Wraps a host-owned timeline track widget (e.g. GTUDK structure animation track) without replacing
 * its frame selection or playback callbacks:
 * 1. Clearly distinguishes {@code FIRST_FRAME} (prev disabled), {@code LAST_FRAME} (next disabled),
 * {@code PLAYING} (active pulsing indicator + pause glyph), {@code PAUSED}, and {@code DISABLED}.
 * 2. Uses {@link DomainIconButton} with high-contrast disabled styling across all 5 skins (fixes
 * white-on-light-kraft invisible disabled buttons).
 * 3. Reorders controls cleanly in narrow {@code 380x240} viewports so track + frame counter stay unobstructed.
 */
public final class TimelinePanel extends ParentWidget<TimelinePanel> implements ILayoutWidget {

    public static final class Action {

        public final BooleanSupplier available;
        public final Runnable run;
        public final IKey tooltip;

        public Action(BooleanSupplier available, Runnable run) {
            this(available, run, null);
        }

        public Action(BooleanSupplier available, Runnable run, IKey tooltip) {
            this.available = available == null ? () -> true : available;
            this.run = run;
            this.tooltip = tooltip;
        }
    }

    private final UiSkin.Context skin;
    private final Widget<?> track;
    private final IntSupplier currentFrame;
    private final IntSupplier totalFrames;
    private final BooleanSupplier playing;
    private BooleanSupplier timelineDisabled = () -> false;
    private UnaryOperator<String> stateLabel = UnaryOperator.identity();
    private final DomainIconButton previousBtn;
    private final DomainIconButton playPauseBtn;
    private final DomainIconButton nextBtn;

    public TimelinePanel(UiSkin.Context skin, String name, Widget<?> track, IntSupplier currentFrame,
        IntSupplier totalFrames, BooleanSupplier playing, Action previous, Action playPause, Action next) {
        this.skin = skin;
        this.track = track;
        this.currentFrame = currentFrame;
        this.totalFrames = totalFrames;
        this.playing = playing == null ? () -> false : playing;
        name(name);

        this.previousBtn = DomainIconButton.create(
            skin,
            name + "-prev",
            tintedIcon("arrow_left"),
            () -> !timelineDisabled.getAsBoolean() && previous.available.getAsBoolean() && currentFrame.getAsInt() > 1,
            () -> false,
            previous.tooltip == null ? IKey.str("Previous Frame / 上一帧") : previous.tooltip,
            previous.run);

        IDrawable playGlyph = tintedIcon("play");
        IDrawable pauseGlyph = tintedIcon("pause");

        this.playPauseBtn = DomainIconButton
            .create(
                skin,
                name + "-play",
                playGlyph,
                () -> !timelineDisabled.getAsBoolean() && playPause.available.getAsBoolean(),
                this.playing,
                playPause.tooltip == null ? IKey.str("Play / Pause / 播放或暂停") : playPause.tooltip,
                playPause.run)
            .stateIcons(pauseGlyph, playGlyph, pauseGlyph, playGlyph);

        this.nextBtn = DomainIconButton.create(
            skin,
            name + "-next",
            tintedIcon("arrow_right"),
            () -> !timelineDisabled.getAsBoolean() && next.available.getAsBoolean()
                && currentFrame.getAsInt() < Math.max(1, totalFrames.getAsInt()),
            () -> false,
            next.tooltip == null ? IKey.str("Next Frame / 下一帧") : next.tooltip,
            next.run);

        child(track).child(previousBtn)
            .child(playPauseBtn)
            .child(nextBtn);
    }

    public TimelinePanel disabled(BooleanSupplier disabled) {
        this.timelineDisabled = disabled == null ? () -> false : disabled;
        return this;
    }

    public TimelinePanel stateLabel(UnaryOperator<String> stateLabel) {
        this.stateLabel = stateLabel;
        return this;
    }

    public String transportStateTag() {
        if (timelineDisabled.getAsBoolean()) return "DISABLED";
        if (playing.getAsBoolean()) return "PLAYING";
        int cur = currentFrame.getAsInt();
        int tot = Math.max(1, totalFrames.getAsInt());
        if (cur <= 1) return "FIRST_FRAME";
        if (cur >= tot) return "LAST_FRAME";
        return "PAUSED";
    }

    private IDrawable tintedIcon(final String iconName) {
        return (context, x, y, w, h, widgetTheme) -> {
            V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
            int tint = timelineDisabled.getAsBoolean() ? tk.textDisabled : tk.textPrimary;
            MiaoDraw.drawTintedIcon(skin.skin(), context, iconName, x, y, Math.min(w, h), tint, widgetTheme);
        };
    }

    @Override
    public boolean layoutWidgets() {
        if (!UiBehaviors.isSized(this)) return false;
        applyLayout();
        return true;
    }

    @Override
    public boolean postLayoutWidgets() {
        if (UiBehaviors.isSized(this)) applyLayout();
        return true;
    }

    private void applyLayout() {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 96 || h < 34) return;

        boolean compact = w < 220 || h < 54;
        int pad = 5;
        int btnW = compact ? 16 : 18;
        int btnH = compact ? 16 : 18;
        int gap = 3;

        int ctrlY = pad;
        UiBehaviors.place(previousBtn, pad, ctrlY, btnW, btnH);
        UiBehaviors.place(playPauseBtn, pad + btnW + gap, ctrlY, btnW, btnH);
        UiBehaviors.place(nextBtn, pad + (btnW + gap) * 2, ctrlY, btnW, btnH);

        int trackY = ctrlY + btnH + 4;
        int trackH = Math.max(14, h - trackY - pad);
        UiBehaviors.place(track, pad, trackY, Math.max(40, w - pad * 2), trackH);
    }

    @Override
    public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 40 || h < 24) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        boolean isPlaying = playing.getAsBoolean();
        boolean isDisabled = timelineDisabled.getAsBoolean();
        int border = isDisabled ? tk.textDisabled : (isPlaying ? tk.accentBright : tk.bevelDark);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, border, tk.surfaceBg);

        // Status LED + frame readout pill to the right of the 3 transport buttons
        int cur = currentFrame.getAsInt();
        int tot = Math.max(1, totalFrames.getAsInt());
        boolean compact = w < 220 || h < 54;
        int btnW = compact ? 16 : 18;
        int infoX = 5 + (btnW + 3) * 3 + 4;
        int infoW = Math.max(24, w - infoX - 5);

        int ledCol = isDisabled ? tk.textDisabled
            : (isPlaying ? tk.statusOnline : (cur <= 1 || cur >= tot ? tk.statusWarn : tk.accent));
        GuiDraw.drawRect(infoX, 9, 5, 5, ledCol);
        GuiDraw.drawBorderInsideXYWH(infoX, 9, 5, 5, tk.outline);

        String stateTag = isDisabled ? "LOCK"
            : (isPlaying ? "PLAY" : (cur <= 1 ? "START" : (cur >= tot ? "END" : "PAUSE")));
        String label = stateLabel.apply(stateTag);
        String readout = compact ? (cur + "/" + tot + " " + label) : ("F " + cur + " / " + tot + "  [" + label + "]");
        UiBehaviors.drawFittedSingleLine(
            readout,
            infoX + 8,
            6,
            Math.max(16, infoW - 8),
            12,
            isDisabled ? tk.textDisabled : tk.textPrimary,
            !tk.light,
            Alignment.CenterRight);
    }
}
