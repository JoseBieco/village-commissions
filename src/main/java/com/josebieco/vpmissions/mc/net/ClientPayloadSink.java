package com.josebieco.vpmissions.mc.net;

import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.MissionEvent;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;

/**
 * Receiver of the server → client payloads, called on the client main thread. {@link VpmNetwork} only knows this
 * common interface; the client installs its implementation ({@code client.ClientPayloadHandler}) at startup, so no
 * client class is ever loaded on a dedicated server (api-notes §5). Default methods ignore the payload.
 */
public interface ClientPayloadSink {
    ClientPayloadSink NONE = new ClientPayloadSink() {};

    default void handle(SyncActiveMissions msg) {}

    default void handle(MissionDelta msg) {}

    default void handle(SyncRank msg) {}

    default void handle(OpenBoardScreen msg) {}

    default void handle(HistoryPage msg) {}

    /** Turn-in / expiry / rank-up toast (rendered by Task 14). */
    default void handle(MissionEvent msg) {}
}
