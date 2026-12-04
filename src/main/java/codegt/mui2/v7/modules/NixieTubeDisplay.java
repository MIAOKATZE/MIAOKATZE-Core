// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/** Layered cold-cathode tubes, separate punctuation lamps and a fitted unit. */
public final class NixieTubeDisplay extends Widget<NixieTubeDisplay> {

    private static final float CROSSFADE_MS = 280f;
    private static final int DOME_STEPS = 20;
    private static final int STANDARD_TUBES = 6;
    private static final int MIN_TUBE_WIDTH = 11;
    private static final int MAX_TUBE_WIDTH = 40;
    private static final int MIN_COARSE_TUBE_WIDTH = 32;
    private static final int RECESS = 0xFF0B1118;
    private static final int WARM_TEXT = 0xFFF4D7A4;
    private static final Pattern MEASUREMENT_UNIT = Pattern.compile(
        "(?:[fpnumckMGTµμ]?(?:V|A|W|J|Hz|Pa|L|Ω|g|m|s|t)(?:[²³])?|°[CF]|K|bar|min|h|rpm|EU|%)(?:/(?:s|t|min|h))?"
            + "|/(?:s|t|min|h)");

    private final UiSkin.Context skin;
    private Supplier<String> valueSupplier = () -> "54.0%";
    private Supplier<String> captionSupplier = () -> "";
    private int filamentColor = 0xFFFF6812;

    private String lastValue;
    private Reading reading;
    private char[] previousCharacters = new char[0];
    private long[] transitionStartMs = new long[0];

    public NixieTubeDisplay(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(144, 52);
    }

    public NixieTubeDisplay value(Supplier<String> supplier) {
        this.valueSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public NixieTubeDisplay caption(Supplier<String> supplier) {
        this.captionSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public NixieTubeDisplay filamentColor(int argb) {
        this.filamentColor = argb;
        return this;
    }

    /** Prepares a deterministic transition frame using the same time path as live changes. */
    public NixieTubeDisplay previewTransition(String fromText, long elapsedMs) {
        updateReading(
            displayValue(valueSupplier.get()),
            Reading.parse(displayValue(fromText)),
            V8MotionClock.nowMs() - Math.max(0L, elapsedMs),
            false);
        return this;
    }

    private void syncReading(String value) {
        if (!value.equals(lastValue)) {
            updateReading(value, reading, V8MotionClock.nowMs(), reading != null);
        }
    }

    private void updateReading(String value, Reading from, long now, boolean preserveUnchanged) {
        Reading next = Reading.parse(value);
        if (next != null) {
            int length = Math.max(STANDARD_TUBES, next.characters.length());
            char[] nextPrevious = new char[length];
            long[] nextStart = new long[length];
            for (int i = 0; i < length; i++) {
                char current = next.characterAt(i);
                char previous = from == null ? current : from.characterAt(i);
                // A removed character goes dark immediately with any associated punctuation.
                if (current == ' ') {
                    nextPrevious[i] = ' ';
                } else if (preserveUnchanged && previous == current && i < previousCharacters.length) {
                    nextPrevious[i] = previousCharacters[i];
                    nextStart[i] = transitionStartMs[i];
                } else {
                    nextPrevious[i] = previous;
                    nextStart[i] = now;
                }
            }
            previousCharacters = nextPrevious;
            transitionStartMs = nextStart;
        }
        reading = next;
        lastValue = value;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 1 || h < 1) return;
        if (w >= 12 && h >= 12) {
            PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, RECESS, filamentColor, false);
        } else {
            GuiDraw.drawRect(0, 0, w, h, RECESS);
        }

        String value = displayValue(valueSupplier.get());
        String caption = captionSupplier.get();
        boolean hasCaption = caption != null && !caption.isEmpty() && h >= 44 && w >= 24;
        int insetX = w >= 24 ? 6 : 2;
        int insetY = h >= 24 ? 5 : 2;
        int bodyW = w - 2 * insetX;
        int bodyH = h - 2 * insetY - (hasCaption ? 10 : 0);
        syncReading(value);
        int pitch = DisplayPixelSurface.pitch(w, h);
        if (reading == null || !drawTubes(reading, insetX, insetY, bodyW, bodyH, pitch)) {
            drawCompactValue(value, insetX, insetY, bodyW, bodyH);
        }

        if (hasCaption) {
            int cy = h - 13;
            GuiDraw.drawRect(5, cy - 1, w - 10, 1, 0xFF27343D);
            UiBehaviors.drawFittedSingleLine(caption, 6, cy, w - 12, 9, WARM_TEXT, false, Alignment.Center);
        }
    }

