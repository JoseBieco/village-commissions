package com.josebieco.vpmissions.client.hud;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.client.TargetDisplay;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.mc.config.VpmClientConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;

/**
 * Scoreboard-sidebar-style list of the active missions (spec §8.1), drawn by a HUD layer just below the scoreboard.
 * Row = target icon (16 px; 8 px in compact mode) + description + {@code progress/total} (compact: icon + counter).
 * White = active, green = ready, yellow = less than one game day (24000 ticks of the client's level gameTime) left.
 * At most {@code hudMaxLines} rows, then a {@code +N} row. Hidden when disabled, with F1, the debug screen or any
 * screen open. Position from {@link HudLayout} (always on screen).
 */
public final class MissionHudOverlay {
    public static final Identifier LAYER = Identifier.fromNamespaceAndPath(VpMissions.MODID, "missions_hud");

    private static final long ONE_DAY_TICKS = 24000L;
    private static final int PAD = 2;              // like the scoreboard's left-2 / right+2 margins
    private static final int GAP = 2;              // icon ↔ text, text ↔ counter
    private static final int MAX_TEXT_WIDTH = 140; // longer descriptions are cut with "..."

    private MissionHudOverlay() {}

    /** Registers the layer (client only, from the mod constructor). */
    public static void register() {
        AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw().addBelow(
                ForgeLayeredDraw.POST_SLEEP_STACK, LAYER, ForgeLayeredDraw.SCOREBOARD, MissionHudOverlay::extract));
    }

    private static void extract(GuiGraphicsExtractor g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (!VpmClientConfig.HUD_ENABLED.get() || mc.level == null || mc.player == null) return;
        if (mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible() || mc.gui.screen() != null) return;
        List<MissionInstance> active = ClientMissionCache.get().active();
        if (active.isEmpty()) return;

        Panel panel = layout(mc.font, active, mc.level.getGameTime(), VpmClientConfig.HUD_COMPACT.get(),
                VpmClientConfig.HUD_SHOW_TITLE.get(), VpmClientConfig.HUD_MAX_LINES.get());
        Rect r = HudLayout.place(VpmClientConfig.HUD_ANCHOR.get(), VpmClientConfig.HUD_OFFSET_X.get(),
                VpmClientConfig.HUD_OFFSET_Y.get(), panel.w(), panel.h(), g.guiWidth(), g.guiHeight());
        g.nextStratum(); // like the scoreboard sidebar: above the layers drawn before
        draw(g, mc, panel, r.x(), r.y());
    }

    /** Measures the panel for these missions (shared with the HUD edit screen's preview). */
    static Panel layout(Font font, List<MissionInstance> active, long now, boolean compact, boolean showTitle,
                        int maxLines) {
        int shown = Math.min(active.size(), maxLines);
        int hidden = active.size() - shown;
        int iconSize = compact ? 8 : 16;
        int rowH = compact ? font.lineHeight : 18;
        List<Row> rows = new ArrayList<>(shown);
        int contentW = 0;
        for (int i = 0; i < shown; i++) {
            MissionInstance m = active.get(i);
            ChatFormatting color = color(m, now);
            Component counter = Component.literal(m.getProgress() + "/" + m.getObjective().count()).withStyle(color);
            FormattedCharSequence text = compact ? null
                    : cut(font, TargetDisplay.description(m.getObjective()).copy().withStyle(color));
            int w = iconSize + GAP + (text == null ? 0 : font.width(text) + GAP * 2) + font.width(counter);
            contentW = Math.max(contentW, w);
            rows.add(new Row(TargetDisplay.icon(m.getObjective()), text, counter));
        }
        Component title = Component.translatable("vpmissions.hud.title");
        Component more = Component.literal("+" + hidden);
        if (showTitle) contentW = Math.max(contentW, font.width(title));
        if (hidden > 0) contentW = Math.max(contentW, font.width(more));

        int titleH = showTitle ? font.lineHeight + 1 : 0;
        int panelW = contentW + PAD * 2;
        int panelH = titleH + shown * rowH + (hidden > 0 ? font.lineHeight : 0) + PAD;
        return new Panel(rows, showTitle ? title : null, hidden > 0 ? more : null, compact, iconSize, rowH, titleH,
                panelW, panelH);
    }

    /** Draws a measured panel with its top-left corner at (x, y). */
    static void draw(GuiGraphicsExtractor g, Minecraft mc, Panel p, int x, int y) {
        Font font = mc.font;
        int right = x + p.w(), bottom = y + p.h();
        int rowY = y;
        if (p.title() != null) {
            g.fill(x, rowY, right, rowY + p.titleH(), mc.options.getBackgroundColor(0.4F));
            g.text(font, p.title(), x + (p.w() - font.width(p.title())) / 2, rowY + 1, -1, false);
            rowY += p.titleH();
        }
        g.fill(x, rowY, right, bottom, mc.options.getBackgroundColor(0.3F));
        rowY += PAD / 2;
        int textDy = (p.rowH() - font.lineHeight) / 2 + 1;
        for (Row row : p.rows()) {
            if (p.compact()) {
                g.pose().pushMatrix();
                g.pose().translate(x + PAD, rowY);
                g.pose().scale(0.5F, 0.5F);
                g.fakeItem(row.icon(), 0, 0);
                g.pose().popMatrix();
            } else {
                g.fakeItem(row.icon(), x + PAD, rowY + 1);
            }
            int tx = x + PAD + p.iconSize() + GAP;
            if (row.text() != null) g.text(font, row.text(), tx, rowY + textDy, -1, false);
            g.text(font, row.counter(), right - PAD - font.width(row.counter()), rowY + textDy, -1, false);
            rowY += p.rowH();
        }
        if (p.more() != null) g.text(font, p.more(), x + PAD, rowY, -1, false);
    }

    /** A measured panel: title / "+N" are null when not shown. */
    record Panel(List<Row> rows, Component title, Component more, boolean compact, int iconSize, int rowH,
                 int titleH, int w, int h) {}

    /** {@code text} is null in compact mode; text and counter carry the row colour in their style. */
    record Row(ItemStack icon, FormattedCharSequence text, Component counter) {}

    /** Ready wins over the deadline warning (a ready mission only needs turning in). */
    private static ChatFormatting color(MissionInstance m, long now) {
        if (m.getStatus() == MissionStatus.READY_TO_TURN_IN) return ChatFormatting.GREEN;
        Long deadline = m.getDeadlineGameTime();
        if (deadline != null && deadline - now < ONE_DAY_TICKS) return ChatFormatting.YELLOW;
        return ChatFormatting.WHITE;
    }

    /** The text in one line of at most MAX_TEXT_WIDTH pixels, ending with "..." when cut. */
    private static FormattedCharSequence cut(Font font, Component text) {
        if (font.width(text) <= MAX_TEXT_WIDTH) return text.getVisualOrderText();
        FormattedText ellipsis = CommonComponents.ELLIPSIS;
        FormattedText head = font.substrByWidth(text, MAX_TEXT_WIDTH - font.width(ellipsis));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, ellipsis));
    }
}
