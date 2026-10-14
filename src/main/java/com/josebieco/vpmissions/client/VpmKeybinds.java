package com.josebieco.vpmissions.client;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.client.screen.JournalScreen;
import com.josebieco.vpmissions.mc.config.VpmClientConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Mod key mappings (spec §8.4): open the journal ({@code J}) and toggle the HUD (unbound by default). The category
 * label key is forced by 26.3 to {@code key.category.vpmissions.missions} ({@code Identifier.toLanguageKey}).
 */
public final class VpmKeybinds {
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(VpMissions.MODID, "missions"));
    public static final KeyMapping OPEN_JOURNAL = new KeyMapping("vpmissions.key.journal", InputConstants.KEY_J, CATEGORY);
    public static final KeyMapping TOGGLE_HUD = new KeyMapping("vpmissions.key.toggle_hud",
            InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);

    private VpmKeybinds() {}

    /** Client only, from the mod constructor. */
    public static void register() {
        RegisterKeyMappingsEvent.BUS.addListener(e -> {
            e.register(OPEN_JOURNAL);
            e.register(TOGGLE_HUD);
        });
        TickEvent.ClientTickEvent.Post.BUS.addListener(e -> onClientTick());
    }

    private static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN_JOURNAL.consumeClick()) {
            if (mc.player != null && mc.gui.screen() == null) JournalScreen.open();
        }
        while (TOGGLE_HUD.consumeClick()) {
            if (mc.player == null) continue;
            VpmClientConfig.HUD_ENABLED.set(!VpmClientConfig.HUD_ENABLED.get());
            VpmClientConfig.HUD_ENABLED.save();
        }
    }
}
