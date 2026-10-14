package com.josebieco.vpmissions.client.hud;

/**
 * Where the mission HUD panel goes on screen (spec §8.1, focus 5). Pure Java: no Minecraft imports. All values are
 * GUI pixels; the result is always clamped to the visible area, so a position saved on a big window or a small GUI
 * scale stays on screen after the window shrinks or the scale grows.
 */
public final class HudLayout {
    private HudLayout() {}

    /**
     * The panel rectangle for an anchor plus offset, clamped to {@code [0, screenW-panelW] × [0, screenH-panelH]}
     * (to 0 when the panel is larger than the screen).
     */
    public static Rect place(HudAnchor a, int offX, int offY, int panelW, int panelH, int screenW, int screenH) {
        long x = (long) base(column(a), panelW, screenW) + offX;
        long y = (long) base(row(a), panelH, screenH) + offY;
        return new Rect(clamp(x, screenW - panelW), clamp(y, screenH - panelH), panelW, panelH);
    }

    /** The anchor whose screen third (horizontally and vertically) contains the panel's centre. */
    public static HudAnchor nearestAnchor(int panelX, int panelY, int panelW, int panelH, int screenW, int screenH) {
        int col = third((long) panelX * 2 + panelW, screenW);
        int row = third((long) panelY * 2 + panelH, screenH);
        return HudAnchor.values()[row * 3 + col];
    }

    /** An offset from an anchor's offset-0 position, in GUI pixels. */
    public record Offset(int x, int y) {}

    /**
     * The offset that makes {@link #place} put the panel where it was dropped: the (visible-clamped) top-left
     * {@code (x, y)} minus the anchor's offset-0 position, so {@code place(a, offset…)} reproduces the dropped spot.
     */
    public static Offset offsetFor(HudAnchor a, int x, int y, int panelW, int panelH, int screenW, int screenH) {
        int cx = clamp(x, screenW - panelW);
        int cy = clamp(y, screenH - panelH);
        return new Offset(cx - base(column(a), panelW, screenW), cy - base(row(a), panelH, screenH));
    }

    /** 0 = left/top, 1 = centre, 2 = right/bottom (HudAnchor is declared row by row). */
    private static int column(HudAnchor a) {
        return a.ordinal() % 3;
    }

    private static int row(HudAnchor a) {
        return a.ordinal() / 3;
    }

    private static int base(int slot, int panel, int screen) {
        return switch (slot) {
            case 0 -> 0;
            case 1 -> (screen - panel) / 2;
            default -> screen - panel;
        };
    }

    /** Third of the screen containing {@code doubledCentre / 2}. */
    private static int third(long doubledCentre, int screen) {
        if (doubledCentre * 3 < 2L * screen) return 0;
        if (doubledCentre * 3 > 4L * screen) return 2;
        return 1;
    }

    private static int clamp(long v, int max) {
        return (int) Math.max(0, Math.min(v, Math.max(0, max)));
    }
}
