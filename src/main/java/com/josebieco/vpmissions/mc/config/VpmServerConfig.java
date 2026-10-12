package com.josebieco.vpmissions.mc.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class VpmServerConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue BOARD_OFFER_COUNT;
    public static final ForgeConfigSpec.IntValue OFFER_REFRESH_DAYS;
    public static final ForgeConfigSpec.DoubleValue XP_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue MAX_HISTORY;
    public static final ForgeConfigSpec.BooleanValue IGNORE_PLAYER_PLACED;
    public static final ForgeConfigSpec.BooleanValue ENABLE_BOSS_MISSIONS;
    public static final ForgeConfigSpec.IntValue BOSS_PARTICIPATION_RADIUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BOARD_OFFER_COUNT = b.comment("Offers shown on each mission board / issuer")
                .translation("vpmissions.config.boardOfferCount")
                .defineInRange("boardOfferCount", 4, 1, 8);
        OFFER_REFRESH_DAYS = b.comment("In-game days between offer refreshes")
                .translation("vpmissions.config.offerRefreshDays")
                .defineInRange("offerRefreshDays", 2, 1, 30);
        XP_MULTIPLIER = b.comment("Multiplier applied to mission XP rewards")
                .translation("vpmissions.config.xpMultiplier")
                .defineInRange("xpMultiplier", 1.0, 0.0, 10.0);
        MAX_HISTORY = b.comment("Maximum finished missions kept per player")
                .translation("vpmissions.config.maxHistory")
                .defineInRange("maxHistory", 200, 10, 2000);
        IGNORE_PLAYER_PLACED = b.comment("Ignore blocks placed by players for mining objectives")
                .translation("vpmissions.config.ignorePlayerPlaced")
                .define("ignorePlayerPlaced", true);
        ENABLE_BOSS_MISSIONS = b.comment("Allow boss missions")
                .translation("vpmissions.config.enableBossMissions")
                .define("enableBossMissions", true);
        BOSS_PARTICIPATION_RADIUS = b.comment("Radius (blocks) in which players count as participants of a boss kill")
                .translation("vpmissions.config.bossParticipationRadius")
                .defineInRange("bossParticipationRadius", 128, 16, 512);
        SPEC = b.build();
    }

    private VpmServerConfig() {}
}
