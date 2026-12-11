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

package com.xeno.client.mixin.chunk;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.xeno.client.common.render.XenoRenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSectionLayer.class)
public abstract class XenoChunkSectionLayerMixin {
    @Inject(method = "vertexBufferFaceSize", at = @At("HEAD"), cancellable = true)
    private void xeno$overrideVertexFaceSize(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(16);
    }

    @Inject(method = "vertexBufferBakedFaceSize", at = @At("HEAD"), cancellable = true)
    private void xeno$overrideVertexBakedFaceSize(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(64);
    }

    @Inject(method = "pipeline(ZZZZLnet/minecraft/client/renderer/oit/OitStage;Z)Lcom/mojang/blaze3d/pipeline/RenderPipeline;", at = @At("HEAD"), cancellable = true)
    private void xeno$overridePipeline(
            boolean multiDraw,
            boolean improvedFog,
            boolean cloudsInFog,
            boolean wireframe,
            @Nullable OitStage oitStage,
            boolean hasWaterMask,
            CallbackInfoReturnable<RenderPipeline> cir
    ) {
        ChunkSectionLayer layer = (ChunkSectionLayer) (Object) this;
        cir.setReturnValue(XenoRenderPipelines.getPipeline(layer, wireframe, improvedFog, cloudsInFog, multiDraw, oitStage, hasWaterMask));
    }
}
