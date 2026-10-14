package com.josebieco.vpmissions.client.toast;

import com.josebieco.vpmissions.client.TargetDisplay;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.Rank;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Mission toast in the advancement toast's sprite and layout (spec §8.2): type line in the advancement title colour,
 * then the mission description (or the new rank). Long bodies fade in after the type line like AdvancementToast.
 * Plays no sound of its own (R22: the server already plays them); only the ToastManager's slide-in/out sounds.
 */
public final class MissionToast implements Toast {
    public enum Type { ACCEPTED, READY, TURNED_IN, EXPIRED, RANK_UP }

    private static final Identifier BACKGROUND_SPRITE = Identifier.withDefaultNamespace("toast/advancement");
    private static final long DISPLAY_TIME = 5000L;
    private static final int TITLE_COLOR = 0xFFFFFF00;     // AdvancementToast task/goal title (-256)
    private static final int RANK_UP_COLOR = 0xFFFF88FF;   // AdvancementToast challenge title (-30465)
    private static final int EXPIRED_COLOR = 0xFFFF5555;   // ChatFormatting.RED

    private final Type type;
    private final ItemStack icon;
    private final Component body;
    private Toast.Visibility wantedVisibility = Toast.Visibility.HIDE;

    private MissionToast(Type type, ItemStack icon, Component body) {
        this.type = type;
        this.icon = icon;
        this.body = body;
    }

    /** ACCEPTED / READY / TURNED_IN / EXPIRED toast of a mission. */
    public static MissionToast of(Type type, MissionInstance mission) {
        return new MissionToast(type, TargetDisplay.icon(mission.getObjective()),
                TargetDisplay.description(mission.getObjective()));
    }

    public static MissionToast rankUp(Rank rank) {
        return new MissionToast(Type.RANK_UP, new ItemStack(Items.EXPERIENCE_BOTTLE),
                Component.translatable("vpmissions.toast.rank_up.body", TargetDisplay.rankName(rank)));
    }

    /** Queues the toast on the game's toast manager. */
    public static void show(MissionToast toast) {
        Minecraft.getInstance().gui.toastManager().addToast(toast);
    }

    @Override
    public Toast.Visibility getWantedVisibility() {
        return wantedVisibility;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs) {
        wantedVisibility = fullyVisibleForMs >= DISPLAY_TIME * manager.getNotificationDisplayTimeMultiplier()
                ? Toast.Visibility.HIDE : Toast.Visibility.SHOW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BACKGROUND_SPRITE, 0, 0, width(), height());
        Component title = Component.translatable("vpmissions.toast." + type.name().toLowerCase(Locale.ROOT));
        int titleColor = switch (type) {
            case RANK_UP -> RANK_UP_COLOR;
            case EXPIRED -> EXPIRED_COLOR;
            default -> TITLE_COLOR;
        };
        List<FormattedCharSequence> lines = font.split(body, 125);
        if (lines.size() <= 1) {
            graphics.text(font, title, 30, 7, titleColor, false);
            if (!lines.isEmpty()) graphics.text(font, lines.getFirst(), 30, 18, -1, false);
        } else if (fullyVisibleForMs < 1500L) {
            int alpha = Mth.floor(Mth.clamp((1500L - fullyVisibleForMs) / 300.0F, 0.0F, 1.0F) * 255.0F);
            graphics.text(font, title, 30, 11, ARGB.color(alpha, titleColor), false);
        } else {
            int alpha = Mth.floor(Mth.clamp((fullyVisibleForMs - 1500L) / 300.0F, 0.0F, 1.0F) * 252.0F);
            int y = height() / 2 - lines.size() * 9 / 2;
            for (FormattedCharSequence line : lines) {
                graphics.text(font, line, 30, y, ARGB.white(alpha), false);
                y += 9;
            }
        }
        graphics.fakeItem(icon, 8, 8);
    }
}
