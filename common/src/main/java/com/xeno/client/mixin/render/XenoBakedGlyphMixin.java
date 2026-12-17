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

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xeno.client.common.render.entity.XenoBufferWriter;
import com.xeno.client.common.render.font.XenoFontRenderer;
import com.xeno.client.common.render.gui.XenoGuiFramePool;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BakedSheetGlyph.class)
public abstract class XenoBakedGlyphMixin {

    @Shadow @Final private float left;
    @Shadow @Final private float right;
    @Shadow @Final private float up;
    @Shadow @Final private float down;
    @Shadow @Final private float u0;
    @Shadow @Final private float u1;
    @Shadow @Final private float v0;
    @Shadow @Final private float v1;

    @Shadow protected abstract float shearTop();
    @Shadow protected abstract float shearBottom();

    /**
     * @author ExodusCoder9
     * @reason render
     */
    @Overwrite
    private void render(
        boolean italic,
        float x,
        float y,
        float z,
        Matrix4fc pose,
        VertexConsumer builder,
        int color,
        boolean bold,
        int packedLightCoords
    ) {
        if (builder instanceof XenoBufferWriter xbw && xbw.xeno$isGlyphFormat()) {
            float shearTop = 1.0F - 0.25F * this.up;
            float shearBottom = 1.0F - 0.25F * this.down;

            XenoFontRenderer.renderGlyph(
                xbw,
                pose,
                this.left, this.right, this.up, this.down,
                shearTop, shearBottom,
                italic, bold,
                x, y, z,
                this.u0, this.u1, this.v0, this.v1,
                color,
                packedLightCoords
            );
            return;
        }
        float x0 = x + this.left;
        float x1 = x + this.right;
        float y0 = y + this.up;
        float y1 = y + this.down;
        float topOffset = italic ? this.shearTop() : 0.0F;
        float bottomOffset = italic ? this.shearBottom() : 0.0F;
        float thickness = bold ? 0.5F : 0.0F;
        builder.addVertex(pose, x0 + topOffset - thickness, y0 - thickness, z).setColor(color).setUv(this.u0, this.v0).setLight(packedLightCoords);
        builder.addVertex(pose, x0 + bottomOffset - thickness, y1 + thickness, z).setColor(color).setUv(this.u0, this.v1).setLight(packedLightCoords);
        builder.addVertex(pose, x1 + bottomOffset + thickness, y1 + thickness, z).setColor(color).setUv(this.u1, this.v1).setLight(packedLightCoords);
        builder.addVertex(pose, x1 + topOffset + thickness, y0 - thickness, z).setColor(color).setUv(this.u1, this.v0).setLight(packedLightCoords);
    }

    /**
     * @author ExodusCoder9
     * @reason createGlyph
     */
    @Overwrite
    public TextRenderable.Styled createGlyph(
            float x,
            float y,
            int color,
            int shadowColor,
            Style style,
            float boldOffset,
            float shadowOffset
    ) {
        BakedSheetGlyph self = (BakedSheetGlyph) (Object) this;
        XenoGuiFramePool pool = XenoGuiFramePool.get();
        if (pool.isTextScopeActive()) {
            TextRenderable.Styled pooled = pool.pollPooledGlyphInstance(
                    x,
                    y,
                    color,
                    shadowColor,
                    self,
                    style,
                    boldOffset,
                    shadowOffset
            );
            if (pooled != null) {
                return pooled;
            }
            pooled = XenoGlyphInstanceAccessor.xeno$create(
                    x,
                    y,
                    color,
                    shadowColor,
                    self,
                    style,
                    boldOffset,
                    shadowOffset
            );
            pool.registerNewGlyphInstance(pooled);
            return pooled;
        }
        return XenoGlyphInstanceAccessor.xeno$create(
                x,
                y,
                color,
                shadowColor,
                self,
                style,
                boldOffset,
                shadowOffset
        );
    }
}
