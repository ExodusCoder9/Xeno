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

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.render.XenoChunkRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkSectionsToRender.class)
public abstract class XenoChunkSectionsToRenderMixin {
	@Shadow @Final private int maxIndicesRequired;
	@Shadow @Final private GpuBufferSlice terrainTransformUBO;

	@Shadow
	protected abstract void render(
		final ChunkSectionLayer layer,
		final RenderPass renderPass,
		final @Nullable GpuBuffer defaultIndexBuffer,
		final @Nullable IndexType defaultIndexType,
		final boolean wireframe,
		final boolean improvedFog,
		final boolean cloudsInFog,
		final @Nullable OitStage oitStage,
		final boolean checkWaterMask
	);

	@org.spongepowered.asm.mixin.Unique
	private final XenoChunkRenderer.RenderInvoker xeno$renderInvoker = this::render;

	/**
	 * @author ExodusCoder9
	 * @reason Delegate chunk layer rendering to XenoChunkRenderer
	 */
	@Overwrite
	public void renderLayers(
		final ChunkSectionLayer[] layers,
		final GpuSampler sampler,
		final RenderPass renderPass,
		final GpuTextureView atlas,
		final GpuTextureView lightmap,
		final ChunkSectionsToRender.@Nullable ImprovedFogTextures improvedFogTextures,
		final boolean wireframe,
		final @Nullable OitStage oitStage,
		final boolean checkWaterMask
	) {
		XenoChunkRenderer.INSTANCE.renderLayers(
			layers,
			sampler,
			renderPass,
			atlas,
			lightmap,
			improvedFogTextures,
			wireframe,
			oitStage,
			checkWaterMask,
			this.maxIndicesRequired,
			this.terrainTransformUBO,
			this.xeno$renderInvoker
		);
	}
}
