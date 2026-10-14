package com.josebieco.vpmissions.client;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.model.TargetKeys;
import com.josebieco.vpmissions.core.model.Tier;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Client-side display of objectives (board screen, HUD and journal): the target icon, its translated name and the
 * objective description; also issuer, dimension and biome names. Targets are {@code "ns:id"} or tags {@code "#ns:tag"}.
 * Tags and structures are named by the mod's {@link TargetKeys} translations (Minecraft has none); unknown ids and
 * untranslated tags/structures fall back to a readable form of the id.
 *
 * <p>Icons (Task 13): item/block → itself; entity → its spawn egg (none → skeleton skull); biome → compass;
 * structure → filled map; tag → its first element. The client has no structure registry, so a VISIT target is a
 * biome when the synced biome registry names it (id or tag) and a structure otherwise.
 */
public final class TargetDisplay {
    private TargetDisplay() {}

    public static ItemStack icon(ObjectiveSpec o) {
        String target = o.target();
        return switch (o.kind()) {
            case COLLECT_ITEM, CRAFT_ITEM, FISH_ITEM -> first(BuiltInRegistries.ITEM, target)
                    .map(ItemStack::new).orElseGet(() -> new ItemStack(Items.PAPER));
            case MINE_BLOCK -> first(BuiltInRegistries.BLOCK, target)
                    .map(ItemStack::new).filter(s -> !s.isEmpty()).orElseGet(() -> new ItemStack(Items.PAPER));
            case KILL_ENTITY, KILL_BOSS, BREED_ANIMAL -> first(BuiltInRegistries.ENTITY_TYPE, target)
                    .flatMap(SpawnEggItem::byId).map(Holder::value).filter(i -> i instanceof SpawnEggItem)
                    .map(ItemStack::new).orElseGet(() -> new ItemStack(Items.SKELETON_SKULL));
            case VISIT -> new ItemStack(isBiome(target) ? Items.COMPASS : Items.FILLED_MAP);
        };
    }

    /** The translated name of the objective's target. */
    public static Component targetName(ObjectiveSpec o) {
        String target = o.target();
        Identifier id = id(target);
        if (id == null) return Component.literal(target);
        if (isTag(target)) {
            String registry = TargetKeys.tagRegistry(o.kind(), o.kind() == ObjectiveKind.VISIT && isBiome(target));
            return Component.translatableWithFallback(TargetKeys.tag(registry, id.toString()), readable(id));
        }
        return switch (o.kind()) {
            case COLLECT_ITEM, CRAFT_ITEM, FISH_ITEM -> BuiltInRegistries.ITEM.getOptional(id)
                    .<Component>map(i -> new ItemStack(i).getHoverName()).orElseGet(() -> Component.literal(readable(id)));
            case MINE_BLOCK -> BuiltInRegistries.BLOCK.getOptional(id)
                    .<Component>map(Block::getName).orElseGet(() -> Component.literal(readable(id)));
            case KILL_ENTITY, KILL_BOSS, BREED_ANIMAL -> BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                    .map(EntityType::getDescription).orElseGet(() -> Component.literal(readable(id)));
            case VISIT -> isBiome(target)
                    ? Component.translatableWithFallback(Util.makeDescriptionId("biome", id), readable(id))
                    : Component.translatableWithFallback(TargetKeys.structure(id.toString()), readable(id));
        };
    }

    /** "Mine 16 × Iron Ore" etc. ({@code vpmissions.objective.<kind>}, args: count, target name). */
    public static Component description(ObjectiveSpec o) {
        return Component.translatable("vpmissions.objective." + o.kind().id(), o.count(), targetName(o));
    }

    public static ChatFormatting tierColor(Tier tier) {
        return switch (tier) {
            case COMMON -> ChatFormatting.WHITE;
            case UNCOMMON -> ChatFormatting.GREEN;
            case RARE -> ChatFormatting.AQUA;
            case EPIC -> ChatFormatting.LIGHT_PURPLE;
            case LEGENDARY -> ChatFormatting.GOLD;
        };
    }

    /** The tier name in its color. */
    public static Component tierName(Tier tier) {
        return Component.translatable("vpmissions.tier." + tier.id()).withStyle(tierColor(tier));
    }

    public static Component rankName(Rank rank) {
        return Component.translatable("vpmissions.rank." + rank.id());
    }

    /** Board → "Mission Board"; villager → its custom name, else its translated profession. */
    public static Component issuerName(Issuer issuer) {
        if (issuer.type() == IssuerType.BOARD) return Component.translatable("block.vpmissions.mission_board");
        if (issuer.villagerName() != null) return Component.literal(issuer.villagerName());
        Identifier profession = issuer.profession() == null ? null : Identifier.tryParse(issuer.profession());
        if (profession == null) return Component.translatable("entity.minecraft.villager");
        return Component.translatable("entity." + profession.getNamespace() + ".villager." + profession.getPath());
    }

    /** {@code vpmissions.dimension.<ns>.<path>}, falling back to a readable form of the id (modded dimensions). */
    public static Component dimensionName(String dimension) {
        Identifier id = Identifier.tryParse(dimension);
        if (id == null) return Component.literal(dimension);
        return Component.translatableWithFallback(Util.makeDescriptionId("vpmissions.dimension", id), readable(id));
    }

    /** The vanilla biome name ({@code biome.<ns>.<path>}), falling back to a readable form of the id. */
    public static Component biomeName(String biome) {
        Identifier id = Identifier.tryParse(biome);
        if (id == null) return Component.literal(biome);
        return Component.translatableWithFallback(Util.makeDescriptionId("biome", id), readable(id));
    }

    /** The registry entry for an id, or the first element of a tag (tags as synced to the client). */
    private static <T> Optional<T> first(Registry<T> registry, String target) {
        Identifier id = id(target);
        if (id == null) return Optional.empty();
        if (isTag(target)) {
            return registry.get(TagKey.create(registry.key(), id))
                    .flatMap(set -> set.stream().findFirst()).map(Holder::value);
        }
        return registry.getOptional(id);
    }

    private static boolean isBiome(String target) {
        Identifier id = id(target);
        Minecraft mc = Minecraft.getInstance();
        if (id == null || mc.level == null) return false;
        Optional<Registry<Biome>> biomes = mc.level.registryAccess().lookup(Registries.BIOME);
        if (biomes.isEmpty()) return false;
        return isTag(target) ? biomes.get().get(TagKey.create(Registries.BIOME, id)).isPresent()
                : biomes.get().containsKey(id);
    }

    private static boolean isTag(String target) {
        return target.startsWith("#");
    }

    private static @Nullable Identifier id(String target) {
        return Identifier.tryParse(isTag(target) ? target.substring(1) : target);
    }

    /** "minecraft:iron_ores" → "Iron Ores"; "minecraft:village/plains" → "Plains". */
    static String readable(Identifier id) {
        String path = id.getPath();
        String last = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder b = new StringBuilder();
        for (String word : last.split("_")) {
            if (word.isEmpty()) continue;
            if (!b.isEmpty()) b.append(' ');
            b.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return b.isEmpty() ? path : b.toString();
    }
}
