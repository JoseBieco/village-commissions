package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.client.TargetDisplay;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.state.MissionStats;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Statistics (R18: synced with the rank in SyncRank): rank, a bar to the next rank drawn with the vanilla XP bar
 * sprites, totals by status, completed missions by objective type and bosses defeated.
 */
public final class StatsTab extends JournalTab {
    private static final Identifier BAR_BACKGROUND = Identifier.withDefaultNamespace("hud/experience_bar_background");
    private static final Identifier BAR_PROGRESS = Identifier.withDefaultNamespace("hud/experience_bar_progress");
    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;
    /** The vanilla XP level number color. */
    private static final int XP_TEXT_COLOR = 0xFF80FF20;
    private static final MissionStatus[] CLOSED = {MissionStatus.COMPLETED, MissionStatus.CANCELLED, MissionStatus.EXPIRED};

    public StatsTab(ClientMissionCache cache) {
        super(cache);
    }

    @Override
    public Component title() {
        return Component.translatable("vpmissions.journal.tab.stats");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.EXPERIENCE_BOTTLE);
    }

    @Override
    public int extractContent(GuiGraphicsExtractor g, int x, int y, int width, int mouseX, int mouseY) {
        int top = y;
        int points = cache.rankPoints();
        Rank rank = Rank.forPoints(points);
        Rank next = rank.next();
        line(g, Component.translatable("vpmissions.journal.rank", TargetDisplay.rankName(rank).copy().withStyle(ChatFormatting.GOLD)),
                x, y, width, TEXT_COLOR);
        y += LINE + 3;

        int barX = x + (width - BAR_WIDTH) / 2;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_BACKGROUND, barX, y, BAR_WIDTH, BAR_HEIGHT);
        int filled = JournalLogic.barPixels(JournalLogic.rankProgress(points), BAR_WIDTH);
        if (filled > 0) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_PROGRESS, BAR_WIDTH, BAR_HEIGHT, 0, 0, barX, y, filled, BAR_HEIGHT);
        }
        y += BAR_HEIGHT + 3;
        Component progress = next == null ? Component.translatable("vpmissions.journal.max_rank", points)
                : Component.translatable("vpmissions.journal.rank_progress", points, next.minPoints(), TargetDisplay.rankName(next));
        g.centeredText(font(), progress, x + width / 2, y, XP_TEXT_COLOR);
        y += LINE + 6;

        MissionStats stats = cache.stats();
        y = heading(g, "vpmissions.journal.by_status", x, y, width);
        for (MissionStatus s : CLOSED) {
            line(g, Component.translatable("vpmissions.journal.count", Component.translatable(statusKey(s)), stats.byStatus(s)),
                    x + 4, y, width - 4, TEXT_COLOR);
            y += LINE;
        }
        y += 4;

        y = heading(g, "vpmissions.journal.by_kind", x, y, width);
        int column = (width - 4) / 2;
        ObjectiveKind[] kinds = ObjectiveKind.values();
        for (int i = 0; i < kinds.length; i++) {
            Component label = Component.translatable("vpmissions.kind." + kinds[i].id());
            line(g, Component.translatable("vpmissions.journal.count", label, stats.completedByKind(kinds[i])),
                    x + 4 + (i % 2) * column, y + (i / 2) * LINE, column - 4, TEXT_COLOR);
        }
        y += (kinds.length + 1) / 2 * LINE + 4;

        y = heading(g, "vpmissions.journal.bosses", x, y, width);
        if (stats.bossesKilled().isEmpty()) {
            line(g, Component.translatable("vpmissions.journal.none"), x + 4, y, width - 4, SECONDARY_COLOR);
            y += LINE;
        }
        for (Map.Entry<String, Integer> boss : stats.bossesKilled().entrySet()) {
            Component name = TargetDisplay.targetName(new ObjectiveSpec(ObjectiveKind.KILL_BOSS, boss.getKey(), 1));
            line(g, Component.translatable("vpmissions.journal.count", name, boss.getValue()), x + 4, y, width - 4, TEXT_COLOR);
            y += LINE;
        }
        return y - top;
    }

    private int heading(GuiGraphicsExtractor g, String key, int x, int y, int width) {
        line(g, Component.translatable(key).withStyle(ChatFormatting.YELLOW), x, y, width, TEXT_COLOR);
        return y + LINE + 1;
    }

    private static String statusKey(MissionStatus s) {
        return "vpmissions.journal.stat." + s.name().toLowerCase(Locale.ROOT);
    }
}
