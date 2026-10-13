package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.MissionInstance;
import java.util.Collection;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** S→C: the player's full list of active missions (login, respawn, dimension change, any state change). */
public record SyncActiveMissions(String missionsJson) {
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncActiveMissions> STREAM_CODEC =
            StreamCodec.composite(WireJson.LARGE, SyncActiveMissions::missionsJson, SyncActiveMissions::new);

    public static SyncActiveMissions of(Collection<MissionInstance> active) {
        return new SyncActiveMissions(WireJson.instances(active));
    }

    /** Decodes the missions (fresh objects on every call). */
    public List<MissionInstance> missions() {
        return WireJson.instances(missionsJson);
    }
}
