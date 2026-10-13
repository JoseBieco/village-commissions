package com.josebieco.vpmissions.mc.track;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Spec §4 boss participation: a player participates in a boss kill if they damaged the boss in the last 600 ticks
 * (30 s of gameTime) and are within the configured radius when it dies. Only bosses that some attacker has a
 * KILL_BOSS mission for are recorded (see ObjectiveTrackers), so memory stays bounded; a boss's records are dropped
 * when it dies ({@link #clear}) or leaves the level (unload, dimension change). Server thread only.
 */
public final class BossParticipation {
    public static final long WINDOW_TICKS = 600L;

    /** boss uuid → player uuid → gameTime of the last damage. */
    private static final Map<UUID, Map<UUID, Long>> DAMAGE = new HashMap<>();

    private BossParticipation() {}

    public static void recordDamage(LivingEntity boss, ServerPlayer p, long gameTime) {
        Map<UUID, Long> byPlayer = DAMAGE.computeIfAbsent(boss.getUUID(), k -> new HashMap<>());
        byPlayer.values().removeIf(t -> gameTime - t > WINDOW_TICKS);
        byPlayer.put(p.getUUID(), gameTime);
    }

    public static List<ServerPlayer> participants(LivingEntity boss, long gameTime, int radius) {
        Map<UUID, Long> byPlayer = DAMAGE.get(boss.getUUID());
        if (byPlayer == null || boss.level().getServer() == null) return List.of();
        double maxSq = (double) radius * radius;
        List<ServerPlayer> out = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : byPlayer.entrySet()) {
            if (gameTime - e.getValue() > WINDOW_TICKS) continue;
            ServerPlayer p = boss.level().getServer().getPlayerList().getPlayer(e.getKey()); // current object
            if (p != null && p.level() == boss.level() && p.distanceToSqr(boss) <= maxSq) out.add(p);
        }
        return out;
    }

    public static void clear(LivingEntity boss) {
        DAMAGE.remove(boss.getUUID());
    }
}
