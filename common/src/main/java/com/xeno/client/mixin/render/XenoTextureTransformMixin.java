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

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.Supplier;

@Mixin(TextureTransform.class)
public abstract class XenoTextureTransformMixin {
    @Shadow @Final public static TextureTransform DEFAULT_TEXTURING;
    @Shadow @Final private Supplier<Matrix4f> supplier;

    @Unique
    private static final ThreadLocal<Matrix4f> XENO_SCRATCH_MAT = ThreadLocal.withInitial(Matrix4f::new);

    /**
     * @author ExodusCoder9
     * @reason createMatrix
     */
    @Overwrite
    public Matrix4f createMatrix() {
        if ((Object) this == DEFAULT_TEXTURING) {
            return XENO_SCRATCH_MAT.get().identity();
        }
        return this.supplier.get();
    }

    /**
     * @author ExodusCoder9
     * @reason setupGlintTexturing
     */
    @Overwrite
    private static Matrix4f setupGlintTexturing(float scale) {
        long millis = (long) ((double) Util.getMillis() * Minecraft.getInstance().gameRenderer.gameRenderState().optionsRenderState.glintSpeed * 8.0);
        float uOffset = (float) (millis % 110000L) / 110000.0F;
        float vOffset = (float) (millis % 30000L) / 30000.0F;
        return XENO_SCRATCH_MAT.get()
                .translation(-uOffset, vOffset, 0.0F)
                .rotateZ(0.17453292F)
                .scale(scale);
    }
}
