package com.josebieco.vpmissions.mc.data;

import com.josebieco.vpmissions.VpMissions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Positions of blocks placed by players, per dimension, grouped by chunk. Ruling R10: the spec's "chunk
 * attachment" is a per-dimension SavedData because chunk capabilities do not persist in Forge 66 (api-notes §4).
 * Saved to {@code <world>/dimensions/<ns>/<dim>/data/vpmissions/placed_blocks.dat}.
 */
public final class PlacedBlocksAttachment extends SavedData {
    private record ChunkEntry(long chunk, long[] positions) {
        static final Codec<long[]> LONGS = Codec.LONG_STREAM.xmap(s -> s.toArray(), Arrays::stream);
        static final Codec<ChunkEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("chunk").forGetter(ChunkEntry::chunk),
                LONGS.fieldOf("positions").forGetter(ChunkEntry::positions)
        ).apply(i, ChunkEntry::new));
    }

    public static final Codec<PlacedBlocksAttachment> CODEC = RecordCodecBuilder.create(i -> i.group(
            ChunkEntry.CODEC.listOf().fieldOf("chunks").forGetter(PlacedBlocksAttachment::entries)
    ).apply(i, PlacedBlocksAttachment::new));

    public static final SavedDataType<PlacedBlocksAttachment> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(VpMissions.MODID, "placed_blocks"), PlacedBlocksAttachment::new, CODEC, null);

    private final Long2ObjectMap<LongSet> byChunk = new Long2ObjectOpenHashMap<>();

    public PlacedBlocksAttachment() {}

    private PlacedBlocksAttachment(List<ChunkEntry> entries) {
        for (ChunkEntry e : entries) {
            if (e.positions().length > 0) byChunk.put(e.chunk(), new LongOpenHashSet(e.positions()));
        }
    }

    public static PlacedBlocksAttachment get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** @return true if the position was not tracked yet. */
    public boolean add(BlockPos pos) {
        boolean added = byChunk.computeIfAbsent(ChunkPos.pack(pos), k -> new LongOpenHashSet()).add(pos.asLong());
        if (added) setDirty();
        return added;
    }

    /** @return true if the position was tracked. */
    public boolean remove(BlockPos pos) {
        long chunk = ChunkPos.pack(pos);
        LongSet set = byChunk.get(chunk);
        if (set == null || !set.remove(pos.asLong())) return false;
        if (set.isEmpty()) byChunk.remove(chunk);
        setDirty();
        return true;
    }

    public boolean contains(BlockPos pos) {
        LongSet set = byChunk.get(ChunkPos.pack(pos));
        return set != null && set.contains(pos.asLong());
    }

    private List<ChunkEntry> entries() {
        List<ChunkEntry> out = new ArrayList<>(byChunk.size());
        for (Long2ObjectMap.Entry<LongSet> e : byChunk.long2ObjectEntrySet()) out.add(new ChunkEntry(e.getLongKey(), e.getValue().toLongArray()));
        return out;
    }
}
