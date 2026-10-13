package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.Level;

/** Builds core {@link Issuer}s from boards and villagers, and answers whether a villager issuer still exists. */
public final class IssuerResolver {
    private IssuerResolver() {}

    public static Issuer board(ServerLevel l, BlockPos pos) {
        return new Issuer(IssuerType.BOARD, dimension(l), pos.asLong(), null, null, null);
    }

    /**
     * The villager as an issuer (uuid, custom name if any, profession id), or empty for nitwits, unemployed and baby
     * villagers. Works on both sides (villager data is synced), so the client can mirror the decision.
     */
    public static Optional<Issuer> villager(Villager v) {
        VillagerData data = v.getVillagerData();
        Holder<VillagerProfession> profession = data.profession();
        if (v.isBaby() || profession.is(VillagerProfession.NONE) || profession.is(VillagerProfession.NITWIT)) {
            return Optional.empty();
        }
        Optional<String> professionId = profession.unwrapKey().map(k -> k.identifier().toString());
        if (professionId.isEmpty()) return Optional.empty();
        Component name = v.getCustomName();
        return Optional.of(new Issuer(IssuerType.VILLAGER, dimension(v.level()), v.blockPosition().asLong(),
                v.getUUID(), name == null ? null : name.getString(), professionId.get()));
    }

    /** True if a villager with this uuid is loaded (in any dimension) and alive. */
    public static boolean villagerReachable(ServerLevel l, UUID uuid) {
        return l.getEntityInAnyDimension(uuid) instanceof Villager v && v.isAlive();
    }

    /** True if the mission was given by a villager that is still loaded and alive (input of TurnInRules). */
    public static boolean originalVillagerReachable(ServerLevel l, MissionInstance m) {
        UUID uuid = m.getIssuer().villagerUuid();
        return m.getIssuer().type() == IssuerType.VILLAGER && uuid != null && villagerReachable(l, uuid);
    }

    private static String dimension(Level l) {
        return l.dimension().identifier().toString();
    }
}
