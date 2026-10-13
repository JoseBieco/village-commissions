package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Expires missions whose deadline ({@code gameTime}, never dayTime) has passed (spec §3 step 8): every
 * {@value #INTERVAL} server ticks for the online players, and on login — a deadline that passed while the player was
 * offline closes with the deadline as its date (core behaviour). Expired missions get a toast event and a full sync.
 */
public final class ExpiryTicker {
    public static final int INTERVAL = 100;

    private ExpiryTicker() {}

    public static void register() {
        TickEvent.ServerTickEvent.Post.BUS.addListener(e -> {
            MinecraftServer server = e.server();
            if (server.getTickCount() % INTERVAL == 0) {
                for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) expire(p);
            }
        });
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(e -> {
            if (e.getEntity() instanceof ServerPlayer p) expire(p);
        });
    }

    /** Expires the player's due missions, then syncs and notifies; returns the expired missions. */
    public static List<MissionInstance> expire(ServerPlayer p) {
        PlayerMissionState state = ServerMissions.state(p);
        List<MissionInstance> expired = ServerMissions.service().expireDue(state, p.level().getGameTime(),
                System.currentTimeMillis());
        if (expired.isEmpty()) return expired;
        ServerMissions.markDirtyAndSync(p);
        MissionFeedback.expired(p, expired, state.rank());
        return expired;
    }
}
