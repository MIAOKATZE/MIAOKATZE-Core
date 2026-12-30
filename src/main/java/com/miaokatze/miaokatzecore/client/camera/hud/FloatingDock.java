// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import com.miaokatze.miaokatzecore.api.camera.ViewportCoordinates;

/**
 * A movable HUD rectangle, independent of widgets, world input and rendering. The saved preference is
 * proportional to the available travel, so a right-docked panel stays right-docked across resizes.
 * Obstacle avoidance and folding never overwrite the user's preferred location.
 */
public final class FloatingDock {

    private static final int INSET = 6, SNAP = 12;
    private static final long SETTLE = 160_000_000L;
    private int screenW, screenH, width, height, x, y, toX, toY, fromX, fromY;
    private int grabX, grabY;
    private double preferredX = 1, preferredY = .46;
    private boolean dragging, moving;
    private long start;
    private ViewportCoordinates obstacle;

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public boolean contains(int px, int py) {
        return px >= x && px < x + width && py >= y && py < y + height;
    }

    public void layout(int canvasWidth, int canvasHeight, int w, int h, ViewportCoordinates avoid, long now) {
        if (canvasWidth <= 0 || canvasHeight <= 0 || w <= 0 || h <= 0) throw new IllegalArgumentException("dock size");
        boolean resize = canvasWidth != screenW || canvasHeight != screenH;
        boolean shape = w != width || h != height;
        if (resize || shape || avoid != obstacle) {
            screenW = canvasWidth;
            screenH = canvasHeight;
            width = w;
            height = h;
            obstacle = avoid;
            if (resize || shape) dragging = false;
            if (!dragging) settle(now, false);
        }
        if (moving) {
            double t = ease(now - start, SETTLE);
            x = (int) Math.round(fromX + (toX - fromX) * t);
            y = (int) Math.round(fromY + (toY - fromY) * t);
            if (t == 1) moving = false;
        }
    }

    /** Fast response with a soft stop. */
    public static double ease(long elapsed, long duration) {
        if (duration <= 0 || elapsed >= duration) return 1;
        double remaining = 1 - Math.max(0, elapsed) / (double) duration;
        return 1 - remaining * remaining * remaining;
    }

    public void begin(int px, int py) {
        if (!contains(px, py)) return;
        grabX = px - x;
        grabY = py - y;
        dragging = true;
        moving = false;
    }

    public void drag(int px, int py) {
        if (!dragging) return;
        x = clamp(px - grabX, screenW - width);
        y = clamp(py - grabY, screenH - height);
    }

    public void release(int px, int py, long now) {
        if (!dragging) return;
        drag(px, py);
        preferredX = fraction(x, screenW - width);
        preferredY = fraction(y, screenH - height);
        dragging = false;
        settle(now, true);
    }

    /** Abort without committing the partially dragged position. */
    public void cancel() {
        if (dragging) {
            dragging = false;
            settle(0, false);
        }
    }

    private void settle(long now, boolean animate) {
        toX = offset(preferredX, screenW - width);
        toY = offset(preferredY, screenH - height);
        if (obstacle != null) avoid();
        moving = animate && (x != toX || y != toY);
        if (moving) {
            fromX = x;
            fromY = y;
            start = now;
        } else {
            x = toX;
            y = toY;
        }
    }

    private void avoid() {
        int left = (int) Math.floor(obstacle.x()) - INSET - width;
        int top = (int) Math.floor(obstacle.y()) - INSET - height;
        int right = (int) Math.ceil(obstacle.x() + obstacle.width()) + INSET;
        int bottom = (int) Math.ceil(obstacle.y() + obstacle.height()) + INSET;
        if (toX <= left || toX >= right || toY <= top || toY >= bottom) return;
        // Choose the smallest legal displacement, preferring to keep the panel on its current side.
        int dx = Integer.MAX_VALUE, dy = Integer.MAX_VALUE;
        if (top >= 0) dy = top - toY;
        if (bottom <= screenH - height && bottom - toY < Math.abs(dy)) dy = bottom - toY;
        if (left >= 0) dx = left - toX;
        if (right <= screenW - width && right - toX < Math.abs(dx)) dx = right - toX;
        if (dy != Integer.MAX_VALUE && Math.abs(dy) <= Math.abs(dx)) toY += dy;
        else if (dx != Integer.MAX_VALUE) toX += dx;
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }

    private static double fraction(int value, int range) {
        if (value <= SNAP || range <= 0) return 0;
        if (range - value <= SNAP) return 1;
        return (value - INSET) / (double) (range - INSET * 2);
    }

    private static int offset(double fraction, int range) {
        if (range < 2 * INSET) return Math.max(0, range / 2);
        return INSET + (int) Math.round(fraction * (range - INSET * 2));
    }
}
