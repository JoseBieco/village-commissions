package com.josebieco.vpmissions.mc.board;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.mc.registry.VpmBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Holds the board's offers and the refresh cycle they were generated for (logic in {@link OfferStore}). Persisted
 * with the block; breaking the board loses its offers (spec §11). Unreadable stored offers are dropped and the cycle
 * reset, so they are regenerated (offers are derived data).
 */
public class MissionBoardBlockEntity extends BlockEntity implements OfferStore.Holder {
    public static final long NO_CYCLE = -1L;
    private static final String KEY_OFFERS = "offers";
    private static final String KEY_CYCLE = "cycle";

    private List<MissionOffer> offers = List.of();
    private long cycle = NO_CYCLE;

    public MissionBoardBlockEntity(BlockPos pos, BlockState state) {
        super(VpmBlockEntities.MISSION_BOARD.get(), pos, state);
    }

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
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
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
