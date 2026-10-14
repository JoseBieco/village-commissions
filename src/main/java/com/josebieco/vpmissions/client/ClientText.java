package com.josebieco.vpmissions.client;

import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/** Client text helpers shared by the HUD and the screens. */
public final class ClientText {
    private ClientText() {}

    /** The text in one line of at most {@code width} pixels, ending with "..." when cut. */
    public static FormattedCharSequence fit(Font font, Component text, int width) {
        if (font.width(text) <= width) return text.getVisualOrderText();
        FormattedText ellipsis = CommonComponents.ELLIPSIS;
        FormattedText head = font.substrByWidth(text, Math.max(0, width - font.width(ellipsis)));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, ellipsis));
    }
}
