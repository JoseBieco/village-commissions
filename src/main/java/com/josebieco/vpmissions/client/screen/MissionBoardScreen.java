package com.josebieco.vpmissions.client.screen;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.client.ClientText;
import com.josebieco.vpmissions.client.TargetDisplay;
import com.josebieco.vpmissions.client.screen.BoardModel.HeaderRow;
import com.josebieco.vpmissions.client.screen.BoardModel.OfferRow;
import com.josebieco.vpmissions.client.screen.BoardModel.Row;
import com.josebieco.vpmissions.client.screen.BoardModel.TurnInRow;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.reward.RewardCalculator;
import com.josebieco.vpmissions.core.state.AcceptResult;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.AcceptOffer;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.TurnIn;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The board / villager screen (spec §8.3): the villager trade screen layout with the offers (and the "Turn in"
 * section) on the left and the selected entry's details on the right. Opened by the server's
 * {@link OpenBoardScreen}; a later one for the same issuer refreshes it in place (R17). Accept / Turn in only send
 * the request: the screen changes when the server's refreshed payload and mission sync arrive.
 */
public final class MissionBoardScreen extends Screen {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/villager.png");
    private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/villager/scroller");
    private static final Identifier SCROLLER_DISABLED = Identifier.withDefaultNamespace("container/villager/scroller_disabled");
    private static final Identifier ROW = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier ROW_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier LOCK = Identifier.withDefaultNamespace("container/cartography_table/locked");
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");

    private static final int IMAGE_WIDTH = 276;
    private static final int IMAGE_HEIGHT = 166;
    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int LABEL_COLOR = 0xFF404040;
    private static final int PANEL_COLOR = 0xFFC6C6C6;
    private static final int HINT_COLOR = 0xFFA0A0A0;
    private static final int VISIBLE_ROWS = 7;
    private static final int ROW_X = 5;
    private static final int ROW_Y = 18;
    private static final int ROW_WIDTH = 88;
    private static final int ROW_HEIGHT = 20;
    private static final int SCROLLER_X = 94;
    private static final int SCROLLER_WIDTH = 6;
    private static final int SCROLLER_HEIGHT = 27;
    private static final int SCROLL_BAR_HEIGHT = 139;
    private static final int DETAILS_X = 107;
    private static final int DETAILS_WIDTH = 162;
    private static final int LOOT_LABEL_Y = 90;
    private static final int LOOT_COLUMNS = 9;
    private static final int LOOT_ROWS = 2;
    private static final int BUTTON_Y = 140;
    private static final int BUTTON_WIDTH = 78;
    /** Ticks the clicked action button stays disabled while the server answers (prevents double sends). */
    private static final int PENDING_TICKS = 20;

    private final ClientMissionCache cache;
    private Issuer issuer;
    private List<MissionOffer> offers;
    private List<UUID> turnInIds;
    private List<List<String>> loot;
    private double xpMultiplier;
    private List<Row> rows = List.of();
    private int selected = -1;
    private int scroll;
    private boolean dragging;
    private int pendingTicks;
    private @Nullable Runnable unsubscribe;
    private @Nullable Button acceptButton;
    private @Nullable Button turnInButton;
    private int left;
    private int top;

    public MissionBoardScreen(OpenBoardScreen msg, ClientMissionCache cache) {
        super(TargetDisplay.issuerName(msg.issuer()));
        this.cache = cache;
        this.issuer = msg.issuer();
        this.offers = msg.offers();
        this.turnInIds = msg.turnInIds();
        this.loot = msg.lootItems();
        this.xpMultiplier = msg.xpMultiplier();
        rebuildRows();
    }

    /** True if the payload is for the issuer this screen shows (a refresh, R17). */
    public boolean shows(OpenBoardScreen msg) {
        return BoardModel.sameIssuer(issuer, msg.issuer());
    }

