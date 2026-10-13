package com.josebieco.vpmissions.mc.track;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.state.MissionService;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.template.MissionTemplate;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.data.Attachments;
import com.josebieco.vpmissions.mc.data.MissionTemplateLoader;
import com.josebieco.vpmissions.mc.data.PlacedBlocksAttachment;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import org.jspecify.annotations.Nullable;

/**
 * Event → objective mapping (spec §4). Every progress change is queued as a delta with
 * {@link ServerMissions#sendDelta}; the READY toast is shown client-side from the delta's statusChanged (ruling R7).
 * Cancellable events are observed by LOWEST-priority listeners that never cancel: they run after the other mods' listeners
 * and are skipped once one of them cancels, so only events that really happen count. (Monitor listeners are not used:
 * in EventBus 7.0.6 they are never invoked on a bus without a regular listener — api-notes §10.) Server only.
 */
public final class ObjectiveTrackers {
    static final int COLLECT_INTERVAL = 20;
    static final int VISIT_INTERVAL = 40;

    private ObjectiveTrackers() {}

    public static void register() {
        BlockEvent.BreakEvent.BUS.addListener(Priority.LOWEST, (BlockEvent.BreakEvent e) -> {
            if (!e.getResult().isDenied()) onBreak(e);
            return false;
        });
        BlockEvent.EntityPlaceEvent.BUS.addListener(Priority.LOWEST, (BlockEvent.EntityPlaceEvent e) -> {
            onPlace(e.getEntity(), List.of(e.getBlockSnapshot()));
            return false;
        });
        BlockEvent.EntityMultiPlaceEvent.BUS.addListener(Priority.LOWEST, (BlockEvent.EntityMultiPlaceEvent e) -> {
            onPlace(e.getEntity(), e.getReplacedBlockSnapshots());
            return false;
        });
        LivingDamageEvent.BUS.addListener(Priority.LOWEST, (LivingDamageEvent e) -> {
            onDamage(e);
            return false;
        });
        LivingDeathEvent.BUS.addListener(Priority.LOWEST, (LivingDeathEvent e) -> {
            onDeath(e);
            return false;
        });
        EntityLeaveLevelEvent.BUS.addListener(e -> {
            // also fires on the client thread in singleplayer: only the server thread may touch the records
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof LivingEntity living) BossParticipation.clear(living);
        });
        PlayerEvent.ItemCraftedEvent.BUS.addListener(e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                ItemStack crafted = e.getCrafting(); // full result count, also per repetition of a shift-click
                add(p, ObjectiveKind.CRAFT_ITEM, m -> TargetMatcher.matchesItem(target(m), crafted) ? crafted.getCount() : 0);
            }
        });
        ItemFishedEvent.BUS.addListener(Priority.LOWEST, (ItemFishedEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                add(p, ObjectiveKind.FISH_ITEM, m -> {
                    int n = 0;
                    for (ItemStack s : e.getDrops()) if (TargetMatcher.matchesItem(target(m), s)) n += s.getCount();
                    return n;
                });
            }
            return false;
        });
        BabyEntitySpawnEvent.BUS.addListener(Priority.LOWEST, (BabyEntitySpawnEvent e) -> {
            if (e.getChild() != null && e.getCausedByPlayer() instanceof ServerPlayer p) {
                EntityType<?> child = e.getChild().getType();
                add(p, ObjectiveKind.BREED_ANIMAL, m -> TargetMatcher.matchesEntity(target(m), child) ? 1 : 0);
            }
            return false;
        });
        TickEvent.PlayerTickEvent.Post.BUS.addListener(e -> {
            if (e.player() instanceof ServerPlayer p) {
                if (p.tickCount % COLLECT_INTERVAL == 0) updateCollect(p);
                if (p.tickCount % VISIT_INTERVAL == 0) updateVisit(p);
            }
        });
    }

    /** COLLECT_ITEM: sets progress to the matching item count in main inventory + hotbar + offhand (no armor, no container contents). */
    public static void updateCollect(ServerPlayer p) {
        set(p, ObjectiveKind.COLLECT_ITEM, m -> {
            int n = 0;
            for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (TargetMatcher.matchesItem(target(m), s)) n += s.getCount();
            ItemStack offhand = p.getOffhandItem();
            if (TargetMatcher.matchesItem(target(m), offhand)) n += offhand.getCount();
            return n;
        });
    }

    /** VISIT: biome id/tag at the player's position, or inside a piece of the target structure (see TargetMatcher). */
    public static void updateVisit(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos pos = p.blockPosition();
        add(p, ObjectiveKind.VISIT, m -> {
            String t = target(m);
            boolean there = TargetMatcher.isStructureTarget(t, level.registryAccess())
                    ? TargetMatcher.insideStructure(t, level, pos)
                    : TargetMatcher.matchesBiome(t, level.getBiome(pos));
            return there ? 1 : 0;
        });
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getPlayer() instanceof ServerPlayer p)) return;
        boolean placedByPlayer = PlacedBlocksAttachment.get(level).remove(e.getPos()); // removed whether or not it counts
        if (placedByPlayer && VpmServerConfig.IGNORE_PLAYER_PLACED.get()) return;
        BlockState state = e.getState();
        add(p, ObjectiveKind.MINE_BLOCK, m -> TargetMatcher.matchesBlock(target(m), state) ? 1 : 0);
    }

    /** Records player-placed positions, only for blocks that are the target of some loaded MINE_BLOCK template. */
    private static void onPlace(@Nullable Entity entity, List<BlockSnapshot> snapshots) {
        if (!(entity instanceof Player)) return;
        for (BlockSnapshot snap : snapshots) {
            if (!(snap.getLevel() instanceof ServerLevel level)) continue;
            if (isMineTemplateTarget(snap.getCurrentBlock())) PlacedBlocksAttachment.get(level).add(snap.getPos());
        }
    }

    /** Uses the loaded templates only for this decision; tracking itself never consults templates (review focus 3). */
    private static boolean isMineTemplateTarget(BlockState state) {
        for (MissionTemplate t : MissionTemplateLoader.current().all()) {
            if (t.kind() == ObjectiveKind.MINE_BLOCK && TargetMatcher.matchesBlock(t.target(), state)) return true;
        }
        return false;
    }

    /** KILL_BOSS participation: record damage by players who have an active KILL_BOSS mission for this entity. */
    private static void onDamage(LivingDamageEvent e) {
        if (!VpmServerConfig.ENABLE_BOSS_MISSIONS.get()) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity().level() instanceof ServerLevel level)) return;
        LivingEntity boss = e.getEntity();
        if (hasActive(p, ObjectiveKind.KILL_BOSS, m -> TargetMatcher.matchesEntity(target(m), boss.getType()))) {
            BossParticipation.recordDamage(boss, p, level.getGameTime());
        }
    }

    private static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        // KILL_ENTITY: final blow by the player, directly or by a projectile they own (getEntity() is the owner).
        // A tamed pet's kill has the pet as getEntity(), so it does not count.
        if (e.getSource().getEntity() instanceof ServerPlayer killer) {
            add(killer, ObjectiveKind.KILL_ENTITY, m -> TargetMatcher.matchesEntity(target(m), dead.getType()) ? 1 : 0);
        }
        if (VpmServerConfig.ENABLE_BOSS_MISSIONS.get()) {
            for (ServerPlayer p : BossParticipation.participants(dead, level.getGameTime(), VpmServerConfig.BOSS_PARTICIPATION_RADIUS.get())) {
                add(p, ObjectiveKind.KILL_BOSS, m -> TargetMatcher.matchesEntity(target(m), dead.getType()) ? 1 : 0);
            }
        }
        BossParticipation.clear(dead);
    }

    // --- progress helpers ---

    private static String target(MissionInstance m) {
        return m.getObjective().target();
    }

    /** Cumulative: adds the computed amount (if > 0) to every ACTIVE mission of the kind and queues the deltas. */
    private static void add(ServerPlayer p, ObjectiveKind kind, ToIntFunction<MissionInstance> amount) {
        PlayerMissionState state = stateOf(p);
        if (state == null) return;
        MissionService service = null;
        for (MissionInstance m : List.copyOf(state.active())) {
            if (m.getObjective().kind() != kind || m.getStatus() != MissionStatus.ACTIVE) continue;
            int n = amount.applyAsInt(m);
            if (n <= 0) continue;
            if (service == null) service = ServerMissions.service();
            service.addProgress(state, m.getId(), n).ifPresent(c -> ServerMissions.sendDelta(p, c));
        }
    }

    /** Absolute: sets every mission of the kind to the computed value; only real changes produce deltas. */
    private static void set(ServerPlayer p, ObjectiveKind kind, ToIntFunction<MissionInstance> value) {
        PlayerMissionState state = stateOf(p);
        if (state == null) return;
        MissionService service = null;
        for (MissionInstance m : List.copyOf(state.active())) {
            if (m.getObjective().kind() != kind) continue;
            if (service == null) service = ServerMissions.service();
            service.setProgress(state, m.getId(), value.applyAsInt(m)).ifPresent(c -> ServerMissions.sendDelta(p, c));
        }
    }

    private static boolean hasActive(ServerPlayer p, ObjectiveKind kind, Predicate<MissionInstance> matches) {
        PlayerMissionState state = stateOf(p);
        if (state == null) return false;
        for (MissionInstance m : state.active()) {
            if (m.getObjective().kind() == kind && m.getStatus() == MissionStatus.ACTIVE && matches.test(m)) return true;
        }
        return false;
    }

    private static @Nullable PlayerMissionState stateOf(ServerPlayer p) {
        return Attachments.player(p).isPresent() ? ServerMissions.state(p) : null;
    }
}
