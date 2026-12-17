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

package com.xeno.client.mixin.gui;

import com.xeno.client.common.render.gui.XenoFontExtension;
import com.xeno.client.common.render.gui.XenoGuiFramePool;
import com.xeno.client.common.render.gui.XenoPreparedTextBuilderExtension;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class XenoPreparedTextBuilderMixin implements XenoPreparedTextBuilderExtension {
    @Shadow @Mutable @Final Font this$0;
    @Shadow @Mutable @Final private boolean drawShadow;
    @Shadow @Mutable @Final private int color;
    @Shadow @Mutable @Final private int backgroundColor;
    @Shadow @Mutable @Final private boolean includeEmpty;

    @Shadow private float x;
    @Shadow private float y;
    @Shadow private float left;
    @Shadow private float top;
    @Shadow private float right;
    @Shadow private float bottom;
    @Shadow private float backgroundLeft;
    @Shadow private float backgroundTop;
    @Shadow private float backgroundRight;
    @Shadow private float backgroundBottom;

    @Shadow @Final private List<TextRenderable.Styled> glyphs;
    @Shadow private @Nullable List<TextRenderable> effects;
    @Shadow private @Nullable List<EmptyArea> emptyAreas;

    @Shadow
    private void markBackground(float x, float y, float advance) {
    }

    @Override
    public void xeno$resetBuilder(
            Font font,
            float x,
            float y,
            int color,
            int backgroundColor,
            boolean drawShadow,
            boolean includeEmpty
    ) {
        this.this$0 = font;
        this.x = x;
        this.y = y;
        this.color = color;
        this.backgroundColor = backgroundColor;
        this.drawShadow = drawShadow;
        this.includeEmpty = includeEmpty;
        this.left = Float.MAX_VALUE;
        this.top = Float.MAX_VALUE;
        this.right = -Float.MAX_VALUE;
        this.bottom = -Float.MAX_VALUE;
        this.backgroundLeft = Float.MAX_VALUE;
        this.backgroundTop = Float.MAX_VALUE;
        this.backgroundRight = -Float.MAX_VALUE;
        this.backgroundBottom = -Float.MAX_VALUE;
        this.glyphs.clear();
        if (this.effects != null) {
            this.effects.clear();
        }
        if (this.emptyAreas != null) {
            this.emptyAreas.clear();
        }
        this.markBackground(x, y, 0.0F);
    }

    @Override
    public void xeno$clearRefs() {
        this.this$0 = null;
        this.glyphs.clear();
        if (this.effects != null) {
            this.effects.clear();
        }
        if (this.emptyAreas != null) {
            this.emptyAreas.clear();
        }
    }

    /**
     * @author ExodusCoder9
     * @reason visit
     */
    @Overwrite
    public void visit(Font.GlyphVisitor visitor) {
        if (ARGB.alpha(this.backgroundColor) != 0) {
            visitor.acceptEffect(
                    ((XenoFontExtension) this.this$0).xeno$getProvider().effect().createEffect(
                            this.backgroundLeft,
                            this.backgroundTop,
                            this.backgroundRight,
                            this.backgroundBottom,
                            -0.01F,
                            this.backgroundColor,
                            0,
                            0.0F
                    )
            );
        }
        List<TextRenderable.Styled> glyphList = this.glyphs;
        for (int i = 0, len = glyphList.size(); i < len; i++) {
            visitor.acceptGlyph(glyphList.get(i));
        }
        List<TextRenderable> effectList = this.effects;
        if (effectList != null) {
            for (int i = 0, len = effectList.size(); i < len; i++) {
                visitor.acceptEffect(effectList.get(i));
            }
        }
        List<EmptyArea> emptyList = this.emptyAreas;
        if (emptyList != null) {
            for (int i = 0, len = emptyList.size(); i < len; i++) {
                visitor.acceptEmptyArea(emptyList.get(i));
            }
        }
    }

    /**
     * @author ExodusCoder9
     * @reason bounds
     */
    @Overwrite
    public @Nullable ScreenRectangle bounds() {
        if (this.left >= this.right || this.top >= this.bottom) {
            return null;
        }
        int l = Mth.floor(this.left);
        int t = Mth.floor(this.top);
        int r = Mth.ceil(this.right);
        int b = Mth.ceil(this.bottom);
        XenoGuiFramePool pool = XenoGuiFramePool.get();
        if (pool.isTextScopeActive()) {
            return pool.acquireRect(l, t, r - l, b - t);
        }
        return new ScreenRectangle(l, t, r - l, b - t);
    }
}