    /** Applies a newer payload for the same issuer, keeping the selection and scroll where possible. */
    public void refresh(OpenBoardScreen msg) {
        issuer = msg.issuer();
        offers = msg.offers();
        turnInIds = msg.turnInIds();
        loot = msg.lootItems();
        xpMultiplier = msg.xpMultiplier();
        pendingTicks = 0;
        rebuildRows();
    }

    // ---- state ----

    /** Rebuilds the rows from the payload and the live mission cache, keeping the selected entry (R17). */
    private void rebuildRows() {
        UUID previous = selectedRow() == null ? null : BoardModel.key(selectedRow());
        rows = BoardModel.rows(offers, loot, turnInIds, cache.active());
        selected = BoardModel.reselect(rows, previous, selected);
        scroll = BoardModel.clampScroll(scroll, rows.size(), VISIBLE_ROWS);
        scroll = BoardModel.scrollToShow(scroll, selected, rows.size(), VISIBLE_ROWS);
        updateButtons();
    }

    private @Nullable Row selectedRow() {
        return selected >= 0 && selected < rows.size() ? rows.get(selected) : null;
    }

    private void select(int index) {
        if (index < 0 || index >= rows.size() || !BoardModel.selectable(rows.get(index))) return;
        selected = index;
        updateButtons();
    }

    private void updateButtons() {
        if (acceptButton == null || turnInButton == null) return;
        Row row = selectedRow();
        boolean idle = pendingTicks == 0;

        acceptButton.active = false;
        acceptButton.setTooltip(null);
        if (row instanceof OfferRow o) {
            AcceptResult r = BoardModel.acceptState(o.offer(), cache.active(), cache.rankPoints());
            acceptButton.active = idle && r == AcceptResult.OK;
            switch (r) {
                case NO_SLOT -> acceptButton.setTooltip(Tooltip.create(Component.translatable("vpmissions.msg.no_slot")));
                case RANK_TOO_LOW -> acceptButton.setTooltip(Tooltip.create(requiresRank(o.offer())));
                case ALREADY_ACTIVE -> acceptButton.setTooltip(Tooltip.create(Component.translatable("vpmissions.msg.already_active")));
                case OK -> {}
            }
        }

        turnInButton.active = false;
        turnInButton.setTooltip(null);
        if (row instanceof TurnInRow t) {
            MissionInstance m = t.mission();
            boolean ready = m.getStatus() == MissionStatus.READY_TO_TURN_IN;
            turnInButton.active = idle && ready;
            if (!ready) {
                turnInButton.setTooltip(Tooltip.create(Component.translatable("vpmissions.board.not_ready",
                        m.getProgress(), m.getObjective().count())));
            }
        }
    }

    private static Component requiresRank(MissionOffer offer) {
        return Component.translatable("vpmissions.board.requires_rank", TargetDisplay.rankName(offer.requiredRank()))
                .withStyle(ChatFormatting.RED);
    }

    private boolean locked(MissionOffer offer) {
        return offer.requiredRank().compareTo(cache.rank()) > 0;
    }

    // ---- lifecycle ----

