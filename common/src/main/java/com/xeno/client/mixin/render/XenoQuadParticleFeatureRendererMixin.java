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

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.feature.QuadParticleFeatureRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(QuadParticleFeatureRenderer.class)
public abstract class XenoQuadParticleFeatureRendererMixin {
    @Unique
    private final Matrix4f xeno$cachedModelView = new Matrix4f();

    @Redirect(
        method = "finishPrepare",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;getModelViewMatrixCopy()Lorg/joml/Matrix4f;"
        )
    )
    private Matrix4f xeno$reuseModelViewMatrix() {
        return this.xeno$cachedModelView.set(RenderSystem.getModelViewStack());
    }
}