    private boolean drawTubes(Reading value, int x, int y, int w, int h, int pitch) {
        if (h < 21 || w < MIN_TUBE_WIDTH) return false;
        int gap = Math.max(h >= 38 ? 4 : 3, pitch * 2);
        int plateWidth = Math.max(8, 5 * pitch);
        int count = value.characters.length();
        if (count > w / MIN_TUBE_WIDTH || value.marks.size() > w / gap) return false;
        int[] markWidths = new int[count + 1];
        for (Mark mark : value.marks) {
            markWidths[mark.position] += mark.width(gap, plateWidth);
        }

        Rack rack = fitRack(x, y, w, h, Math.max(STANDARD_TUBES, count), gap, plateWidth, markWidths);
        if (rack == null && count < STANDARD_TUBES) {
            rack = fitRack(x, y, w, h, Math.max(1, count), gap, plateWidth, markWidths);
        }
        if (rack == null) return false;

        Rack layout = rack;
        int surfacePitch = layout.tubeWidth < MIN_COARSE_TUBE_WIDTH ? 1 : pitch;
        DisplayPixelSurface
            .draw(x, y, w, h, surfacePitch, () -> drawRack(value, layout, markWidths, gap, plateWidth, surfacePitch));
        return true;
    }

    private static Rack fitRack(int x, int y, int w, int h, int tubes, int gap, int plateWidth, int[] markWidths) {
        int leftApron = Math.max(plateWidth, markWidths[0]) + gap;
        int trailingMarks = widthAt(markWidths, tubes);
        int rightApron = Math.max(plateWidth + gap, Math.max(gap, trailingMarks) + 2);
        int intervals = (tubes - 1) * gap;
        for (int i = 1; i < markWidths.length && i < tubes; i++) {
            intervals += intervalWidth(markWidths[i], gap) - gap;
        }
        int rackWidth = w - leftApron - rightApron;
        int tubeWidth = Math.min(Math.min(MAX_TUBE_WIDTH, Math.round(h * .64f)), (rackWidth - intervals) / tubes);
        if (tubeWidth < MIN_TUBE_WIDTH) return null;

        int tubeHeight = Math.min(h, Math.round(tubeWidth * 2.22f));
        int rowWidth = tubes * tubeWidth + intervals;
        int left = x + leftApron + (rackWidth - rowWidth) / 2;
        int top = y + (h - tubeHeight) / 2;
        return new Rack(left, top, tubes, tubeWidth, tubeHeight, rowWidth);
    }

    private static int widthAt(int[] widths, int i) {
        return i < widths.length ? widths[i] : 0;
    }

    private static int intervalWidth(int width, int gap) {
        return width <= gap ? gap : width + 2;
    }

    private void drawRack(Reading value, Rack rack, int[] markWidths, int gap, int plateWidth, int pitch) {
        int baseY = rack.top + rack.tubeHeight;
        V7ModuleSkinAssets.Tokens tokens = V7ModuleSkinAssets.tokens(skin);
        int rim = V8MotionClock.mixArgb(0xFF777871, tokens.bevelLight, .40f);
        int socket = V8MotionClock.mixArgb(0xFF252724, tokens.bevelDark, .45f);
        int pin = V8MotionClock.mixArgb(0xFFC0AB91, tokens.bevelLight, .32f);

        GuiDraw.drawRect(rack.left - 1, baseY - 3, rack.rowWidth + 2, 4, 0xFF080B0F);
        GuiDraw.drawRect(rack.left, baseY - 2, rack.rowWidth, pitch, TubeCathodes.opacity(rim, .62f));
        GuiDraw.drawRect(rack.left + 1, baseY, rack.rowWidth - 2, 1, socket);

        drawRackLayer(value, rack, markWidths, gap, plateWidth, pitch, socket, rim, pin, false);
        drawRackLayer(value, rack, markWidths, gap, plateWidth, pitch, socket, rim, pin, true);
    }

