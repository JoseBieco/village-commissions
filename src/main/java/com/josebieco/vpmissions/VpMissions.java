package com.josebieco.vpmissions;

import com.josebieco.vpmissions.client.ClientPayloadHandler;
import com.josebieco.vpmissions.client.VpmKeybinds;
import com.josebieco.vpmissions.client.hud.HudEditScreen;
import com.josebieco.vpmissions.client.hud.MissionHudOverlay;
import com.josebieco.vpmissions.mc.command.VpmCommands;
import com.josebieco.vpmissions.mc.config.VpmClientConfig;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.data.Attachments;
import com.josebieco.vpmissions.mc.data.MissionTemplateLoader;
import com.josebieco.vpmissions.mc.gametest.VpmGameTests;
import com.josebieco.vpmissions.mc.net.MissionSync;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.registry.VpmBlockEntities;
import com.josebieco.vpmissions.mc.registry.VpmBlocks;
import com.josebieco.vpmissions.mc.registry.VpmItems;
import com.josebieco.vpmissions.mc.service.ExpiryTicker;
import com.josebieco.vpmissions.mc.service.IssuerInteractions;
import com.josebieco.vpmissions.mc.track.ObjectiveTrackers;
import com.josebieco.vpmissions.mc.worldgen.VillageBoardInjector;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(VpMissions.MODID)
public final class VpMissions {
    public static final String MODID = "vpmissions";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VpMissions(FMLJavaModLoadingContext context) {
        BusGroup modBus = context.getModBusGroup();
        VpmBlocks.BLOCKS.register(modBus);
        VpmItems.ITEMS.register(modBus);
        VpmBlockEntities.BLOCK_ENTITIES.register(modBus);
        VpmItems.registerCreativeTabListener();
        VpmGameTests.TEST_FUNCTIONS.register(modBus);
        MissionTemplateLoader.register();
        Attachments.register();
        IssuerInteractions.register();
        ObjectiveTrackers.register();
        VpmNetwork.init();
        MissionSync.register();
        VpmCommands.register();
        ExpiryTicker.register();
        VillageBoardInjector.register();
        if (FMLEnvironment.dist.isClient()) { // client classes only load on the client
            ClientPayloadHandler.install();
            MissionHudOverlay.register();
            VpmKeybinds.register();
            HudEditScreen.registerConfigScreen(context.getContainer());
        }

        context.registerConfig(ModConfig.Type.SERVER, VpmServerConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, VpmClientConfig.SPEC);
        LOGGER.debug("Vanilla Plus Missions constructing");
    }
}
