package com.josebieco.vpmissions.mc.gametest;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * Dev-only companion mod that carries the GameTests (api-notes §14). It lives in the {@code gametest} source set, is
 * put on the classpath only by {@code runGameTestServer} and is never part of the release jar.
 */
@Mod(VpmGameTestsMod.MODID)
public final class VpmGameTestsMod {
    public static final String MODID = "vpmissions_gametest";

    public VpmGameTestsMod(FMLJavaModLoadingContext context) {
        VpmGameTests.TEST_FUNCTIONS.register(context.getModBusGroup());
    }
}
