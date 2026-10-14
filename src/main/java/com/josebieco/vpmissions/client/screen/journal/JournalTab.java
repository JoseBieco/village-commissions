package com.josebieco.vpmissions.client.screen.journal;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.client.TargetDisplay;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.Location;
import com.josebieco.vpmissions.core.model.MissionInstance;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * One side tab of the journal. The {@code JournalScreen} draws the window and scrolls the content area; a tab draws
 * its content at a given origin (white text on the dark background) and answers clicks inside it.
 */
public abstract class JournalTab {
    protected static final int LINE = 10;
    protected static final int TEXT_COLOR = -1;
    protected static final int SECONDARY_COLOR = 0xFFAAAAAA;
    private static final int SEPARATOR_COLOR = 0x40FFFFFF;
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");

    protected final Minecraft mc = Minecraft.getInstance();
    protected final ClientMissionCache cache;

    protected JournalTab(ClientMissionCache cache) {
        this.cache = cache;
    }

    public abstract Component title();

    public abstract ItemStack icon();

    /** The tab became visible (also when the journal is reopened on it); {@code query} is the search box text. */
    public void opened(String query) {}

    /** A payload changed the client cache. */
    public void cacheChanged() {}

    /**
     * Draws the content with its top-left at (x, y) (y already scrolled) and returns its total height. The mouse is
     * (-1, -1) when it is outside the visible content area.
     */
    public abstract int extractContent(GuiGraphicsExtractor g, int x, int y, int width, int mouseX, int mouseY);

    /** A click inside the visible content area; true if handled. */
    public boolean mouseClicked(double mouseX, double mouseY) {
        return false;
    }

    // ---- shared drawing ----

    protected Font font() {
        return mc.font;
    }

    /** One line cut to {@code width} with an ellipsis, with shadow. */
    protected void line(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        g.text(font(), fit(text, width), x, y, color, true);
    }

    protected FormattedCharSequence fit(Component text, int width) {
        Font font = font();
        if (font.width(text) <= width) return text.getVisualOrderText();
        FormattedText head = font.substrByWidth(text, Math.max(0, width - font.width(CommonComponents.ELLIPSIS)));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, CommonComponents.ELLIPSIS));
    }

    protected void separator(GuiGraphicsExtractor g, int x, int y, int width) {
        g.fill(x, y, x + width, y + 1, SEPARATOR_COLOR);
    }

    /** A small vanilla-looking button drawn by the tab (it lives inside the scrolled area, so it is not a widget). */
    protected void smallButton(GuiGraphicsExtractor g, Component label, int x, int y, int w, int h, boolean hovered) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, hovered ? BUTTON_HIGHLIGHTED : BUTTON, x, y, w, h);
        g.centeredText(font(), label, x + w / 2, y + (h - 8) / 2, TEXT_COLOR);
    }

    protected static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    protected void playClick() {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /** The target icon and the objective description in the tier color; returns the y of the next line. */
    protected int header(GuiGraphicsExtractor g, MissionInstance m, int x, int y, int width) {
        g.fakeItem(TargetDisplay.icon(m.getObjective()), x, y);
        Component desc = TargetDisplay.description(m.getObjective()).copy().withStyle(TargetDisplay.tierColor(m.getTier()));
        line(g, desc, x + 20, y + 4, width - 20, TEXT_COLOR);
        return y + 18;
    }

    // ---- shared text ----

    protected static Component issuerLine(Issuer issuer) {
        return Component.translatable("vpmissions.journal.issuer", TargetDisplay.issuerName(issuer));
    }

    /** "Origin: Overworld 12, 64, -5" (where the mission was accepted). */
    protected static Component originLine(Issuer issuer) {
        BlockPos p = BlockPos.of(issuer.packedPos());
        return Component.translatable("vpmissions.journal.origin", TargetDisplay.dimensionName(issuer.dimension()),
                p.getX(), p.getY(), p.getZ());
    }

    /** "Where: Overworld 12, 64, -5 · Plains". */
    protected static Component locationLine(Location loc) {
        BlockPos p = BlockPos.of(loc.packedPos());
        return Component.translatable("vpmissions.journal.location", TargetDisplay.dimensionName(loc.dimension()),
                p.getX(), p.getY(), p.getZ(), TargetDisplay.biomeName(loc.biome()));
    }

    /** "Day N" and the real date in the client's language (when known). */
    protected Component closedWhen(MissionInstance m) {
        Long gameTime = m.getClosedAtGameTime();
        Long millis = m.getClosedAtEpochMillis();
        Component day = Component.translatable("vpmissions.journal.day", gameTime == null ? "?" : JournalLogic.gameDay(gameTime));
        if (millis == null) return day;
        Locale locale = mc.getLanguageManager().getJavaLocale();
        String date = JournalLogic.formatDate(millis, locale, java.time.ZoneId.systemDefault());
        return Component.translatable("vpmissions.journal.day_date", day, date);
    }
}
