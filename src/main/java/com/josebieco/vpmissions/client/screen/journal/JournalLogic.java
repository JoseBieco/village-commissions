package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.core.model.Rank;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

/** Pure journal arithmetic and formatting (no Minecraft classes; JUnit-tested). 1 game day = 24000 ticks. */
public final class JournalLogic {
    public static final long TICKS_PER_DAY = 24000L;
    public static final long TICKS_PER_HOUR = 1000L;

    private JournalLogic() {}

    /** Game time left before a deadline, in whole game days and hours. */
    public record Remaining(long days, long hours) {
        public boolean lessThanADay() {
            return days == 0;
        }
    }

    /** {@code (deadline - now)} ticks, never negative: days = /24000, hours = (%24000)/1000. */
    public static Remaining remaining(long deadlineGameTime, long nowGameTime) {
        long ticks = Math.max(0L, deadlineGameTime - nowGameTime);
        return new Remaining(ticks / TICKS_PER_DAY, ticks % TICKS_PER_DAY / TICKS_PER_HOUR);
    }

    /** "Day N" of a game time: {@code gameTime / 24000 + 1}. */
    public static long gameDay(long gameTime) {
        return Math.max(0L, gameTime) / TICKS_PER_DAY + 1;
    }

    /** Progress from the current rank's minimum to the next rank's, 0..1; 1 at the last rank. */
    public static float rankProgress(int points) {
        Rank rank = Rank.forPoints(points);
        Rank next = rank.next();
        if (next == null) return 1.0F;
        float f = (float) (points - rank.minPoints()) / (next.minPoints() - rank.minPoints());
        return Math.clamp(f, 0.0F, 1.0F);
    }

    /** Filled width of a bar of {@code width} pixels (the vanilla XP bar multiplies by width + 1), at most width. */
    public static int barPixels(float fraction, int width) {
        return Math.min(width, (int) (Math.clamp(fraction, 0.0F, 1.0F) * (width + 1)));
    }

    /**
     * Real date and time in the given locale (medium date, short time). Narrow / no-break spaces some locales use
     * are replaced with plain spaces so the game font draws them.
     */
    public static String formatDate(long epochMillis, Locale locale, ZoneId zone) {
        String s = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
                .format(Instant.ofEpochMilli(epochMillis).atZone(zone));
        return s.replace('\u202f', ' ').replace('\u00a0', ' ');
    }
}
