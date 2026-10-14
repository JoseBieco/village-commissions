package com.josebieco.vpmissions.client.screen;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.client.VpmKeybinds;
import com.josebieco.vpmissions.client.hud.HudEditScreen;
import com.josebieco.vpmissions.client.screen.journal.ActiveTab;
import com.josebieco.vpmissions.client.screen.journal.ClosedTab;
import com.josebieco.vpmissions.client.screen.journal.CompletedTab;
import com.josebieco.vpmissions.client.screen.journal.HistoryTab;
import com.josebieco.vpmissions.client.screen.journal.JournalTab;
import com.josebieco.vpmissions.client.screen.journal.SearchDebounce;
import com.josebieco.vpmissions.client.screen.journal.StatsTab;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The Mission Journal (spec §8.4), opened with the journal key ({@code J}): the Advancements window with side tabs
 * (Active · Completed · Cancelled/Expired · Statistics). The content area scrolls with the mouse wheel. History
 * tabs add a creative-style search box in the title bar (searched 300 ms after the last keystroke) and page
 * buttons below the window; "Edit HUD" opens the HUD editor and returns here.
 */
public final class JournalScreen extends Screen {
    private static final Identifier WINDOW = Identifier.withDefaultNamespace("textures/gui/advancements/window.png");
    private static final Identifier TILE = Identifier.withDefaultNamespace("textures/gui/advancements/backgrounds/stone.png");
    private static final Identifier TEXT_FIELD = Identifier.withDefaultNamespace("widget/text_field");
    private static final AdvancementTabType TAB_TYPE = AdvancementTabType.LEFT;

    private static final int WINDOW_WIDTH = 252;
    private static final int WINDOW_HEIGHT = 140;
    private static final int INSIDE_X = 9;
    private static final int INSIDE_Y = 18;
    private static final int INSIDE_WIDTH = 234;
    private static final int INSIDE_HEIGHT = 113;
    private static final int PADDING = 4;
    private static final int TITLE_COLOR = 0xFF404040;
    /** Darkens the stone tiles so white text stays readable. */
    private static final int INSIDE_SHADE = 0xA0000000;
    private static final int SCROLLBAR_COLOR = 0x80FFFFFF;
    private static final int SEARCH_X = 144;
    private static final int SEARCH_Y = 4;
    private static final int SEARCH_WIDTH = 100;
    private static final int SEARCH_HEIGHT = 12;
    private static final int FOOTER_GAP = 4;
    private static final int BUTTON_HEIGHT = 20;
    private static final int PAGE_BUTTON_WIDTH = 20;
    private static final int PAGE_LABEL_WIDTH = 60;
    private static final int EDIT_HUD_WIDTH = 100;
    private static final int SCROLL_STEP = 16;

    /** The tab shown when the journal is opened again. */
    private static int lastTab;

    private final ClientMissionCache cache;
    private final List<JournalTab> tabs;
    private final SearchDebounce debounce = new SearchDebounce();
    private int selected;
    private int scroll;
    private int contentHeight;
    private String query = "";
    private @Nullable Runnable unsubscribe;
    private @Nullable EditBox searchBox;
    private @Nullable Button prevButton;
    private @Nullable Button nextButton;
    private int left;
    private int top;

