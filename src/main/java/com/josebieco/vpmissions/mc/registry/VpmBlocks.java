package com.josebieco.vpmissions.mc.registry;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.mc.board.MissionBoardBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class VpmBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, VpMissions.MODID);

    public static final RegistryObject<Block> MISSION_BOARD = BLOCKS.register("mission_board",
            () -> new MissionBoardBlock(BlockBehaviour.Properties.of()
                    .setId(BLOCKS.key("mission_board")).mapColor(MapColor.WOOD)
                    .strength(1.5f).sound(SoundType.WOOD).ignitedByLava()));

    private VpmBlocks() {}
}
