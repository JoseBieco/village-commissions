package com.josebieco.vpmissions.mc.worldgen;

import com.josebieco.vpmissions.VpMissions;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * Puts mission boards in vanilla villages (ruling R11, docs/api-notes.md §15). Forge 66 has no pool API, so at server
 * start the slot piece {@code vpmissions:village/<type>/mission_board_slot} is appended by reflection to the private
 * {@code templates} list (the weighted list jigsaw generation draws from) of each {@code minecraft:village/<type>/houses}
 * pool. The village centre has no decoration jigsaw, so the houses pools (fed by the streets around the centre) are
 * the target. The slot attaches to a street like a house and draws from the datapack pool
 * {@code vpmissions:village/<type>/mission_board} (board piece or nothing); that pool's weights bring the average down
 * to about one board per village, which a whole-number weight in the houses pool cannot do.
 * <p>Injection is idempotent per pool instance (a pool that already holds the slot is skipped), so a second call for
 * the same server is harmless; a new world load gets new pool instances and is injected again. Worldgen pools are
 * not reloaded by {@code /reload}. Any failure logs one WARN and generation continues without boards.
 */
public final class VillageBoardInjector {
    /** Village types whose {@code minecraft:village/<type>/houses} pool receives the board. */
    public static final List<String> VILLAGE_TYPES = List.of("plains", "desert", "savanna", "taiga", "snowy");
    /** Copies of the slot added per houses pool; the board pools then tune the rate (see docs/api-notes.md §15). */
    public static final int WEIGHT = 1;

    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private VillageBoardInjector() {}

    public static void register() {
        ServerAboutToStartEvent.BUS.addListener(e -> inject(e.getServer()));
    }

    public static Identifier housesPool(String type) {
        return Identifier.withDefaultNamespace("village/" + type + "/houses");
    }

    /** The piece added to the houses pool: a street entrance plus a jigsaw into {@link #boardPool}. */
    public static Identifier slotPiece(String type) {
        return Identifier.fromNamespaceAndPath(VpMissions.MODID, "village/" + type + "/mission_board_slot");
    }

    /** Datapack pool drawn by the slot: the board piece or nothing (its weights set how often a slot gets a board). */
    public static Identifier boardPool(String type) {
        return Identifier.fromNamespaceAndPath(VpMissions.MODID, "village/" + type + "/mission_board");
    }

    /** The board on its log post. */
    public static Identifier boardPiece(String type) {
        return Identifier.fromNamespaceAndPath(VpMissions.MODID, "village/" + type + "/mission_board");
    }

    /** Injects the board into every village houses pool of this server. Never throws. */
    public static void inject(MinecraftServer server) {
        try {
            Field field = ObfuscationReflectionHelper.findField(StructureTemplatePool.class, "templates");
            for (String type : VILLAGE_TYPES) {
                StructureTemplatePool pool = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getValue(housesPool(type));
                if (pool == null) {
                    warnOnce("village pool " + housesPool(type) + " not found", null);
                    continue;
                }
                List<StructurePoolElement> templates = templates(field, pool);
                if (count(templates, slotPiece(type)) > 0) continue; // already injected into this pool instance
                StructurePoolElement element = StructurePoolElement.single(slotPiece(type).toString())
                        .apply(StructureTemplatePool.Projection.RIGID);
                for (int i = 0; i < WEIGHT; i++) templates.add(element);
            }
        } catch (Exception | LinkageError e) {
            warnOnce("could not add the mission board to village pools; villages will generate without it", e);
        }
    }

    /** How many copies of {@code piece} the pool's weighted list holds (0 if the list cannot be read). */
    public static int copiesOf(StructureTemplatePool pool, Identifier piece) {
        try {
            return count(templates(ObfuscationReflectionHelper.findField(StructureTemplatePool.class, "templates"), pool), piece);
        } catch (Exception e) {
            return 0;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<StructurePoolElement> templates(Field field, StructureTemplatePool pool) throws IllegalAccessException {
        return (List<StructurePoolElement>) field.get(pool);
    }

    private static int count(List<StructurePoolElement> templates, Identifier piece) {
        int n = 0;
        for (StructurePoolElement e : templates) {
            if (e instanceof SinglePoolElement single && isPiece(single, piece)) n++;
        }
        return n;
    }

    private static boolean isPiece(SinglePoolElement element, Identifier piece) {
        try {
            return piece.equals(element.getTemplateLocation());
        } catch (RuntimeException notAFileTemplate) { // inline (Either.right) templates have no location
            return false;
        }
    }

    private static void warnOnce(String message, Throwable cause) {
        if (WARNED.compareAndSet(false, true)) VpMissions.LOGGER.warn("Vanilla Plus Missions: {}", message, cause);
    }
}