    public JournalScreen(ClientMissionCache cache) {
        super(Component.translatable("vpmissions.journal.title"));
        this.cache = cache;
        this.tabs = List.of(new ActiveTab(cache, this), new CompletedTab(cache), new ClosedTab(cache), new StatsTab(cache));
        this.selected = Mth.clamp(lastTab, 0, tabs.size() - 1);
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new JournalScreen(ClientMissionCache.get()));
    }

    private JournalTab tab() {
        return tabs.get(selected);
    }

    // ---- lifecycle ----

    @Override
    protected void init() {
        left = (width - WINDOW_WIDTH) / 2;
        top = (height - WINDOW_HEIGHT - FOOTER_GAP - BUTTON_HEIGHT) / 2;
        EditBox box = new EditBox(font, left + SEARCH_X + 3, top + SEARCH_Y + 2, SEARCH_WIDTH - 6, 9,
                Component.translatable("vpmissions.journal.search"));
        box.setMaxLength(50);
        box.setBordered(false);
        box.setTextColor(-1);
        box.setHint(Component.translatable("vpmissions.journal.search").withStyle(EditBox.SEARCH_HINT_STYLE));
        box.setValue(query);
        box.setResponder(this::queryChanged);
        searchBox = addRenderableWidget(box);

        int footerY = top + WINDOW_HEIGHT + FOOTER_GAP;
        prevButton = addRenderableWidget(Button.builder(Component.literal("<"), b -> turnPage(-1))
                .bounds(left, footerY, PAGE_BUTTON_WIDTH, BUTTON_HEIGHT).build());
        nextButton = addRenderableWidget(Button.builder(Component.literal(">"), b -> turnPage(1))
                .bounds(left + PAGE_BUTTON_WIDTH + PAGE_LABEL_WIDTH, footerY, PAGE_BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("vpmissions.journal.edit_hud"), b -> HudEditScreen.open(this))
                .bounds(left + WINDOW_WIDTH - EDIT_HUD_WIDTH, footerY, EDIT_HUD_WIDTH, BUTTON_HEIGHT).build());
        updateWidgets();
    }

    /** Runs before {@link #init()}, also when coming back from the confirm / HUD editor screens: refreshes the tab. */
    @Override
    public void added() {
        super.added();
        if (unsubscribe == null) unsubscribe = cache.onChange(this::cacheChanged);
        tab().opened(query);
    }

    @Override
    public void removed() {
        if (unsubscribe != null) {
            unsubscribe.run();
            unsubscribe = null;
        }
        debounce.cancel();
        super.removed();
    }

    private void cacheChanged() {
        for (JournalTab t : tabs) t.cacheChanged();
        updateWidgets();
    }

    @Override
    public void tick() {
        debounce.tick().ifPresent(q -> {
            if (tab() instanceof HistoryTab history) {
                scroll = 0;
                history.request(q, 0);
                updateWidgets();
            }
        });
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void select(int index) {
        if (index == selected) return;
        selected = index;
        lastTab = index;
        scroll = 0;
        tab().opened(query);
        updateWidgets();
    }

    private void queryChanged(String value) {
        query = value;
        debounce.changed(value);
    }

    private void turnPage(int delta) {
        if (tab() instanceof HistoryTab history) {
            scroll = 0;
            history.goToPage(history.pageIndex() + delta);
        }
    }

    private void updateWidgets() {
        if (searchBox == null || prevButton == null || nextButton == null) return;
        boolean history = tab() instanceof HistoryTab;
        searchBox.setVisible(history);
        if (!history) searchBox.setFocused(false);
        prevButton.visible = history;
        nextButton.visible = history;
        if (tab() instanceof HistoryTab h) {
            prevButton.active = h.pageIndex() > 0;
            nextButton.active = h.pageIndex() < h.totalPages() - 1;
        }
    }

    // ---- input ----

    private boolean inContent(double x, double y) {
        return x >= left + INSIDE_X && x < left + INSIDE_X + INSIDE_WIDTH && y >= top + INSIDE_Y && y < top + INSIDE_Y + INSIDE_HEIGHT;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searchBox != null && searchBox.isVisible() && searchBox.isFocused() && !event.isEscape()) {
            if (searchBox.keyPressed(event) || searchBox.capturesInput()) return true;
        }
        if (VpmKeybinds.OPEN_JOURNAL.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int i = 0; i < tabs.size(); i++) {
            if (TAB_TYPE.isMouseOver(left, top, i, event.x(), event.y())) {
                if (i != selected) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                select(i);
                return true;
            }
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        return inContent(event.x(), event.y()) && tab().mouseClicked(event.x(), event.y());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (super.mouseScrolled(x, y, scrollX, scrollY)) return true;
        scroll = clampScroll(scroll - (int) (scrollY * SCROLL_STEP));
        return true;
    }

    private int clampScroll(int value) {
        return Mth.clamp(value, 0, Math.max(0, contentHeight - INSIDE_HEIGHT));
    }

    // ---- drawing ----

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int ix = left + INSIDE_X, iy = top + INSIDE_Y;
        g.enableScissor(ix, iy, ix + INSIDE_WIDTH, iy + INSIDE_HEIGHT);
        for (int tx = 0; tx < INSIDE_WIDTH; tx += 16) {
            for (int ty = 0; ty < INSIDE_HEIGHT; ty += 16) {
                g.blit(RenderPipelines.GUI_TEXTURED, TILE, ix + tx, iy + ty, 0.0F, 0.0F, 16, 16, 16, 16);
            }
        }
        g.fill(ix, iy, ix + INSIDE_WIDTH, iy + INSIDE_HEIGHT, INSIDE_SHADE);
        g.disableScissor();
        g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, left, top, 0.0F, 0.0F, WINDOW_WIDTH, WINDOW_HEIGHT, 256, 256);
        for (int i = 0; i < tabs.size(); i++) {
            TAB_TYPE.extractRenderState(g, left + TAB_TYPE.getX(i), top + TAB_TYPE.getY(i), i == selected, i);
            TAB_TYPE.extractIcon(g, left, top, i, tabs.get(i).icon());
        }
        if (tab() instanceof HistoryTab) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, TEXT_FIELD, left + SEARCH_X, top + SEARCH_Y, SEARCH_WIDTH, SEARCH_HEIGHT);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        JournalTab tab = tab();
        int titleWidth = (tab instanceof HistoryTab ? SEARCH_X - 4 : WINDOW_WIDTH - 8) - 8;
        g.text(font, fitTitle(tab.title(), titleWidth), left + 8, top + 6, TITLE_COLOR, false);

        int ix = left + INSIDE_X, iy = top + INSIDE_Y;
        boolean hover = inContent(mouseX, mouseY);
        scroll = clampScroll(scroll);
        g.enableScissor(ix, iy, ix + INSIDE_WIDTH, iy + INSIDE_HEIGHT);
        contentHeight = tab.extractContent(g, ix + PADDING, iy + PADDING - scroll, INSIDE_WIDTH - 2 * PADDING - 2,
                hover ? mouseX : -1, hover ? mouseY : -1) + 2 * PADDING;
        g.disableScissor();
        if (contentHeight > INSIDE_HEIGHT) {
            int barHeight = Math.max(8, INSIDE_HEIGHT * INSIDE_HEIGHT / contentHeight);
            int barY = iy + (INSIDE_HEIGHT - barHeight) * clampScroll(scroll) / (contentHeight - INSIDE_HEIGHT);
            g.fill(ix + INSIDE_WIDTH - 2, barY, ix + INSIDE_WIDTH, barY + barHeight, SCROLLBAR_COLOR);
        }

        if (tab instanceof HistoryTab h) {
            Component page = Component.translatable("vpmissions.journal.page", h.pageIndex() + 1, h.totalPages());
            g.centeredText(font, page, left + PAGE_BUTTON_WIDTH + PAGE_LABEL_WIDTH / 2,
                    top + WINDOW_HEIGHT + FOOTER_GAP + (BUTTON_HEIGHT - 8) / 2, -1);
        }
        for (int i = 0; i < tabs.size(); i++) {
            if (TAB_TYPE.isMouseOver(left, top, i, mouseX, mouseY)) g.setTooltipForNextFrame(font, tabs.get(i).title(), mouseX, mouseY);
        }
    }

    private FormattedCharSequence fitTitle(Component text, int width) {
        if (font.width(text) <= width) return text.getVisualOrderText();
        FormattedText head = font.substrByWidth(text, width - font.width(CommonComponents.ELLIPSIS));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, CommonComponents.ELLIPSIS));
    }
}
