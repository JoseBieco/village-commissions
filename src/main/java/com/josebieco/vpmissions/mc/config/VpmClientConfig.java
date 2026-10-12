package com.josebieco.vpmissions.mc.config;

import com.josebieco.vpmissions.client.hud.HudAnchor;
import net.minecraftforge.common.ForgeConfigSpec;

public final class VpmClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue HUD_ENABLED;
    public static final ForgeConfigSpec.EnumValue<HudAnchor> HUD_ANCHOR;
    public static final ForgeConfigSpec.IntValue HUD_OFFSET_X;
    public static final ForgeConfigSpec.IntValue HUD_OFFSET_Y;
    public static final ForgeConfigSpec.BooleanValue HUD_COMPACT;
    public static final ForgeConfigSpec.IntValue HUD_MAX_LINES;
    public static final ForgeConfigSpec.BooleanValue HUD_SHOW_TITLE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        HUD_ENABLED = b.comment("Show the mission HUD").translation("vpmissions.config.hudEnabled")
                .define("hudEnabled", true);
        HUD_ANCHOR = b.comment("Screen anchor of the HUD").translation("vpmissions.config.hudAnchor")
                .defineEnum("hudAnchor", HudAnchor.TOP_RIGHT);
        HUD_OFFSET_X = b.comment("Horizontal offset from the anchor (pixels)").translation("vpmissions.config.hudOffsetX")
                .defineInRange("hudOffsetX", 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
        HUD_OFFSET_Y = b.comment("Vertical offset from the anchor (pixels)").translation("vpmissions.config.hudOffsetY")
                .defineInRange("hudOffsetY", 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
        HUD_COMPACT = b.comment("Use the compact HUD layout").translation("vpmissions.config.hudCompact")
                .define("hudCompact", false);
        HUD_MAX_LINES = b.comment("Maximum mission lines shown").translation("vpmissions.config.hudMaxLines")
                .defineInRange("hudMaxLines", 5, 1, 10);
        HUD_SHOW_TITLE = b.comment("Show the HUD title line").translation("vpmissions.config.hudShowTitle")
                .define("hudShowTitle", true);
        SPEC = b.build();
    }

    private VpmClientConfig() {}
}
