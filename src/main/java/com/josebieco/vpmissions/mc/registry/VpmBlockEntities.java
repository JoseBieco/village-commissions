package com.josebieco.vpmissions.mc.registry;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import java.util.Set;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class VpmBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, VpMissions.MODID);

    public static final RegistryObject<BlockEntityType<MissionBoardBlockEntity>> MISSION_BOARD =
            BLOCK_ENTITIES.register("mission_board",
                    () -> new BlockEntityType<>(MissionBoardBlockEntity::new, Set.of(VpmBlocks.MISSION_BOARD.get())));

    private VpmBlockEntities() {}
}
