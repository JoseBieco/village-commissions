package com.josebieco.vpmissions.client;

import com.josebieco.vpmissions.client.screen.MissionBoardScreen;
import com.josebieco.vpmissions.client.toast.MissionToast;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.mc.net.ClientPayloadSink;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.MissionEvent;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

/**
 * Client-only receiver of the server payloads (installed from the mod constructor only when running on the client,
 * so this class and the client classes it will use never load on a dedicated server). Runs on the client main
 * thread and feeds {@link ClientMissionCache}; opens / refreshes the {@link MissionBoardScreen}; shows the mission
 * toasts (spec §8.2):
 * <ul>
 * <li>ACCEPTED: a mission id that was not active before appears in a full sync ({@link SyncActiveMissions}, which the
 * server sends after every accept). The first full sync of a session (login) is the baseline and shows nothing;
 * respawn / dimension-change re-syncs carry the same ids. A mission given by {@code /vpmissions give} also counts.</li>
 * <li>READY (R7): a {@link MissionDelta} change with {@code statusChanged} and status READY_TO_TURN_IN for a mission
 * present in the cache, once per mission ({@link ReadyToastTracker}: collect missions can flip READY ↔ ACTIVE).</li>
 * <li>TURNED_IN / EXPIRED / RANK_UP (R22): from {@link MissionEvent}; the server plays the sounds.</li>
 * </ul>
 */
public final class ClientPayloadHandler implements ClientPayloadSink {
    private final ClientMissionCache cache;
    /** False until the session's first full sync (the baseline for ACCEPTED toasts); reset on logout. */
    private boolean synced;
    private final ReadyToastTracker readyToasts = new ReadyToastTracker();

    private ClientPayloadHandler(ClientMissionCache cache) {
        this.cache = cache;
    }

    public static void install() {
        ClientMissionCache cache = ClientMissionCache.get();
        ClientPayloadHandler handler = new ClientPayloadHandler(cache);
        VpmNetwork.setClientSink(handler);
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> {
            cache.clear();
            handler.synced = false;
            handler.readyToasts.clear();
        });
    }

    @Override
    public void handle(SyncActiveMissions msg) {
        Set<UUID> before = activeIds();
        boolean baseline = !synced;
        synced = true;
        cache.apply(msg);
        readyToasts.retainActive(activeIds());
        if (baseline) return;
        for (MissionInstance m : cache.active()) {
            if (!before.contains(m.getId())) MissionToast.show(MissionToast.of(MissionToast.Type.ACCEPTED, m));
        }
    }

    @Override
    public void handle(MissionDelta msg) {
        cache.apply(msg);
        readyToasts.retainActive(activeIds());
        for (MissionDelta.Change c : msg.changes()) {
            if (!c.statusChanged() || c.status() != MissionStatus.READY_TO_TURN_IN) continue;
            for (MissionInstance m : cache.active()) {
                if (m.getId().equals(c.missionId()) && readyToasts.firstReady(m.getId())) {
                    MissionToast.show(MissionToast.of(MissionToast.Type.READY, m));
                }
            }
        }
    }

    private Set<UUID> activeIds() {
        Set<UUID> ids = new HashSet<>();
        for (MissionInstance m : cache.active()) ids.add(m.getId());
        return ids;
    }

    @Override
    public void handle(MissionEvent msg) {
        switch (msg.type()) {
            case TURNED_IN -> msg.mission().ifPresent(m -> MissionToast.show(MissionToast.of(MissionToast.Type.TURNED_IN, m)));
            case EXPIRED -> msg.mission().ifPresent(m -> MissionToast.show(MissionToast.of(MissionToast.Type.EXPIRED, m)));
            case RANK_UP -> MissionToast.show(MissionToast.rankUp(msg.rank()));
        }
    }

    @Override
    public void handle(SyncRank msg) {
        cache.apply(msg);
    }

    @Override
    public void handle(OpenBoardScreen msg) {
        cache.apply(msg);
        Minecraft mc = Minecraft.getInstance();
        // R17/R24: a payload for the issuer whose screen is open refreshes it in place; a refresh re-send (after
        // accept / turn-in / offer_taken) never opens a screen the player has closed in the meantime.
        if (mc.gui.screen() instanceof MissionBoardScreen open && open.shows(msg)) open.refresh(msg);
        else if (!msg.refresh()) mc.gui.setScreen(new MissionBoardScreen(msg, cache));
    }

    @Override
    public void handle(HistoryPage msg) {
        cache.apply(msg);
    }
}
