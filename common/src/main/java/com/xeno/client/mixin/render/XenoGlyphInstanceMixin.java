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

package com.xeno.client.mixin.render;

import com.xeno.client.common.render.gui.XenoGlyphInstanceExtension;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.client.gui.font.glyphs.BakedSheetGlyph$GlyphInstance")
public abstract class XenoGlyphInstanceMixin implements XenoGlyphInstanceExtension {
    @Shadow @Mutable @Final private float x;
    @Shadow @Mutable @Final private float y;
    @Shadow @Mutable @Final private int color;
    @Shadow @Mutable @Final private int shadowColor;
    @Shadow @Mutable @Final private BakedSheetGlyph glyph;
    @Shadow @Mutable @Final private Style style;
    @Shadow @Mutable @Final private float boldOffset;
    @Shadow @Mutable @Final private float shadowOffset;

    @Override
    public void xeno$setGlyphInstance(
            float x,
            float y,
            int color,
            int shadowColor,
            BakedSheetGlyph glyph,
            Style style,
            float boldOffset,
            float shadowOffset
    ) {
        this.x = x;
        this.y = y;
        this.color = color;
        this.shadowColor = shadowColor;
        this.glyph = glyph;
        this.style = style;
        this.boldOffset = boldOffset;
        this.shadowOffset = shadowOffset;
    }

    @Override
    public void xeno$clearRefs() {
        this.glyph = null;
        this.style = Style.EMPTY;
    }
}
