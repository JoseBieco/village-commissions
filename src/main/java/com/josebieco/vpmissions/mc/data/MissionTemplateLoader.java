package com.josebieco.vpmissions.mc.data;

import com.google.gson.JsonElement;
import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.template.MissionTemplate;
import com.josebieco.vpmissions.core.template.ParseResult;
import com.josebieco.vpmissions.core.template.TemplateIndex;
import com.josebieco.vpmissions.core.template.TemplateParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;

/**
 * Datapack reload listener for {@code data/<ns>/vpmissions/missions/<path>.json} (template id {@code <ns>:<path>}).
 * Parses off-thread, then swaps the index atomically on the server thread. Invalid files are skipped with a WARN
 * naming the file and the reason (spec §11); we parse ourselves instead of using SimpleJsonResourceReloadListener,
 * which logs at ERROR (api-notes §3).
 */
public final class MissionTemplateLoader extends SimplePreparableReloadListener<TemplateIndex> {
    private static final FileToIdConverter LISTER = FileToIdConverter.json("vpmissions/missions");
    private static volatile TemplateIndex current = TemplateIndex.of(List.of());

    /** The index of the last successful (re)load; empty before the first datapack load. */
    public static TemplateIndex current() { return current; }

    public static void register() {
        AddReloadListenerEvent.BUS.addListener(e -> e.addListener(new MissionTemplateLoader()));
    }

    @Override
    protected TemplateIndex prepare(ResourceManager manager, ProfilerFiller profiler) {
        List<MissionTemplate> templates = new ArrayList<>();
        for (Map.Entry<Identifier, Resource> entry : LISTER.listMatchingResources(manager).entrySet()) {
            Identifier file = entry.getKey();
            String id = LISTER.fileToId(file).toString();
            String where = file + " (pack " + entry.getValue().sourcePackId() + ")";
            JsonElement json;
            try (Reader reader = entry.getValue().openAsReader()) {
                json = StrictJsonParser.parse(reader);
            } catch (Exception e) {
                VpMissions.LOGGER.warn("Ignoring mission template {} from {}: invalid JSON: {}", id, where, e.getMessage());
                continue;
            }
            if (json == null || !json.isJsonObject()) {
                VpMissions.LOGGER.warn("Ignoring mission template {} from {}: not a JSON object", id, where);
                continue;
            }
            switch (TemplateParser.parse(id, json.getAsJsonObject())) {
                case ParseResult.Ok(MissionTemplate t) -> templates.add(t);
                case ParseResult.Error(String badId, String reason) ->
                        VpMissions.LOGGER.warn("Ignoring mission template {} from {}: {}", badId, where, reason);
            }
        }
        return TemplateIndex.of(templates);
    }

    @Override
    protected void apply(TemplateIndex index, ResourceManager manager, ProfilerFiller profiler) {
        current = index;
        VpMissions.LOGGER.info("Loaded {} mission templates", index.size());
    }
}
