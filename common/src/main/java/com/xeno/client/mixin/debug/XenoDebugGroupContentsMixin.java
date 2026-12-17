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

package com.xeno.client.mixin.debug;

import com.google.common.base.Strings;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugCustomRenderer;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(DebugGroupContents.class)
public abstract class XenoDebugGroupContentsMixin {
    @Unique
    private static final ConcurrentHashMap<String, String> XENO_COLON_CACHE = new ConcurrentHashMap<>();

    @Shadow @Final private DebugGroup group;
    @Shadow @Final private List<String> lines;
    @Shadow @Final private List<Pair<String, Component>> facts;
    @Shadow @Final private List<DebugCustomRenderer> customRenderers;

    @Unique
    private static String xeno$withColon(String label) {
        String cached = XENO_COLON_CACHE.get(label);
        if (cached == null) {
            cached = label + ":";
            XENO_COLON_CACHE.putIfAbsent(label, cached);
        }
        return cached;
    }

    /**
     * @author ExodusCoder9
     * @reason extract
     */
    @Overwrite
    public Rect2i extract(
            GuiGraphicsExtractor guiGraphics,
            int y,
            Font font,
            DebugColumn.Side side,
            int screenWidth
    ) {
        List<String> lineList = this.lines;
        int lineCount = lineList.size();
        int maxWidth = 0;
        for (int i = 0; i < lineCount; i++) {
            int w = font.width(lineList.get(i));
            if (w > maxWidth) {
                maxWidth = w;
            }
        }

        int titleWidth = font.width(this.group.title());
        if (titleWidth + 3 > maxWidth) {
            maxWidth = titleWidth + 3;
        }

        List<Pair<String, Component>> factList = this.facts;
        int factCount = factList.size();
        int lineHeight = font.lineHeight;
        int height = (lineCount + factCount) * lineHeight;
        if (titleWidth > 0) {
            height += lineHeight;
        }

        int maxFactLabelWidth = 0;
        for (int i = 0; i < factCount; i++) {
            int w = font.width(xeno$withColon(factList.get(i).getFirst()));
            if (w > maxFactLabelWidth) {
                maxFactLabelWidth = w;
            }
        }
        for (int i = 0; i < factCount; i++) {
            int factRowWidth = maxFactLabelWidth + 5 + font.width(factList.get(i).getSecond());
            if (factRowWidth > maxWidth) {
                maxWidth = factRowWidth;
            }
        }

        List<DebugCustomRenderer> renderers = this.customRenderers;
        int rendererCount = renderers.size();
        for (int i = 0; i < rendererCount; i++) {
            DebugCustomRenderer r = renderers.get(i);
            maxWidth = Math.max(maxWidth, r.width(maxWidth));
            height += r.height();
        }

        int x = side == DebugColumn.Side.LEFT ? 3 : screenWidth - 3 - maxWidth;
        int curY = y;
        if (titleWidth > 0) {
            guiGraphics.fill(x - 1, curY - 1, x + maxWidth + 1, curY + lineHeight - 1, -1875890128);
            guiGraphics.text(font, this.group.title(), x + 3, curY, -1, false);
            curY += lineHeight;
        }

        guiGraphics.fill(x - 1, curY - 1, x + maxWidth + 1, y + height + 1, -1873784752);

        for (int i = 0; i < factCount; i++) {
            Pair<String, Component> fact = factList.get(i);
            String label = fact.getFirst();
            String labelColon = xeno$withColon(label);
            guiGraphics.text(
                    font,
                    labelColon,
                    x + maxFactLabelWidth - font.width(label),
                    curY,
                    -2039584,
                    false
            );
            guiGraphics.text(
                    font,
                    fact.getSecond(),
                    x + maxFactLabelWidth + 5,
                    curY,
                    -3092272,
                    false
            );
            curY += lineHeight;
        }

        if (factCount > 0 && lineCount > 0) {
            curY += 2;
        }

        for (int i = 0; i < lineCount; i++) {
            String line = lineList.get(i);
            if (!Strings.isNullOrEmpty(line)) {
                guiGraphics.text(font, line, x, curY, -2039584, false);
            }
            curY += lineHeight;
        }

        for (int i = 0; i < rendererCount; i++) {
            DebugCustomRenderer r = renderers.get(i);
            r.extract(guiGraphics, x, curY, side);
            curY += r.height();
        }

        if (this.group.accentColor().isPresent()) {
            int color = ARGB.opaque(this.group.accentColor().getAsInt());
            if (side == DebugColumn.Side.LEFT) {
                guiGraphics.fill(0, y - 1, 1, y + height + 1, color);
            } else {
                guiGraphics.fill(screenWidth - 1, y - 1, screenWidth, y + height + 1, color);
            }
        }

        return new Rect2i(x, y, maxWidth, height);
    }
}
