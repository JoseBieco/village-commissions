package com.josebieco.vpmissions.mc.net;

import com.josebieco.vpmissions.VpMissions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Per-player, per-payload-type cooldown for the client → server payloads (accept, turn in, cancel, history). Every
 * one of them makes the server do real work (offer lookup, inventory scan, history search, a sync), so each type is
 * handled at most once per {@value #COOLDOWN_TICKS} server ticks per player; the excess is dropped with a DEBUG log.
 * History requests differ: the journal waits for the answer to its last request, so the latest throttled one is kept
 * and handled when the cooldown ends (the ones in between are dropped). Applied at the network entry
 * ({@link VpmNetwork}); the handlers themselves stay unthrottled.
 */
public final class PayloadThrottle {
    public static final int COOLDOWN_TICKS = 4;
    private static final PayloadThrottle SERVER = new PayloadThrottle(COOLDOWN_TICKS);
    /** Handlers of the deferrable message types (those sent through {@link #latest}). */
    private static final Map<Class<?>, BiConsumer<ServerPlayer, Object>> DEFERRED_HANDLERS = new HashMap<>();

    /** A kept message whose cooldown is over. */
    record Due(UUID player, Object msg) {}

    private final int cooldownTicks;
    private final Map<UUID, Map<Class<?>, Integer>> lastAllowed = new HashMap<>();
    private final Map<UUID, Map<Class<?>, Object>> kept = new LinkedHashMap<>();

    PayloadThrottle(int cooldownTicks) {
        this.cooldownTicks = cooldownTicks;
    }

    public static void register() {
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(e -> SERVER.forget(e.getEntity().getUUID()));
        TickEvent.ServerTickEvent.Post.BUS.addListener(e -> handleDue(e.server()));
    }

    /** True if {@code msg} from {@code player} should be handled now (main thread); otherwise it is dropped. */
    public static boolean allow(ServerPlayer player, Object msg) {
        boolean ok = SERVER.allow(player.getUUID(), msg.getClass(), tick(player));
        if (!ok) {
            VpMissions.LOGGER.debug("Ignoring {} from {}: sent again within {} ticks", msg.getClass().getSimpleName(),
                    player.getScoreboardName(), COOLDOWN_TICKS);
        }
        return ok;
    }

    /** Handles {@code msg} now, or keeps it as the player's latest of its type and handles it after the cooldown. */
    @SuppressWarnings("unchecked")
    public static <M> void latest(ServerPlayer player, M msg, BiConsumer<ServerPlayer, M> handler) {
        DEFERRED_HANDLERS.putIfAbsent(msg.getClass(), (BiConsumer<ServerPlayer, Object>) handler);
        if (SERVER.allowOrKeepLatest(player.getUUID(), msg, tick(player))) {
            handler.accept(player, msg);
        } else {
            VpMissions.LOGGER.debug("Deferring {} from {}: sent again within {} ticks", msg.getClass().getSimpleName(),
                    player.getScoreboardName(), COOLDOWN_TICKS);
        }
    }

    private static void handleDue(MinecraftServer server) {
        for (Due due : SERVER.takeDue(server.getTickCount())) {
            ServerPlayer player = server.getPlayerList().getPlayer(due.player());
            BiConsumer<ServerPlayer, Object> handler = DEFERRED_HANDLERS.get(due.msg().getClass());
            if (player != null && handler != null) handler.accept(player, due.msg());
        }
    }

    private static int tick(ServerPlayer player) {
        return player.level().getServer().getTickCount();
    }

    boolean allow(UUID player, Class<?> type, int tick) {
        Map<Class<?>, Integer> byType = lastAllowed.computeIfAbsent(player, k -> new HashMap<>());
        Integer last = byType.get(type);
        // tick < last: the tick counter restarted (another server in the same JVM); never throttle on that
        if (last != null && tick >= last && tick - last < cooldownTicks) return false;
        byType.put(type, tick);
        return true;
    }

    /** True: handle now. False: kept as the player's latest message of its type (replacing an older kept one). */
    boolean allowOrKeepLatest(UUID player, Object msg, int tick) {
        Map<Class<?>, Object> mine = kept.get(player);
        boolean waiting = mine != null && mine.containsKey(msg.getClass());
        if (!waiting && allow(player, msg.getClass(), tick)) return true;
        kept.computeIfAbsent(player, k -> new LinkedHashMap<>()).put(msg.getClass(), msg);
        return false;
    }

    /** Removes and returns the kept messages whose cooldown is over; each starts a new cooldown at {@code tick}. */
    List<Due> takeDue(int tick) {
        List<Due> due = new ArrayList<>();
        for (Iterator<Map.Entry<UUID, Map<Class<?>, Object>>> players = kept.entrySet().iterator(); players.hasNext(); ) {
            Map.Entry<UUID, Map<Class<?>, Object>> entry = players.next();
            for (Iterator<Object> msgs = entry.getValue().values().iterator(); msgs.hasNext(); ) {
                Object msg = msgs.next();
                if (allow(entry.getKey(), msg.getClass(), tick)) {
                    due.add(new Due(entry.getKey(), msg));
                    msgs.remove();
                }
            }
            if (entry.getValue().isEmpty()) players.remove();
        }
        return due;
    }

    void forget(UUID player) {
        lastAllowed.remove(player);
        kept.remove(player);
    }
}
