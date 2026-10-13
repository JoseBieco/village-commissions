package com.josebieco.vpmissions.client;

import com.josebieco.vpmissions.client.screen.MissionBoardScreen;
import com.josebieco.vpmissions.mc.net.ClientPayloadSink;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

/**
 * Client-only receiver of the server payloads (installed from the mod constructor only when running on the client,
 * so this class and the client classes it will use never load on a dedicated server). Runs on the client main
 * thread and feeds {@link ClientMissionCache}; opens / refreshes the {@link MissionBoardScreen}. Later tasks show toasts
 * from here.
 */
public final class ClientPayloadHandler implements ClientPayloadSink {
    private final ClientMissionCache cache;

    private ClientPayloadHandler(ClientMissionCache cache) {
        this.cache = cache;
    }

    public static void install() {
        ClientMissionCache cache = ClientMissionCache.get();
        VpmNetwork.setClientSink(new ClientPayloadHandler(cache));
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> cache.clear());
    }

    @Override
    public void handle(SyncActiveMissions msg) {
        cache.apply(msg);
    }

    @Override
    public void handle(MissionDelta msg) {
        cache.apply(msg);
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