    private void drawRackLayer(Reading value, Rack rack, int[] markWidths, int gap, int plateWidth, int pitch,
        int socket, int rim, int pin, boolean contents) {
        int nextMark = 0;
        int cursor = rack.left;
        for (int i = 0; i <= rack.tubes; i++) {
            int markWidth = widthAt(markWidths, i);
            int markX = cursor;
            if (i == 0) {
                markX -= gap + markWidth;
            } else if (i < rack.tubes) {
                int interval = intervalWidth(markWidth, gap);
                markX += (interval - markWidth) / 2;
                cursor += interval;
            }
            while (nextMark < value.marks.size() && value.marks.get(nextMark).position == i) {
                Mark mark = value.marks.get(nextMark++);
                int width = mark.width(gap, plateWidth);
                drawMark(mark, markX, rack.top, width, rack.tubeHeight, socket, rim, pin, pitch, contents);
                markX += width;
            }
            if (i == rack.tubes) break;
            char ch = value.characterAt(i);
            char previous = previousCharacters[i];
            float mix = !contents || previous == ch ? 1f
                : V8MotionClock.easeInOutSine(V8MotionClock.elapsedScaledMs(transitionStartMs[i]) / CROSSFADE_MS);
            drawTube(
                cursor,
                rack.top,
                rack.tubeWidth,
                rack.tubeHeight,
                ch,
                previous,
                mix,
                (1f - mix) * mix * 2f,
                socket,
                rim,
                pin,
                pitch,
                contents);
            cursor += rack.tubeWidth;
        }
    }

    private void drawMark(Mark mark, int x, int y, int w, int h, int socket, int rim, int pin, int pitch,
        boolean contents) {
        if (mark.grouping) {
            if (contents || mark.symbol == ' ') return;
            boolean apostrophe = mark.symbol == '\'' || mark.symbol == '\u2019';
            int top = apostrophe ? y + h / 4 : y + h - mountHeight(h) - 2 * pitch - 2;
            int center = x + (w - pitch) / 2;
            GuiDraw.drawRect(center, top, pitch, pitch, 0xFF917861);
            if (mark.symbol != '.') GuiDraw.drawRect(center - 1, top + pitch, pitch, pitch, 0xFF917861);
        } else if (TubeCathodes.isSeparator(mark.symbol)) {
            drawPunctuation(x, y, w, h, mark.symbol, socket, rim, pin, pitch, contents);
        } else {
            int plateHeight = Math.min(h - 2, 13 + 2 * pitch);
            int plateY = y + (h - plateHeight) / 2;
            if (contents) {
                TubeCathodes
                    .drawGlyph(mark.symbol, mark.symbol, 1f, x, plateY, w, plateHeight, filamentColor, 1f, 0f, pitch);
            } else {
                GuiDraw.drawRect(x, plateY, w, plateHeight, 0xFF151715);
                GuiDraw.drawBorderInsideXYWH(x, plateY, w, plateHeight, socket);
                GuiDraw.drawRect(x + 1, plateY, w - 2, pitch, TubeCathodes.opacity(rim, .62f));
            }
        }
    }

    private static void drawCompactValue(String value, int x, int y, int w, int h) {
        if (w < 5 || h < 5) return;
        ReadoutText.drawFaceText(value, x, y, w, h, WARM_TEXT, ReadoutText.Face.NIXIE, Alignment.Center);
    }

    private static String displayValue(String value) {
        return ReadoutText.of(value, "")
            .onFace();
    }

    private static final class Rack {

        private final int left;
        private final int top;
        private final int tubes;
        private final int tubeWidth;
        private final int tubeHeight;
        private final int rowWidth;

        private Rack(int left, int top, int tubes, int tubeWidth, int tubeHeight, int rowWidth) {
            this.left = left;
            this.top = top;
            this.tubes = tubes;
            this.tubeWidth = tubeWidth;
            this.tubeHeight = tubeHeight;
            this.rowWidth = rowWidth;
        }
    }

    private static final class Mark {

        private final int position;
        private final char symbol;
        private final boolean grouping;

        private Mark(int position, char symbol, boolean grouping) {
            this.position = position;
            this.symbol = symbol;
            this.grouping = grouping;
        }

