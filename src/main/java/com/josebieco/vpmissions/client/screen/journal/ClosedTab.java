package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.core.model.Location;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.mc.net.payloads.HistoryFilter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Cancelled and expired missions: the status with the game day and real date it closed, the progress reached, where
 * (the closing place when recorded, else the issuer's origin) and the issuer.
 */
public final class ClosedTab extends HistoryTab {
    public ClosedTab(ClientMissionCache cache) {
        super(cache, HistoryFilter.CANCELLED_OR_EXPIRED);
    }

    @Override
    public Component title() {
        return Component.translatable("vpmissions.journal.tab.closed");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.BARRIER);
    }

    @Override
    protected int rowHeight() {
        return 18 + 4 * LINE + 6;
    }

    @Override
    protected void extractDetails(GuiGraphicsExtractor g, MissionInstance m, int x, int y, int width, int mouseX, int mouseY) {
        boolean expired = m.getStatus() == MissionStatus.EXPIRED;
        Component status = Component.translatable(expired ? "vpmissions.journal.expired" : "vpmissions.journal.cancelled")
                .withStyle(expired ? ChatFormatting.GOLD : ChatFormatting.RED);
        line(g, Component.translatable("vpmissions.journal.status_when", status, closedWhen(m)), x, y, width, TEXT_COLOR);
        line(g, Component.translatable("vpmissions.board.progress", m.getProgress(), m.getObjective().count()),
                x, y + LINE, width, TEXT_COLOR);
        Location loc = m.getClosedLocation();
        line(g, loc != null ? locationLine(loc) : originLine(m.getIssuer()), x, y + 2 * LINE, width, SECONDARY_COLOR);
        line(g, issuerLine(m.getIssuer()), x, y + 3 * LINE, width, SECONDARY_COLOR);
    }
}
