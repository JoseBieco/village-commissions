package com.josebieco.vpmissions.mc.board;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.mc.registry.VpmBlockEntities;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Holds the board's offers and the refresh cycle they were generated for (logic in {@link OfferStore}). Persisted
 * with the block; breaking the board loses its offers (spec §11). Unreadable stored offers are dropped and the cycle
 * reset, so they are regenerated (offers are derived data).
 * <p>Ruling R14: each placed board has a random salt (generated when the block entity is created, persisted, kept
 * from the save when present) mixed into its offer seed, so a board broken and placed again at the same position in
 * the same cycle gets fresh offers instead of the already-taken ones.
 */
public class MissionBoardBlockEntity extends BlockEntity implements OfferStore.Holder {
    public static final long NO_CYCLE = -1L;
    private static final String KEY_OFFERS = "offers";
    private static final String KEY_CYCLE = "cycle";
    private static final String KEY_SALT = "salt";

    private List<MissionOffer> offers = List.of();
    private long cycle = NO_CYCLE;
    private long salt = ThreadLocalRandom.current().nextLong();

    public MissionBoardBlockEntity(BlockPos pos, BlockState state) {
        super(VpmBlockEntities.MISSION_BOARD.get(), pos, state);
    }

    /** Admin refresh (R23): new random salt and no stored cycle, so the next access generates fresh offers. */
    public void reroll() {
        long old = salt;
        do { salt = ThreadLocalRandom.current().nextLong(); } while (salt == old);
        set(List.of(), NO_CYCLE);
    }

    /** Mixed into the board's offer seed (R14). */
    public long salt() { return salt; }

    @Override
    public List<MissionOffer> offers() { return offers; }

    @Override
    public long cycle() { return cycle; }

    @Override
    public void set(List<MissionOffer> offers, long cycle) {
        this.offers = List.copyOf(offers);
        this.cycle = cycle;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString(KEY_OFFERS, OfferStore.encode(offers));
        out.putLong(KEY_CYCLE, cycle);
        out.putLong(KEY_SALT, salt);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        salt = in.getLongOr(KEY_SALT, salt); // absent in older saves: keep the fresh one, saved from now on
        offers = List.of();
        cycle = NO_CYCLE;
        String raw = in.getString(KEY_OFFERS).orElse(null);
        if (raw == null) return;
        try {
            offers = OfferStore.decode(raw);
            cycle = in.getLongOr(KEY_CYCLE, NO_CYCLE);
        } catch (RuntimeException e) {
            VpMissions.LOGGER.warn("Unreadable mission board offers at {} ({}); they will be regenerated",
                    getBlockPos(), e.getMessage());
        }
    }
}
