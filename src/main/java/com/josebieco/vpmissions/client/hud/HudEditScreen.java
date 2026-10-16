package com.josebieco.vpmissions.client.hud;

import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.RewardSpec;
import com.josebieco.vpmissions.core.model.Tier;
import com.josebieco.vpmissions.mc.config.VpmClientConfig;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModContainer;
import org.jspecify.annotations.Nullable;

/**
 * Lets the player drag the mission HUD panel (spec 8.1). Shows the real active missions, or three sample rows when
 * there are none. Dropping the panel saves {@link HudLayout#nearestAnchor} plus the {@link HudLayout#offsetFor offset}
 * to the client config. Buttons: Done, Reset (top right, 0, 0), Compact and Title toggles.
 */
public final class HudEditScreen extends Screen {
    private static final int BUTTON_W = 100;
    private static final int BUTTON_H = 20;
    private static final long SAMPLE_NOW = 0L; // the sample deadline is 12000 ticks away: the "less than a day" colour

    private final @Nullable Screen parent;
    private boolean dragging;
    private int grabDx, grabDy; // mouse position inside the panel when the drag started
    private int dragX, dragY;   // panel top-left while dragging

    /** Opens the editor from anywhere on the client; Done / Esc return to {@code parent} (null = the game). */
    public static void open(@Nullable Screen parent) {
        Minecraft.getInstance().gui.setScreen(new HudEditScreen(parent));
    }

    /** Makes the Mods list's Config button open this screen (client only, from the mod constructor). */
    public static void registerConfigScreen(ModContainer container) {
        container.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(HudEditScreen::new));
    }

    public HudEditScreen(@Nullable Screen parent) {
        super(Component.translatable("vpmissions.hud_edit.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - BUTTON_W - 2, right = width / 2 + 2, y = height / 2 - BUTTON_H - 2;
        addRenderableWidget(toggle(left, y, "vpmissions.hud_edit.compact", VpmClientConfig.HUD_COMPACT));
        addRenderableWidget(toggle(right, y, "vpmissions.hud_edit.show_title", VpmClientConfig.HUD_SHOW_TITLE));
        addRenderableWidget(Button.builder(Component.translatable("vpmissions.hud_edit.reset"), b -> reset())
                .bounds(left, y + BUTTON_H + 4, BUTTON_W, BUTTON_H).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(right, y + BUTTON_H + 4, BUTTON_W, BUTTON_H).build());
    }

    private static Button toggle(int x, int y, String key, ForgeConfigSpec.BooleanValue value) {
        Component name = Component.translatable(key);
        return Button.builder(CommonComponents.optionStatus(name, value.get()), b -> {
            value.set(!value.get());
            value.save();
            b.setMessage(CommonComponents.optionStatus(name, value.get()));
        }).bounds(x, y, BUTTON_W, BUTTON_H).build();
    }

    private void reset() {
        dragging = false;
        save(HudAnchor.TOP_RIGHT, 0, 0);
    }

    private static void save(HudAnchor anchor, int offX, int offY) {
        VpmClientConfig.HUD_ANCHOR.set(anchor);
        VpmClientConfig.HUD_OFFSET_X.set(offX);
        VpmClientConfig.HUD_OFFSET_Y.set(offY);
        VpmClientConfig.HUD_ANCHOR.save(); // one save writes the whole client spec
    }

    private MissionHudOverlay.Panel panel() {
        List<MissionInstance> missions = ClientMissionCache.get().active();
        boolean sample = missions.isEmpty() || minecraft.level == null;
        return MissionHudOverlay.layout(font, sample ? sampleMissions() : missions,
                sample ? SAMPLE_NOW : minecraft.level.getGameTime(), VpmClientConfig.HUD_COMPACT.get(),
                VpmClientConfig.HUD_SHOW_TITLE.get(), VpmClientConfig.HUD_MAX_LINES.get());
    }

    /** Where the panel is now: under the mouse while dragging, else where the config puts it. */
    private Rect panelRect(MissionHudOverlay.Panel p) {
        if (dragging) return HudLayout.place(HudAnchor.TOP_LEFT, dragX, dragY, p.w(), p.h(), width, height);
        return HudLayout.place(VpmClientConfig.HUD_ANCHOR.get(), VpmClientConfig.HUD_OFFSET_X.get(),
                VpmClientConfig.HUD_OFFSET_Y.get(), p.w(), p.h(), width, height);
    }

    private static List<MissionInstance> sampleMissions() {
        Issuer board = new Issuer(IssuerType.BOARD, "minecraft:overworld", 0L, null, null, null);
        MissionInstance mine = sample(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 32, 12, board, null);
        MissionInstance collect = sample(ObjectiveKind.COLLECT_ITEM, "minecraft:bread", 8, 8, board, null);
        collect.setStatus(MissionStatus.READY_TO_TURN_IN);
        MissionInstance kill = sample(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, 3, board, 12000L);
        return List.of(mine, collect, kill);
    }

    private static MissionInstance sample(ObjectiveKind kind, String target, int count, int progress, Issuer issuer,
                                          @Nullable Long deadline) {
        MissionInstance m = new MissionInstance(UUID.randomUUID(), "vpmissions:sample",
                new ObjectiveSpec(kind, target, count), Tier.COMMON, new RewardSpec(0, ""), issuer, SAMPLE_NOW,
                deadline);
        m.setProgress(progress);
        return m;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        MissionHudOverlay.Panel p = panel();
        Rect r = panelRect(p);
        MissionHudOverlay.draw(g, minecraft, p, r.x(), r.y());
        g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2,
                dragging || contains(r, mouseX, mouseY) ? 0xFFFFFFFF : 0x80FFFFFF);
        g.centeredText(font, Component.translatable("vpmissions.hud_edit.hint"), width / 2,
                height / 2 - BUTTON_H - 2 - font.lineHeight - 6, 0xFFFFFFFF);
    }

    private static boolean contains(Rect r, double x, double y) {
        return x >= r.x() && x < r.x() + r.w() && y >= r.y() && y < r.y() + r.h();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false; // 26.3: left = 1, not GLFW's 0
        Rect r = panelRect(panel());
        if (!contains(r, event.x(), event.y())) return false;
        dragging = true;
        grabDx = (int) event.x() - r.x();
        grabDy = (int) event.y() - r.y();
        dragX = r.x();
        dragY = r.y();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        dragX = (int) event.x() - grabDx;
        dragY = (int) event.y() - grabDy;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!dragging || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseReleased(event);
        MissionHudOverlay.Panel p = panel();
        Rect r = HudLayout.place(HudAnchor.TOP_LEFT, dragX, dragY, p.w(), p.h(), width, height);
        dragging = false;
        HudAnchor anchor = HudLayout.nearestAnchor(r.x(), r.y(), p.w(), p.h(), width, height);
        HudLayout.Offset o = HudLayout.offsetFor(anchor, r.x(), r.y(), p.w(), p.h(), width, height);
        save(anchor, o.x(), o.y());
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
