package com.josebieco.vpmissions.mc.track;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The slots a COLLECT_ITEM objective looks at: main inventory + hotbar + offhand (no armor, no container contents).
 * Shared by the tracker (counting) and the turn-in (counting, then removing), so both always agree.
 */
public final class CollectSlots {
    private CollectSlots() {}

    /** Matching items the player holds in the collect slots. */
    public static int count(ServerPlayer p, String target) {
        int n = 0;
        for (ItemStack s : slots(p)) if (TargetMatcher.matchesItem(target, s)) n += s.getCount();
        return n;
    }

    /**
     * Removes exactly {@code amount} matching items, or nothing at all (returns false) if the player holds fewer.
     * Main inventory and hotbar first, offhand last.
     */
    public static boolean remove(ServerPlayer p, String target, int amount) {
        if (count(p, target) < amount) return false;
        int left = amount;
        for (ItemStack s : slots(p)) {
            if (left == 0) break;
            if (!TargetMatcher.matchesItem(target, s)) continue;
            int take = Math.min(left, s.getCount());
            s.shrink(take);
            left -= take;
        }
        p.getInventory().setChanged();
        return true;
    }

    private static List<ItemStack> slots(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>(p.getInventory().getNonEquipmentItems());
        out.add(p.getOffhandItem());
        return out;
    }
}
