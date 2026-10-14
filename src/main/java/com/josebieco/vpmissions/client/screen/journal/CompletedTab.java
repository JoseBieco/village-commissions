package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.core.model.GrantedRewards;
import com.josebieco.vpmissions.core.model.ItemReward;
import com.josebieco.vpmissions.core.model.Location;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.mc.net.payloads.HistoryFilter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Completed missions: game day and real date of the turn-in, where (dimension, XYZ, biome), issuer, rewards received. */
public final class CompletedTab extends HistoryTab {
    private static final int ICON = 18;

    public CompletedTab(ClientMissionCache cache) {
        super(cache, HistoryFilter.COMPLETED);
    }

    @Override
    public Component title() {
        return Component.translatable("vpmissions.journal.tab.completed");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.EMERALD);
    }

    @Override
    protected int rowHeight() {
        return 18 + 3 * LINE + ICON + 6;
    }

    @Override
    protected void extractDetails(GuiGraphicsExtractor g, MissionInstance m, int x, int y, int width, int mouseX, int mouseY) {
        line(g, closedWhen(m), x, y, width, TEXT_COLOR);
        Location loc = m.getClosedLocation();
        line(g, loc != null ? locationLine(loc) : originLine(m.getIssuer()), x, y + LINE, width, SECONDARY_COLOR);
        line(g, issuerLine(m.getIssuer()), x, y + 2 * LINE, width, SECONDARY_COLOR);
        extractRewards(g, m.getRewardsGranted(), x, y + 3 * LINE, width, mouseX, mouseY);
    }

    /** "+25 XP" and the item icons with their counts (vanilla item tooltip on hover). */
    private void extractRewards(GuiGraphicsExtractor g, @Nullable GrantedRewards granted, int x, int y, int width,
                                int mouseX, int mouseY) {
        if (granted == null) return;
        Component xp = Component.translatable("vpmissions.journal.xp", granted.xp()).withStyle(ChatFormatting.GREEN);
        g.text(font(), xp, x, y + 5, TEXT_COLOR, true);
        int ix = x + font().width(xp) + 4;
        for (ItemReward reward : granted.items()) {
            if (ix + 16 > x + width) break;
            Identifier id = Identifier.tryParse(reward.itemId());
            ItemStack stack = id == null ? ItemStack.EMPTY
                    : BuiltInRegistries.ITEM.getOptional(id).map(i -> new ItemStack(i, reward.count())).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) continue;
            g.fakeItem(stack, ix, y);
            g.itemDecorations(font(), stack, ix, y, reward.count() > 1 ? String.valueOf(reward.count()) : null);
            if (inside(mouseX, mouseY, ix, y, 16, 16)) g.setTooltipForNextFrame(font(), stack, mouseX, mouseY);
            ix += ICON;
        }
    }
}
