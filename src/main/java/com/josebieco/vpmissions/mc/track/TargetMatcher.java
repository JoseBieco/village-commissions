package com.josebieco.vpmissions.mc.track;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * Matches objective targets against game objects. A target is {@code "ns:id"} or a tag {@code "#ns:tag"}; a malformed
 * target matches nothing.
 */
public final class TargetMatcher {
    private TargetMatcher() {}

    public static boolean matchesItem(String target, ItemStack s) {
        if (s.isEmpty()) return false;
        Identifier id = parse(target);
        if (id == null) return false;
        return isTag(target) ? s.is(TagKey.create(Registries.ITEM, id)) : id.equals(BuiltInRegistries.ITEM.getKey(s.getItem()));
    }

    public static boolean matchesBlock(String target, BlockState b) {
        Identifier id = parse(target);
        if (id == null) return false;
        return isTag(target) ? b.is(TagKey.create(Registries.BLOCK, id)) : id.equals(BuiltInRegistries.BLOCK.getKey(b.getBlock()));
    }

    public static boolean matchesEntity(String target, EntityType<?> t) {
        Identifier id = parse(target);
        if (id == null) return false;
        return isTag(target)
                ? BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(t).is(TagKey.create(Registries.ENTITY_TYPE, id))
                : id.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t));
    }

    public static boolean matchesBiome(String target, Holder<Biome> b) {
        Identifier id = parse(target);
        if (id == null) return false;
        return isTag(target) ? b.is(TagKey.create(Registries.BIOME, id)) : b.is(id);
    }

    /** True if {@code p} lies inside a piece (not just the overall bounding box) of the target structure (spec §4). */
    public static boolean insideStructure(String target, ServerLevel l, BlockPos p) {
        Identifier id = parse(target);
        if (id == null) return false;
        if (isTag(target)) return l.structureManager().getStructureWithPieceAt(p, TagKey.create(Registries.STRUCTURE, id)).isValid();
        ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, id);
        return l.structureManager().getStructureWithPieceAt(p, h -> h.is(key)).isValid();
    }

    /**
     * VISIT targets name a biome or a structure. Rule: the target is a structure target iff it names an existing
     * structure id / structure tag and NOT an existing biome id / biome tag; everything else is treated as a biome.
     * (Biome wins a tie; vanilla has no id or tag present in both registries.)
     */
    public static boolean isStructureTarget(String target, RegistryAccess access) {
        Identifier id = parse(target);
        if (id == null) return false;
        return names(access.lookupOrThrow(Registries.STRUCTURE), target, id)
                && !names(access.lookupOrThrow(Registries.BIOME), target, id);
    }

    private static <T> boolean names(Registry<T> registry, String target, Identifier id) {
        return isTag(target) ? registry.get(TagKey.create(registry.key(), id)).isPresent() : registry.containsKey(id);
    }

    private static boolean isTag(String target) {
        return target.startsWith("#");
    }

    private static @Nullable Identifier parse(String target) {
        if (target == null) return null;
        return Identifier.tryParse(isTag(target) ? target.substring(1) : target);
    }
}
