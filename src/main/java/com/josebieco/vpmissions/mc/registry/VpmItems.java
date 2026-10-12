package com.josebieco.vpmissions.mc.registry;

import com.josebieco.vpmissions.VpMissions;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class VpmItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VpMissions.MODID);

    public static final RegistryObject<Item> MISSION_BOARD = ITEMS.register("mission_board",
            () -> new BlockItem(VpmBlocks.MISSION_BOARD.get(), new Item.Properties().setId(ITEMS.key("mission_board")).useBlockDescriptionPrefix()));

    /** No own creative tab: the board goes into the vanilla Functional Blocks tab. */
    public static void registerCreativeTabListener() {
        BuildCreativeModeTabContentsEvent.BUS.addListener(e -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(MISSION_BOARD);
            }
        });
    }

    private VpmItems() {}
}
