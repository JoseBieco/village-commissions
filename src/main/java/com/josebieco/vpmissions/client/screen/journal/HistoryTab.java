package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.HistoryFilter;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.RequestHistory;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/**
 * A history tab (Completed, or Cancelled + Expired): pages of {@link HistoryPage#PAGE_SIZE} missions asked from the
 * server with {@link RequestHistory} (the server filters and searches, R8'). Answers for another filter or another
 * query than the last one asked are ignored.
 */
public abstract class HistoryTab extends JournalTab {
    private final HistoryFilter filter;
    private String query = "";
    private @Nullable HistoryPage page;
    /** The decoded entries of {@link #page} (decoded once per page, not per frame). */
    private List<MissionInstance> entries = List.of();
    private boolean loading;

    protected HistoryTab(ClientMissionCache cache, HistoryFilter filter) {
        super(cache);
        this.filter = filter;
    }

    /** Height of one mission row, separator included. */
    protected abstract int rowHeight();

    /** Draws the row's details below its header line, starting at (x, y). */
    protected abstract void extractDetails(GuiGraphicsExtractor g, MissionInstance m, int x, int y, int width,
                                           int mouseX, int mouseY);

    @Override
    public void opened(String query) {
        boolean sameQuery = page != null && this.query.equals(query);
        request(query, sameQuery ? page.page() : 0);
    }

    /**
     * Asks the server for a page; the current one stays visible until the answer arrives. The cache's history slot is
     * cleared first so only an answer that arrives after this request can be adopted (not a page left from an
     * earlier request or journal session).
     */
    public void request(String query, int pageIndex) {
        this.query = query;
        loading = true;
        cache.clearHistory();
        VpmNetwork.sendToServer(new RequestHistory(filter, query, Math.max(0, pageIndex)));
    }

    public void goToPage(int pageIndex) {
        request(query, pageIndex);
    }

    @Override
    public void cacheChanged() {
        cache.history().filter(h -> h.filter() == filter && h.query().equals(query)).ifPresent(h -> {
            if (h == page) return;
            page = h;
            entries = h.entries();
            loading = false;
        });
    }

    /** The page shown (0-based). */
    public int pageIndex() {
        return page == null ? 0 : page.page();
    }

    public int totalPages() {
        return page == null ? 1 : page.totalPages();
    }

    @Override
    public int extractContent(GuiGraphicsExtractor g, int x, int y, int width, int mouseX, int mouseY) {
        if (entries.isEmpty()) {
            String key = page == null || loading ? "vpmissions.journal.loading"
                    : query.isBlank() ? "vpmissions.journal.empty_history" : "vpmissions.journal.no_results";
            int h = 0;
            for (FormattedCharSequence l : font().split(Component.translatable(key), width)) {
                g.text(font(), l, x, y + h, SECONDARY_COLOR, true);
                h += LINE;
            }
            return h;
        }
        int top = y;
        for (MissionInstance m : entries) {
            int ly = header(g, m, x, y, width);
            extractDetails(g, m, x + 20, ly, width - 20, mouseX, mouseY);
            y += rowHeight();
            separator(g, x, y - 4, width);
        }
        return y - top;
    }
}
