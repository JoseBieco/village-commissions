package com.josebieco.vpmissions;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(VpMissions.MODID)
public final class VpMissions {
    public static final String MODID = "vpmissions";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VpMissions(FMLJavaModLoadingContext context) {
        LOGGER.debug("Vanilla Plus Missions constructing");
    }
}
