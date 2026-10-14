package com.josebieco.vpmissions.mc.net.payloads;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.json.CoreJson;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.state.MissionStats;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StrictJsonParser;

/** Core structures travel as CoreJson strings (the same format as persistence). Shared by the payload records. */
final class WireJson {
    /** Server → client JSON bodies (active missions, offers, a history page). */
    static final StreamCodec<ByteBuf, String> LARGE = ByteBufCodecs.stringUtf8(262_144);
    /** Client → server JSON bodies (an issuer): kept small, the server reads untrusted input. */
    static final StreamCodec<ByteBuf, String> SMALL = ByteBufCodecs.stringUtf8(4_096);
    /** Free text typed by the player (history search). */
    static final StreamCodec<ByteBuf, String> QUERY = ByteBufCodecs.stringUtf8(256);

    private WireJson() {}

    static String instances(Collection<MissionInstance> missions) {
        JsonArray array = new JsonArray();
        for (MissionInstance m : missions) array.add(CoreJson.write(m));
        return array.toString();
    }

    /** Unreadable entries are skipped with a warning; an unreadable body gives an empty list. */
    static List<MissionInstance> instances(String json) {
        List<MissionInstance> out = new ArrayList<>();
        try {
            for (JsonElement e : StrictJsonParser.parse(json).getAsJsonArray()) {
                try {
                    out.add(CoreJson.readInstance(e.getAsJsonObject()));
                } catch (RuntimeException ex) {
                    VpMissions.LOGGER.warn("Skipping unreadable mission in payload: {}", ex.getMessage());
                }
            }
        } catch (RuntimeException ex) {
            VpMissions.LOGGER.warn("Unreadable missions payload: {}", ex.getMessage());
        }
        return out;
    }

    static String instance(MissionInstance m) {
        return CoreJson.write(m).toString();
    }

    /** Empty (with a warning) if the string is not a readable mission. */
    static Optional<MissionInstance> instance(String json) {
        try {
            return Optional.of(CoreJson.readInstance(StrictJsonParser.parse(json).getAsJsonObject()));
        } catch (RuntimeException ex) {
            VpMissions.LOGGER.warn("Unreadable mission in payload: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    static String stats(MissionStats stats) {
        return CoreJson.writeStats(stats).toString();
    }

    /** Tolerant: an unreadable body gives zero counters (with a warning). */
    static MissionStats stats(String json) {
        try {
            return CoreJson.readStats(StrictJsonParser.parse(json));
        } catch (RuntimeException ex) {
            VpMissions.LOGGER.warn("Unreadable stats payload: {}", ex.getMessage());
            return new MissionStats();
        }
    }

    static String issuer(Issuer issuer) {
        return CoreJson.writeIssuer(issuer).toString();
    }

    /** Throws a RuntimeException (JSON or CoreJson) if the string is not a valid issuer. */
    static Issuer issuer(String json) {
        return CoreJson.readIssuer(StrictJsonParser.parse(json).getAsJsonObject());
    }
}
