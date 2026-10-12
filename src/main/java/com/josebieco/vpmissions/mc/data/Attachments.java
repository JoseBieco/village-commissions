package com.josebieco.vpmissions.mc.data;

import com.josebieco.vpmissions.VpMissions;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Capability wiring for player and villager data (api-notes §4). Placed blocks use {@link PlacedBlocksAttachment}. */
public final class Attachments {
    public static final Capability<PlayerMissionAttachment> PLAYER_MISSIONS = CapabilityManager.get(new CapabilityToken<>() {});
    public static final Capability<VillagerOffersAttachment> VILLAGER_OFFERS = CapabilityManager.get(new CapabilityToken<>() {});

    private static final Identifier PLAYER_KEY = Identifier.fromNamespaceAndPath(VpMissions.MODID, "player_missions");
    private static final Identifier VILLAGER_KEY = Identifier.fromNamespaceAndPath(VpMissions.MODID, "villager_offers");

    private Attachments() {}

    public static void register() {
        AttachCapabilitiesEvent.Entities.BUS.addListener(Attachments::attach);
        PlayerEvent.Clone.BUS.addListener(e -> copyOnClone(e.getOriginal(), e.getEntity()));
    }

    private static void attach(AttachCapabilitiesEvent.Entities e) {
        if (e.getObject() instanceof ServerPlayer) {
            e.addCapability(PLAYER_KEY, new Provider<>(PLAYER_MISSIONS, new PlayerMissionAttachment(),
                    PlayerMissionAttachment::serialize, PlayerMissionAttachment::deserialize));
        } else if (e.getObject() instanceof Villager) {
            e.addCapability(VILLAGER_KEY, new Provider<>(VILLAGER_OFFERS, new VillagerOffersAttachment(),
                    VillagerOffersAttachment::serialize, VillagerOffersAttachment::deserialize));
        }
    }

    /**
     * Runs for death respawn and End return alike. The old player's caps were already invalidated by
     * PlayerList.respawn, so they are revived for the copy and invalidated again (api-notes §4).
     */
    static void copyOnClone(Player original, Player clone) {
        original.reviveCaps();
        try {
            player(original).ifPresent(old -> player(clone).ifPresent(now -> now.copyFrom(old)));
        } finally {
            original.invalidateCaps();
        }
    }

    public static Optional<PlayerMissionAttachment> player(Player p) {
        return p.getCapability(PLAYER_MISSIONS).resolve();
    }

    public static Optional<VillagerOffersAttachment> villager(Villager v) {
        return v.getCapability(VILLAGER_OFFERS).resolve();
    }

    private static final class Provider<T> implements ICapabilitySerializable<CompoundTag> {
        private final Capability<T> cap;
        private final T data;
        private final LazyOptional<T> optional;
        private final Function<T, CompoundTag> save;
        private final BiConsumer<T, CompoundTag> load;

        Provider(Capability<T> cap, T data, Function<T, CompoundTag> save, BiConsumer<T, CompoundTag> load) {
            this.cap = cap;
            this.data = data;
            this.optional = LazyOptional.of(() -> data);
            this.save = save;
            this.load = load;
        }

        @Override
        public @NotNull <R> LazyOptional<R> getCapability(@NotNull Capability<R> requested, @Nullable Direction side) {
            return cap.orEmpty(requested, optional);
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider registries) { return save.apply(data); }

        @Override
        public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) { load.accept(data, tag); }
    }
}