        private int width(int gap, int plateWidth) {
            if (grouping && symbol == ' ') return gap + 1;
            return grouping || TubeCathodes.isSeparator(symbol) ? gap : plateWidth;
        }
    }

    private static final class Reading {

        private final String characters;
        private final List<Mark> marks;

        private Reading(String characters, List<Mark> marks) {
            this.characters = characters;
            this.marks = marks;
        }

        private char characterAt(int index) {
            return index < characters.length() ? characters.charAt(index) : ' ';
        }

        private static Reading parse(String value) {
            StringBuilder characters = new StringBuilder();
            List<Mark> marks = new ArrayList<>();
            int i = 0;
            while (i < value.length()) {
                char ch = value.charAt(i);
                if (startsNumber(value, i)) {
                    int end = numberEnd(value, i);
                    // Sentence punctuation after a numeric token is a character on its own tube.
                    while (end > i && !TubeCathodes.isDigit(value.charAt(end - 1))) end--;
                    if (end > i && endsNumber(value, end) && appendNumber(value, i, end, characters, marks)) {
                        i = end;
                        continue;
                    }
                }
                if (isSpace(ch)) {
                    marks.add(new Mark(characters.length(), ' ', true));
                } else {
                    characters.append(ch);
                }
                i++;
            }
            return new Reading(characters.toString(), marks);
        }

        private static boolean startsNumber(String value, int index) {
            char ch = value.charAt(index);
            if (!TubeCathodes.isDigit(ch) && ch != '.' && ch != ',') return false;
            if (index == 0) return true;
            char previous = value.charAt(index - 1);
            return !isWordPart(previous) && !TubeCathodes.isSeparator(previous);
        }

        private static int numberEnd(String value, int start) {
            int end = start + 1;
            while (end < value.length()
                && (TubeCathodes.isDigit(value.charAt(end)) || TubeCathodes.isSeparator(value.charAt(end))
                    || isGroupingSpace(value, start, end)))
                end++;
            return end;
        }

        private static boolean endsNumber(String value, int end) {
            if (end == value.length() || !isWordPart(value.charAt(end))) return true;
            int suffixEnd = end + 1;
            while (suffixEnd < value.length() && isWordPart(value.charAt(suffixEnd))) suffixEnd++;
            String suffix = value.substring(end, suffixEnd);
            return (suffix.length() == 1 && "kKMGTPEµμ".indexOf(suffix.charAt(0)) >= 0)
                || MEASUREMENT_UNIT.matcher(suffix)
                    .matches();
        }

        private static boolean isWordPart(char ch) {
            return Character.isLetterOrDigit(ch) || ch == '_';
        }

        private static boolean appendNumber(String value, int start, int end, StringBuilder digits, List<Mark> marks) {
            int count = 0;
            int dots = 0;
            int commas = 0;
            int lastDot = -1;
            int lastComma = -1;
            boolean spacedGrouping = false;
            for (int i = start; i < end; i++) {
                char ch = value.charAt(i);
                if (TubeCathodes.isDigit(ch)) count++;
                else if (ch == '.') {
                    lastDot = i;
                    dots++;
                } else if (ch == ',') {
                    lastComma = i;
                    commas++;
                } else if (ch != ':') {
                    spacedGrouping = true;
                }
            }
            if (count == 0) return false;

            // A lone dot is the usual radix mark. A comma may be a radix mark or a three-digit grouping.
            int radix = -1;
            if (dots > 0 && commas > 0) {
                boolean decimalDot = lastDot > lastComma;
                radix = decimalDot ? lastDot : lastComma;
                if ((decimalDot ? dots : commas) != 1 || !hasGroupsOfThree(value, start, radix, decimalDot ? ',' : '.'))
                    return false;
            } else if (dots == 1) {
                radix = lastDot;
            } else if (dots > 1 && !hasGroupsOfThree(value, start, end, '.')) {
                return false;
            } else if (commas > 0 && !hasGroupsOfThree(value, start, end, ',')) {
                if (commas > 1) return false;
                radix = lastComma;
            }
            if (radix >= 0 && (radix + 1 >= end || !TubeCathodes.isDigit(value.charAt(radix + 1)))) return false;
            if (spacedGrouping && !hasGroupsOfThree(value, start, radix < 0 ? end : radix, ' ')) return false;

            for (int i = start; i < end; i++) {
                char ch = value.charAt(i);
                if (TubeCathodes.isDigit(ch)) {
                    digits.append(ch);
                } else {
                    marks.add(new Mark(digits.length(), isSpace(ch) ? ' ' : ch, ch != ':' && i != radix));
                }
            }
            return true;
        }

