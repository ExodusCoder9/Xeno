/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3 as
 * published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional Permission under GNU GPL version 3 section 7:
 * This program is subject to The Linking Exception; see the LICENSE
 * file in the root of this repository for the full exception terms.
 */

package com.xeno.client.gui.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

public class XenoButton extends AbstractButton {
    public static final int DEFAULT_WIDTH = 200;
    public static final int DEFAULT_HEIGHT = 20;

    private static final int BG_NORMAL      = 0x8012121A;
    private static final int BG_HOVER       = 0x991C1A29;
    private static final int BG_DISABLED    = 0x50101016;
    private static final int BORDER_NORMAL  = 0x22FFFFFF;
    private static final int BORDER_HOVER   = 0x778B5CF6;
    private static final int TEXT_NORMAL    = 0xFFE4E4E7;
    private static final int TEXT_HOVER     = 0xFFFFFFFF;
    private static final int TEXT_DISABLED  = 0xFF6B7280;

    private final OnPress onPress;

    @FunctionalInterface
    public interface OnPress {
        void onPress(XenoButton button);
    }

    public XenoButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message);
        this.onPress = onPress;
    }

    public static XenoButton builder(int x, int y, Component message, OnPress onPress) {
        return new XenoButton(x, y, DEFAULT_WIDTH, DEFAULT_HEIGHT, message, onPress);
    }

    public static XenoButton builder(int x, int y, int width, Component message, OnPress onPress) {
        return new XenoButton(x, y, width, DEFAULT_HEIGHT, message, onPress);
    }

    @Override
    public void onPress(@NonNull InputWithModifiers input) {
        if (this.onPress != null) {
            this.onPress.onPress(this);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();
        boolean hovered = this.isHovered() || this.isFocused();

        int bgColor = !this.active ? BG_DISABLED : (hovered ? BG_HOVER : BG_NORMAL);
        int borderColor = !this.active ? 0x226B7280 : (hovered ? BORDER_HOVER : BORDER_NORMAL);
        int textColor = !this.active ? TEXT_DISABLED : (hovered ? TEXT_HOVER : TEXT_NORMAL);

        graphics.fill(x, y, x + w, y + h, bgColor);
        if (this.active) {
            graphics.fill(x + 1, y + 1, x + w - 1, y + 2, hovered ? 0x26FFFFFF : 0x14FFFFFF);
        }
        graphics.outline(x, y, w, h, borderColor);

        graphics.centeredText(
                Minecraft.getInstance().font,
                this.getMessage(),
                x + w / 2,
                y + (h - 8) / 2,
                textColor
        );
    }

    @Override
    protected void updateWidgetNarration(net.minecraft.client.gui.narration.@NonNull NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
