package com.josebieco.vpmissions.client.hud;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Focus 5: the HUD never leaves the screen, whatever the GUI scale / window size. */
class HudLayoutTest {
    private static void assertInside(Rect r, int screenW, int screenH) {
        assertTrue(r.x() >= 0 && r.y() >= 0, "panel starts off-screen: " + r);
        assertTrue(r.x() + r.w() <= screenW && r.y() + r.h() <= screenH, "panel ends off-screen: " + r);
    }

    @Test void placeClampsInsideScreen() {
        for (HudAnchor a : HudAnchor.values()) {
            assertInside(HudLayout.place(a, 100_000, 100_000, 120, 60, 480, 270), 480, 270);
            assertInside(HudLayout.place(a, -100_000, -100_000, 120, 60, 480, 270), 480, 270);
            assertInside(HudLayout.place(a, Integer.MAX_VALUE, Integer.MIN_VALUE, 120, 60, 480, 270), 480, 270);
        }
        Rect r = HudLayout.place(HudAnchor.TOP_LEFT, 100_000, -100_000, 120, 60, 480, 270);
        assertEquals(new Rect(480 - 120, 0, 120, 60), r);
    }

    @Test void placeRespectsAnchor() {
        Rect topRight = HudLayout.place(HudAnchor.TOP_RIGHT, 0, 0, 100, 40, 480, 270);
        assertEquals(480 - 100, topRight.x());
        assertEquals(0, topRight.y());
        assertEquals(new Rect(0, 0, 100, 40), HudLayout.place(HudAnchor.TOP_LEFT, 0, 0, 100, 40, 480, 270));
        assertEquals(new Rect(190, 115, 100, 40), HudLayout.place(HudAnchor.CENTER, 0, 0, 100, 40, 480, 270));
        assertEquals(new Rect(380, 230, 100, 40), HudLayout.place(HudAnchor.BOTTOM_RIGHT, 0, 0, 100, 40, 480, 270));
        assertEquals(new Rect(0 + 5, 230 - 7, 100, 40), HudLayout.place(HudAnchor.BOTTOM_LEFT, 5, -7, 100, 40, 480, 270));
    }

    @Test void nearestAnchorPicksCorner() {
        int sw = 480, sh = 270, w = 100, h = 40;
        assertEquals(HudAnchor.TOP_LEFT, HudLayout.nearestAnchor(2, 3, w, h, sw, sh));
        assertEquals(HudAnchor.TOP_RIGHT, HudLayout.nearestAnchor(sw - w - 1, 0, w, h, sw, sh));
        assertEquals(HudAnchor.BOTTOM_LEFT, HudLayout.nearestAnchor(0, sh - h, w, h, sw, sh));
        assertEquals(HudAnchor.BOTTOM_RIGHT, HudLayout.nearestAnchor(sw - w, sh - h - 4, w, h, sw, sh));
        assertEquals(HudAnchor.CENTER, HudLayout.nearestAnchor((sw - w) / 2, (sh - h) / 2, w, h, sw, sh));
        assertEquals(HudAnchor.MIDDLE_RIGHT, HudLayout.nearestAnchor(sw - w, (sh - h) / 2, w, h, sw, sh));
        assertEquals(HudAnchor.TOP_CENTER, HudLayout.nearestAnchor((sw - w) / 2, 10, w, h, sw, sh));
        // round trip: the panel placed at any anchor reports that anchor back
        for (HudAnchor a : HudAnchor.values()) {
            Rect r = HudLayout.place(a, 0, 0, w, h, sw, sh);
            assertEquals(a, HudLayout.nearestAnchor(r.x(), r.y(), w, h, sw, sh));
        }
    }

    @Test void shrinkingScreenKeepsPanelVisible() {
        int w = 150, h = 100;
        for (HudAnchor a : HudAnchor.values()) {
            // a position chosen on a big window (offset pushes towards the far side) stays visible on a small one
            int offX = 900, offY = 500;
            assertInside(HudLayout.place(a, offX, offY, w, h, 1920, 1080), 1920, 1080);
            assertInside(HudLayout.place(a, offX, offY, w, h, 320, 240), 320, 240);
            assertInside(HudLayout.place(a, -offX, -offY, w, h, 1920, 1080), 1920, 1080);
            assertInside(HudLayout.place(a, -offX, -offY, w, h, 320, 240), 320, 240);
        }
        // panel larger than the screen: pinned to the top-left corner instead of a negative position
        Rect huge = HudLayout.place(HudAnchor.BOTTOM_RIGHT, 0, 0, 400, 300, 320, 240);
        assertEquals(0, huge.x());
        assertEquals(0, huge.y());
    }

    @Test void offsetForReproducesDroppedPosition() {
        int sw = 480, sh = 270, w = 100, h = 40;
        for (int x = -20; x <= sw + 20; x += 37) {
            for (int y = -20; y <= sh + 20; y += 29) {
                HudAnchor a = HudLayout.nearestAnchor(x, y, w, h, sw, sh);
                HudLayout.Offset o = HudLayout.offsetFor(a, x, y, w, h, sw, sh);
                Rect r = HudLayout.place(a, o.x(), o.y(), w, h, sw, sh);
                assertEquals(Math.max(0, Math.min(x, sw - w)), r.x(), "x for drop " + x + "," + y);
                assertEquals(Math.max(0, Math.min(y, sh - h)), r.y(), "y for drop " + x + "," + y);
            }
        }
    }

    @Test void offsetForIsRelativeToAnchor() {
        assertEquals(new HudLayout.Offset(0, 0), HudLayout.offsetFor(HudAnchor.TOP_RIGHT, 380, 0, 100, 40, 480, 270));
        assertEquals(new HudLayout.Offset(-15, 6), HudLayout.offsetFor(HudAnchor.TOP_RIGHT, 365, 6, 100, 40, 480, 270));
        assertEquals(new HudLayout.Offset(8, -10), HudLayout.offsetFor(HudAnchor.BOTTOM_LEFT, 8, 220, 100, 40, 480, 270));
        assertEquals(new HudLayout.Offset(0, 0), HudLayout.offsetFor(HudAnchor.TOP_LEFT, -50, -9, 100, 40, 480, 270));
    }
}