    @Override
    protected void init() {
        left = (width - IMAGE_WIDTH) / 2;
        top = (height - IMAGE_HEIGHT) / 2;
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            addRenderableWidget(new RowButton(left + ROW_X, top + ROW_Y + i * ROW_HEIGHT, i));
        }
        acceptButton = addRenderableWidget(Button.builder(Component.translatable("vpmissions.board.accept"), b -> accept())
                .bounds(left + DETAILS_X - 1, top + BUTTON_Y, BUTTON_WIDTH, 20).build());
        turnInButton = addRenderableWidget(Button.builder(Component.translatable("vpmissions.board.turn_in"), b -> turnIn())
                .bounds(left + DETAILS_X + BUTTON_WIDTH + 5, top + BUTTON_Y, BUTTON_WIDTH, 20).build());
        updateButtons();
    }

    @Override
    public void added() {
        super.added();
        if (unsubscribe == null) unsubscribe = cache.onChange(this::rebuildRows);
    }

    @Override
    public void removed() {
        if (unsubscribe != null) {
            unsubscribe.run();
            unsubscribe = null;
        }
        super.removed();
    }

    @Override
    public void tick() {
        if (pendingTicks > 0 && --pendingTicks == 0) updateButtons();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void accept() {
        if (selectedRow() instanceof OfferRow o) {
            VpmNetwork.sendToServer(AcceptOffer.of(issuer, o.offer().offerId()));
            pendingTicks = PENDING_TICKS;
            updateButtons();
        }
    }

    private void turnIn() {
        if (selectedRow() instanceof TurnInRow t) {
            VpmNetwork.sendToServer(TurnIn.of(t.mission().getId(), issuer));
            pendingTicks = PENDING_TICKS;
            updateButtons();
        }
    }

    // ---- input ----

    private boolean canScroll() {
        return rows.size() > VISIBLE_ROWS;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (super.mouseScrolled(x, y, scrollX, scrollY)) return true;
        if (canScroll()) scroll = BoardModel.clampScroll((int) (scroll - scrollY), rows.size(), VISIBLE_ROWS);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (canScroll() && event.x() > left + SCROLLER_X && event.x() < left + SCROLLER_X + SCROLLER_WIDTH
                && event.y() > top + ROW_Y && event.y() <= top + ROW_Y + SCROLL_BAR_HEIGHT + 1) {
            dragging = true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        int maxScroll = rows.size() - VISIBLE_ROWS;
        float barTop = top + ROW_Y;
        float f = ((float) event.y() - barTop - SCROLLER_HEIGHT / 2.0F) / (SCROLL_BAR_HEIGHT - SCROLLER_HEIGHT);
        scroll = BoardModel.clampScroll((int) (f * maxScroll + 0.5F), rows.size(), VISIBLE_ROWS);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    // ---- drawing ----

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, left, top, 0.0F, 0.0F, IMAGE_WIDTH, IMAGE_HEIGHT, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        // The trade and inventory slots of the texture are not used: cover them with the panel color.
        g.fill(left + 101, top + 14, left + 273, top + 163, PANEL_COLOR);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        Component offersLabel = Component.translatable("vpmissions.board.offers");
        g.text(font, offersLabel, left + ROW_X + 44 - font.width(offersLabel) / 2, top + 6, LABEL_COLOR, false);
        // a villager's custom name can be long: keep the title inside the details panel
        FormattedCharSequence shownTitle = ClientText.fit(font, title, DETAILS_WIDTH);
        g.text(font, shownTitle, left + 49 + IMAGE_WIDTH / 2 - font.width(shownTitle) / 2, top + 6, LABEL_COLOR, false);
        extractScroller(g);
        if (issuer.type() == IssuerType.BOARD) extractVillagerHint(g);
        Row row = selectedRow();
        switch (row) {
            case OfferRow o -> extractOffer(g, o, mouseX, mouseY);
            case TurnInRow t -> extractTurnIn(g, t.mission());
            case null, default -> {
                if (rows.isEmpty()) {
                    int y = top + 20;
                    for (FormattedCharSequence line : font.split(Component.translatable("vpmissions.board.empty"), DETAILS_WIDTH)) {
                        g.text(font, line, left + DETAILS_X, y, LABEL_COLOR, false);
                        y += 10;
                    }
                }
            }
        }
    }

    /** Below the panel on a board: how to open a villager's missions (Shift + right-click, otherwise undiscoverable). */
    private void extractVillagerHint(GuiGraphicsExtractor g) {
        int y = top + IMAGE_HEIGHT + 4;
        for (FormattedCharSequence line : font.split(Component.translatable("vpmissions.hint.villager_missions"), IMAGE_WIDTH)) {
            g.text(font, line, left + (IMAGE_WIDTH - font.width(line)) / 2, y, HINT_COLOR, true);
            y += 10;
        }
    }

    private void extractScroller(GuiGraphicsExtractor g) {
        int x = left + SCROLLER_X;
        if (!canScroll()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER_DISABLED, x, top + ROW_Y, SCROLLER_WIDTH, SCROLLER_HEIGHT);
            return;
        }
        int maxScroll = rows.size() - VISIBLE_ROWS;
        int y = top + ROW_Y + (SCROLL_BAR_HEIGHT - SCROLLER_HEIGHT + 1) * scroll / maxScroll; // 0..113 like MerchantScreen
        g.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER, x, y, SCROLLER_WIDTH, SCROLLER_HEIGHT);
    }

    /** Draws the wrapped description (at most two lines) and returns the y below it. */
    private int extractDescription(GuiGraphicsExtractor g, ObjectiveSpec objective, int y) {
        List<FormattedCharSequence> lines = font.split(TargetDisplay.description(objective), DETAILS_WIDTH);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.text(font, lines.get(i), left + DETAILS_X, y, LABEL_COLOR, false);
            y += 10;
        }
        return y + 2;
    }

    /** "Tier:" in the label color and the tier name in its color (with shadow, readable on the light panel). */
    private int extractTier(GuiGraphicsExtractor g, Component tierName, int y) {
        Component label = Component.translatable("vpmissions.board.tier");
        g.text(font, label, left + DETAILS_X, y, LABEL_COLOR, false);
        g.text(font, tierName, left + DETAILS_X + font.width(label) + 4, y, -1, true);
        return y + 10;
    }

    private int line(GuiGraphicsExtractor g, Component text, int y) {
        g.text(font, text, left + DETAILS_X, y, LABEL_COLOR, false);
        return y + 10;
    }

    private void extractOffer(GuiGraphicsExtractor g, OfferRow row, int mouseX, int mouseY) {
        MissionOffer o = row.offer();
        int y = extractDescription(g, o.objective(), top + 18);
        y = extractTier(g, TargetDisplay.tierName(o.tier()), y);
        long days = BoardModel.days(o.timeLimitTicks());
        y = line(g, days == 0 ? Component.translatable("vpmissions.board.no_time_limit")
                : Component.translatable(days == 1 ? "vpmissions.board.deadline_day" : "vpmissions.board.deadline_days", days), y);
        y = line(g, Component.translatable("vpmissions.board.xp", RewardCalculator.finalXp(o.reward().xp(), xpMultiplier)), y);
        if (locked(o)) {
            g.text(font, requiresRank(o), left + DETAILS_X, y, -1, true);
        }

        List<ItemStack> stacks = new ArrayList<>();
        for (String id : row.loot()) {
            Identifier itemId = Identifier.tryParse(id);
            if (itemId != null) BuiltInRegistries.ITEM.getOptional(itemId).map(ItemStack::new).ifPresent(stacks::add);
        }
        if (stacks.isEmpty()) return;
        Component label = Component.translatable("vpmissions.board.possible_rewards");
        g.text(font, label, left + DETAILS_X, top + LOOT_LABEL_Y, LABEL_COLOR, false);
        int shown = Math.min(stacks.size(), LOOT_COLUMNS * LOOT_ROWS);
        if (stacks.size() > shown) {
            g.text(font, "+" + (stacks.size() - shown), left + DETAILS_X + font.width(label) + 4, top + LOOT_LABEL_Y, LABEL_COLOR, false);
        }
        for (int i = 0; i < shown; i++) {
            int x = left + DETAILS_X - 1 + (i % LOOT_COLUMNS) * 18;
            int sy = top + LOOT_LABEL_Y + 10 + (i / LOOT_COLUMNS) * 18;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, x, sy, 18, 18);
            ItemStack stack = stacks.get(i);
            g.fakeItem(stack, x + 1, sy + 1);
            if (mouseX >= x && mouseX < x + 18 && mouseY >= sy && mouseY < sy + 18) {
                g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
    }

    private void extractTurnIn(GuiGraphicsExtractor g, MissionInstance m) {
        int y = extractDescription(g, m.getObjective(), top + 18);
        y = extractTier(g, TargetDisplay.tierName(m.getTier()), y);
        y = line(g, Component.translatable("vpmissions.board.progress", m.getProgress(), m.getObjective().count()), y);
        y = line(g, Component.translatable("vpmissions.board.xp", RewardCalculator.finalXp(m.getRewardSpec().xp(), xpMultiplier)), y);
        if (m.getStatus() == MissionStatus.READY_TO_TURN_IN) {
            g.text(font, Component.translatable("vpmissions.board.ready").withStyle(ChatFormatting.GREEN), left + DETAILS_X, y, -1, true);
            y += 10;
        }
        if (m.getIssuer().type() == IssuerType.VILLAGER && issuer.type() == IssuerType.BOARD) {
            y += 2;
            for (FormattedCharSequence l : font.split(Component.translatable("vpmissions.board.villager_gone"), DETAILS_WIDTH)) {
                g.text(font, l, left + DETAILS_X, y, LABEL_COLOR, false);
                y += 10;
            }
        }
    }

    private FormattedCharSequence fit(Component text, int width) {
        FormattedText cut = font.substrByWidth(text, width);
        return Language.getInstance().getVisualOrder(cut);
    }

    /** One of the seven list buttons; shows the row at {@code scroll + index}. */
    private final class RowButton extends AbstractWidget {
        private final int index;

        RowButton(int x, int y, int index) {
            super(x, y, ROW_WIDTH, ROW_HEIGHT, Component.empty());
            this.index = index;
        }

        private @Nullable Row row() {
            int i = scroll + index;
            return i < rows.size() ? rows.get(i) : null;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            Row row = row();
            active = row != null && BoardModel.selectable(row);
            if (row == null) return;
            int x = getX(), y = getY();
            if (row instanceof HeaderRow) {
                Component label = Component.translatable("vpmissions.board.turn_in_section");
                g.text(font, label, x + (getWidth() - font.width(label)) / 2, y + 6, -1, true);
                return;
            }
            boolean isSelected = scroll + index == selected;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, isSelected || isHovered() ? ROW_HIGHLIGHTED : ROW, x, y, getWidth(), getHeight());
            ObjectiveSpec objective;
            Component name;
            boolean lock = false;
            if (row instanceof OfferRow o) {
                objective = o.offer().objective();
                name = TargetDisplay.targetName(objective).copy().withStyle(TargetDisplay.tierColor(o.offer().tier()));
                lock = locked(o.offer());
            } else {
                MissionInstance m = ((TurnInRow) row).mission();
                objective = m.getObjective();
                boolean ready = m.getStatus() == MissionStatus.READY_TO_TURN_IN;
                name = TargetDisplay.targetName(objective).copy().withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.GRAY);
            }
            g.fakeItem(TargetDisplay.icon(objective), x + 2, y + 2);
            int textWidth = getWidth() - 22 - (lock ? 12 : 0);
            g.text(font, fit(name, textWidth), x + 20, y + 6, -1, true);
            if (lock) g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, x + getWidth() - 12, y + 3, 10, 14);
            if (isHovered()) g.setComponentTooltipForNextFrame(font, tooltip(row), mouseX, mouseY);
        }

        private List<Component> tooltip(Row row) {
            List<Component> lines = new ArrayList<>();
            if (row instanceof OfferRow o) {
                lines.add(TargetDisplay.description(o.offer().objective()));
                lines.add(TargetDisplay.tierName(o.offer().tier()));
                if (locked(o.offer())) lines.add(requiresRank(o.offer()));
            } else if (row instanceof TurnInRow t) {
                MissionInstance m = t.mission();
                lines.add(TargetDisplay.description(m.getObjective()));
                lines.add(Component.translatable("vpmissions.board.progress", m.getProgress(), m.getObjective().count())
                        .withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            select(scroll + index);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            Row row = row();
            if (row instanceof OfferRow o) setMessage(TargetDisplay.description(o.offer().objective()));
            else if (row instanceof TurnInRow t) setMessage(TargetDisplay.description(t.mission().getObjective()));
            else setMessage(Component.empty());
            defaultButtonNarrationText(output);
        }
    }
}
