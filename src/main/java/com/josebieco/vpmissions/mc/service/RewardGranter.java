package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.model.GrantedRewards;
import com.josebieco.vpmissions.core.model.ItemReward;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.reward.RewardCalculator;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Gives a mission's reward (spec §6): XP as experience points (not levels), scaled by {@code xpMultiplier}, plus the
 * items rolled from the mission's loot table, put in the inventory with the overflow dropped at the player's feet.
 * Returns what was given, for the history. Server thread only.
 */
public final class RewardGranter {
    private RewardGranter() {}

    public static GrantedRewards grant(ServerPlayer p, MissionInstance m) {
        int xp = RewardCalculator.finalXp(m.getRewardSpec().xp(), VpmServerConfig.XP_MULTIPLIER.get());
        p.giveExperiencePoints(xp);
        List<ItemReward> given = new ArrayList<>();
        for (ItemStack stack : roll(p, m.getRewardSpec().lootTable())) {
            if (stack.isEmpty()) continue;
            given.add(new ItemReward(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount()));
            give(p, stack);
        }
        p.containerMenu.broadcastChanges();
        return new GrantedRewards(xp, given);
    }

    private static List<ItemStack> roll(ServerPlayer p, String lootTableId) {
        Identifier id = Identifier.tryParse(lootTableId);
        ServerLevel level = p.level();
        LootTable table = id == null ? LootTable.EMPTY
                : level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        if (table == LootTable.EMPTY) {
            VpMissions.LOGGER.warn("Reward loot table {} not found; only XP is given", lootTableId);
            return List.of();
        }
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, p.position())
                .withParameter(LootContextParams.THIS_ENTITY, p)
                .withLuck(p.getLuck())
                .create(LootContextParamSets.GIFT);
        return table.getRandomItems(params);
    }

    /** Into the inventory; what does not fit is dropped at the player's feet, pickable at once, only by them. */
    private static void give(ServerPlayer p, ItemStack stack) {
        p.getInventory().add(stack); // shrinks the stack by what fit
        if (stack.isEmpty()) return;
        ItemEntity drop = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack, 0.0, 0.0, 0.0);
        drop.setNoPickUpDelay();
        drop.setTarget(p.getUUID());
        p.level().addFreshEntity(drop);
    }
}
