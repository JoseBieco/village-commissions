package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.client.TargetDisplay;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.CancelMission;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Active missions from the {@link ClientMissionCache}: progress, game time left, issuer and origin, and a Cancel
 * button that asks for confirmation (vanilla {@link ConfirmScreen}) and then sends {@link CancelMission}; the list
 * changes when the server's sync arrives.
 */
public final class ActiveTab extends JournalTab {
    private static final int ROW_HEIGHT = 18 + 4 * LINE + 6;
    private static final int CANCEL_WIDTH = 50;
    private static final int CANCEL_HEIGHT = 14;

    private final Screen journal;
    /** Cancel buttons as drawn in the last frame (screen coordinates). */
    private final List<CancelHit> hits = new ArrayList<>();

    private record CancelHit(int x, int y, MissionInstance mission) {}

    public ActiveTab(ClientMissionCache cache, Screen journal) {
        super(cache);
        this.journal = journal;
    }

    @Override
    public Component title() {
        return Component.translatable("vpmissions.journal.tab.active");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.WRITABLE_BOOK);
    }

    @Override
    public int extractContent(GuiGraphicsExtractor g, int x, int y, int width, int mouseX, int mouseY) {
        hits.clear();
        List<MissionInstance> active = cache.active();
        if (active.isEmpty()) {
            int h = 0;
            for (FormattedCharSequence l : font().split(Component.translatable("vpmissions.journal.empty_active"), width)) {
                g.text(font(), l, x, y + h, SECONDARY_COLOR, true);
                h += LINE;
            }
            h += LINE / 2;
            for (FormattedCharSequence l : font().split(Component.translatable("vpmissions.hint.villager_missions"), width)) {
                g.text(font(), l, x, y + h, SECONDARY_COLOR, true);
                h += LINE;
            }
            return h;
        }
        long now = mc.level == null ? 0L : mc.level.getGameTime();
        int top = y;
        for (MissionInstance m : active) {
            int cancelX = x + width - CANCEL_WIDTH;
            int ly = header(g, m, x, y, width - CANCEL_WIDTH - 4);
            boolean hovered = inside(mouseX, mouseY, cancelX, y + 1, CANCEL_WIDTH, CANCEL_HEIGHT);
            smallButton(g, Component.translatable("vpmissions.journal.cancel"), cancelX, y + 1, CANCEL_WIDTH, CANCEL_HEIGHT, hovered);
            hits.add(new CancelHit(cancelX, y + 1, m));

            boolean ready = m.getStatus() == MissionStatus.READY_TO_TURN_IN;
            Component progress = Component.translatable("vpmissions.board.progress", m.getProgress(), m.getObjective().count());
            if (ready) progress = Component.translatable("vpmissions.journal.ready", progress).withStyle(ChatFormatting.GREEN);
            line(g, progress, x + 20, ly, width - 20, TEXT_COLOR);
            line(g, timeLeft(m, now), x + 20, ly + LINE, width - 20, TEXT_COLOR);
            line(g, issuerLine(m.getIssuer()), x + 20, ly + 2 * LINE, width - 20, SECONDARY_COLOR);
            line(g, originLine(m.getIssuer()), x + 20, ly + 3 * LINE, width - 20, SECONDARY_COLOR);
            y += ROW_HEIGHT;
            separator(g, x, y - 4, width);
        }
        return y - top;
    }

    private static Component timeLeft(MissionInstance m, long now) {
        Long deadline = m.getDeadlineGameTime();
        if (deadline == null) return Component.translatable("vpmissions.board.no_time_limit");
        JournalLogic.Remaining r = JournalLogic.remaining(deadline, now);
        Component text = Component.translatable("vpmissions.journal.time_left", r.days(), r.hours());
        return r.lessThanADay() ? text.copy().withStyle(ChatFormatting.YELLOW) : text;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY) {
        for (CancelHit hit : hits) {
            if (inside(mouseX, mouseY, hit.x(), hit.y(), CANCEL_WIDTH, CANCEL_HEIGHT)) {
                playClick();
                confirmCancel(hit.mission());
                return true;
            }
        }
        return false;
    }

    private void confirmCancel(MissionInstance m) {
        UUID id = m.getId();
        mc.gui.setScreen(new ConfirmScreen(yes -> {
            if (yes) VpmNetwork.sendToServer(new CancelMission(id));
            mc.gui.setScreen(journal);
        }, Component.translatable("vpmissions.journal.cancel_title"),
                Component.translatable("vpmissions.journal.cancel_message", TargetDisplay.description(m.getObjective()))));
    }
}