        private static boolean isSpace(char ch) {
            return Character.isWhitespace(ch) || Character.isSpaceChar(ch);
        }

        private static boolean isGroupingSpace(String value, int start, int index) {
            char ch = value.charAt(index);
            return (Character.isSpaceChar(ch) || ch == '\'' || ch == '\u2019') && index > start
                && index + 1 < value.length()
                && TubeCathodes.isDigit(value.charAt(index - 1))
                && TubeCathodes.isDigit(value.charAt(index + 1));
        }

        private static boolean hasGroupsOfThree(String value, int start, int end, char separator) {
            int group = 0;
            boolean first = true;
            for (int i = start; i < end; i++) {
                char ch = value.charAt(i);
                if (TubeCathodes.isDigit(ch)) {
                    group++;
                } else if ((ch == separator || (separator == ' ' && isGroupingSpace(value, start, i)))
                    && (first ? group >= 1 && group <= 3 : group == 3)) {
                        first = false;
                        group = 0;
                    } else {
                        return false;
                    }
            }
            return !first && group == 3;
        }
    }

    private void drawTube(int x, int y, int w, int h, char current, char previous, float mix, float flare, int socket,
        int rim, int pin, int pitch, boolean contents) {
        int pip = w >= 17 ? 3 : 1;
        int mount = mountHeight(h);
        int glassY = y + pip;
        int glassH = h - pip - mount;
        if (!contents) {
            int mid = x + w / 2;
            GuiDraw.drawRect(mid - 1, y, 2, pip + 1, 0xFF565A54);
            GuiDraw.drawRect(mid - 1, y, 1, pip, 0xFFC4C5B6);
            drawMount(x, glassY + glassH, w, mount, socket, rim, pin);
        }
        float dome = domeHeight(w, glassH);
        TubeCathodes.begin();
        try {
            if (contents) {
                float cathodeTop = glassY + dome * .8f + .8f;
                float cathodeBottom = glassY + glassH - Math.max(2f, glassH * .085f);
                TubeCathodes.drawStack(
                    current,
                    previous,
                    mix,
                    x + w * .16f,
                    cathodeTop,
                    w * .68f,
                    cathodeBottom - cathodeTop,
                    filamentColor,
                    flare,
                    pitch);
                drawGlassFront(x, glassY, w, glassH, dome);
            } else {
                drawGlassBack(x, glassY, w, glassH, dome);
                drawElectrodeLeads(x, glassY + dome, w, glassY + glassH);
            }
        } finally {
            TubeCathodes.end();
        }
    }

    private void drawPunctuation(int x, int y, int w, int h, char ch, int socket, int rim, int pin, int pitch,
        boolean contents) {
        int mount = mountHeight(h);
        int glassH = Math.max(5, Math.round(h * (ch == ':' ? .49f : .24f)));
        int glassY = y + h - mount - glassH;
        TubeCathodes.begin();
        try {
            if (contents) {
                float radius = pitch > 1 ? 1.60f : Math.min(1.65f, w * .30f);
                float bottomInset = Math.min(3.4f, glassH * .34f);
                if (ch == ',') bottomInset = Math.max(bottomInset, radius * 1.75f);
                TubeCathodes.drawSeparator(
                    ch,
                    x + w * .5f,
                    glassY + glassH * .31f,
                    glassY + glassH - bottomInset,
                    radius,
                    filamentColor,
                    1f,
                    pitch);
            } else {
                drawGlassBack(x, glassY, w, glassH, domeHeight(w, glassH));
            }
        } finally {
            TubeCathodes.end();
        }
        if (!contents) drawMount(x, glassY + glassH, w, mount, socket, rim, pin);
    }

    private static int mountHeight(int h) {
        return Math.max(5, h / 8 + 2);
    }

