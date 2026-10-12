package com.josebieco.vpmissions.mc.block;

import com.josebieco.vpmissions.mc.registry.VpmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Provisional: offer state and logic land in Task 8. */
public class MissionBoardBlockEntity extends BlockEntity {
    public MissionBoardBlockEntity(BlockPos pos, BlockState state) {
        super(VpmBlockEntities.MISSION_BOARD.get(), pos, state);
    }
}
