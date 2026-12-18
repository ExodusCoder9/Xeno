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

package com.xeno.client.common.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.render.chunk.XenoSharedQuadIndexBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.Nullable;

public final class XenoChunkRenderer {
    public static final XenoChunkRenderer INSTANCE = new XenoChunkRenderer();
    public static final XenoSharedQuadIndexBuffer SHARED_INDEX_BUFFER = new XenoSharedQuadIndexBuffer();
    private static boolean rendering;

    public static boolean isRendering() {
        return rendering;
    }

    @FunctionalInterface
    public interface RenderInvoker {
        void render(
            ChunkSectionLayer layer,
            RenderPass renderPass,
            @Nullable GpuBuffer defaultIndexBuffer,
            @Nullable IndexType defaultIndexType,
            boolean wireframe,
            boolean improvedFog,
            boolean cloudsInFog,
            @Nullable OitStage oitStage,
            boolean checkWaterMask
        );
    }

    private XenoChunkRenderer() {
    }

    public void renderLayers(
        ChunkSectionLayer[] layers,
        GpuSampler sampler,
        RenderPass renderPass,
        GpuTextureView atlas,
        GpuTextureView lightmap,
        ChunkSectionsToRender.@Nullable ImprovedFogTextures improvedFogTextures,
        boolean wireframe,
        @Nullable OitStage oitStage,
        boolean checkWaterMask,
        int maxIndicesRequired,
        GpuBufferSlice terrainTransformUBO,
        RenderInvoker renderInvoker
    ) {
        SHARED_INDEX_BUFFER.ensureCapacity(maxIndicesRequired);
        GpuBuffer defaultIndexBuffer = maxIndicesRequired > 0 && SHARED_INDEX_BUFFER.hasCapacity(maxIndicesRequired)
            ? SHARED_INDEX_BUFFER.buffer()
            : null;
        IndexType defaultIndexType = defaultIndexBuffer == null ? null : SHARED_INDEX_BUFFER.type();

        GpuSampler nearestClamp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        renderPass.setUniform("TerrainUniform", terrainTransformUBO);
        renderPass.setUniform("Sampler0", atlas, sampler);
        renderPass.setUniform("Sampler2", lightmap, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));

        boolean improvedFog = improvedFogTextures != null;
        boolean cloudsInFog = improvedFog && improvedFogTextures.cloudsView() != null;
        if (improvedFog) {
            renderPass.setUniform("SkySampler", improvedFogTextures.skyView(), nearestClamp);
            if (cloudsInFog) {
                renderPass.setUniform("CloudsSampler", improvedFogTextures.cloudsView(), nearestClamp);
                renderPass.setUniform("CloudsDepthSampler", improvedFogTextures.cloudsDepthView(), nearestClamp);
            }
        }

        rendering = true;
        try {
            for (ChunkSectionLayer layer : layers) {
                renderPass.pushDebugGroup(() -> "Render " + layer.label());
                renderInvoker.render(
                    layer,
                    renderPass,
                    defaultIndexBuffer,
                    defaultIndexType,
                    wireframe,
                    improvedFog,
                    cloudsInFog,
                    oitStage,
                    checkWaterMask
                );
                renderPass.popDebugGroup();
            }
        } finally {
            rendering = false;
        }
    }
}