    private static void drawMount(int x, int y, int w, int h, int socket, int rim, int pin) {
        int pinH = h >= 9 ? 3 : 2;
        int baseH = h - pinH;
        GuiDraw.drawRect(x, y, w, baseH, socket);
        GuiDraw.drawRect(x + 1, y, w - 2, 1, rim);
        GuiDraw.drawRect(x + 1, y + 1, Math.max(1, w / 5), 1, TubeCathodes.opacity(rim, .49f));
        GuiDraw.drawRect(x, y + baseH - 1, w, 1, 0xFF111519);

        int pins = w >= 21 ? 3 : (w >= 10 ? 2 : 1);
        for (int i = 1; i <= pins; i++) {
            GuiDraw.drawRect(x + w * i / (pins + 1), y + baseH, 1, pinH, pin);
        }
    }

    private static float domeHeight(float w, float h) {
        return Math.min(w * .43f, h * .37f);
    }

    private static void drawGlassBack(float x, float y, float w, float h, float dome) {
        float[] wall = domeContour(x + .48f, y + .42f, w - .96f, h - .42f, dome);
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int i = 1; i <= DOME_STEPS + 1; i++) {
            float px = wall[i * 2];
            float py = wall[i * 2 + 1];
            float fraction = (px - x) / w;
            int color;
            if (fraction < .18f) color = V8MotionClock.mixArgb(0xE0333632, 0xCA303531, fraction / .18f);
            else if (fraction < .59f) color = V8MotionClock.mixArgb(0xCA303531, 0xDE14191A, (fraction - .18f) / .41f);
            else color = V8MotionClock.mixArgb(0xDE14191A, 0xEE363931, (fraction - .59f) / .41f);
            TubeCathodes.color(color);
            GL11.glVertex2f(px, py);
            TubeCathodes.color(V8MotionClock.mixArgb(color, 0xEE111415, .36f));
            GL11.glVertex2f(px, y + h);
        }
        GL11.glEnd();
        TubeCathodes.stroke(wall, 0f, 0f, 1f, 1f, .26f, .38f, 0xA27F8078);

        float inset = Math.max(.9f, w * .055f);
        float[] inside = domeContour(x + inset, y + inset, w - 2f * inset, h - inset, dome - .55f);
        TubeCathodes.stroke(inside, 0f, 0f, 1f, 1f, .19f, .35f, 0x8456534D);
    }

    private static float[] domeContour(float x, float y, float w, float h, float dome) {
        float[] path = new float[(DOME_STEPS + 3) * 2];
        path[0] = x;
        path[1] = y + h;
        for (int i = 0; i <= DOME_STEPS; i++) {
            double angle = Math.PI * (1.0 - i / (double) DOME_STEPS);
            path[2 + i * 2] = x + w * (.5f + .5f * (float) Math.cos(angle));
            path[3 + i * 2] = y + dome * (1f - (float) Math.sin(angle));
        }
        path[path.length - 2] = x + w;
        path[path.length - 1] = y + h;
        return path;
    }

    private static void drawElectrodeLeads(float x, float upper, float w, float lower) {
        float[] left = { x + w * .18f, upper + 2f, x + w * .18f, lower - 1f };
        float[] right = { x + w * .83f, upper + 3f, x + w * .83f, lower - 1f };
        TubeCathodes.stroke(left, 0f, 0f, 1f, 1f, .23f, .25f, 0x76646053);
        TubeCathodes.stroke(right, 0f, 0f, 1f, 1f, .25f, .26f, 0x705D5D50);
    }

    private static void drawGlassFront(float x, float y, float w, float h, float dome) {
        float[] highlight = new float[18];
        highlight[0] = x + w * .126f;
        highlight[1] = y + dome + (h - dome) * .58f;
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * (1.0 - i * .057);
            highlight[2 + i * 2] = x + w * (.5f + .374f * (float) Math.cos(angle));
            highlight[3 + i * 2] = y + .8f + dome * (1f - (float) Math.sin(angle));
        }
        float glassFeather = Math.max(.40f, w * .017f);
        TubeCathodes.stroke(highlight, 0f, 0f, 1f, 1f, .25f, glassFeather, 0x9EDFDAD0);

        float side = x + w * .896f;
        float[] right = { side - w * .065f, y + dome * .63f, side, y + dome, side, y + h * .88f };
        TubeCathodes.stroke(right, 0f, 0f, 1f, 1f, .23f, glassFeather, 0x6D7B8178);
    }
}
