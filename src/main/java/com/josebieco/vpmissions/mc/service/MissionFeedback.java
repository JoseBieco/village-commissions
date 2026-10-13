package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.state.TurnInResult;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.MissionEvent;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Player feedback for turn-ins and expiries: a {@link MissionEvent} per event (the client shows the toast, Task 14)
 * and the vanilla sounds, played to this player only (spec §3, §7). Server thread only.
 */
public final class MissionFeedback {
    private MissionFeedback() {}

    /** TURNED_IN toast + XP orb sound; RANK_UP toast + challenge sound if the rank changed. */
    public static void turnedIn(ServerPlayer p, MissionInstance completed, TurnInResult result) {
        for (MissionEvent e : MissionEvent.turnedIn(completed, result)) VpmNetwork.sendToPlayer(p, e);
        playTo(p, SoundEvents.EXPERIENCE_ORB_PICKUP);
        if (result.rankedUp()) playTo(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);
    }

    /** One EXPIRED toast per mission (no sound). */
    public static void expired(ServerPlayer p, List<MissionInstance> expired, Rank rank) {
        for (MissionInstance m : expired) VpmNetwork.sendToPlayer(p, MissionEvent.expired(m, rank));
    }

    private static void playTo(ServerPlayer p, SoundEvent sound) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS,
                p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F, p.getRandom().nextLong()));
    }
}
