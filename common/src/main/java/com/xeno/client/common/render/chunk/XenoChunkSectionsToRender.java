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

package com.xeno.client.common.render.chunk;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.XenoDriverWorkarounds;
import com.xeno.client.common.render.XenoRenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.GL33C;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.EnumMap;
import java.util.List;

public final class XenoChunkSectionsToRender extends ChunkSectionsToRender {
    public static final int SECTION_BYTES_PER_DRAW = 32;
    public static final int VK_MULTIDRAW_BYTES_PER_DRAW = 12;
    public static final int VK_INDIRECT_BYTES_PER_DRAW = 20;

    public static final class DrawGroup {
        public GpuBufferSlice vertexBuffer;
        public @Nullable GpuBufferSlice indexBuffer;
        public @Nullable IndexType indexType;
        public int baseDrawIndex;
        public int drawCount;
        public boolean extendedColors;

        public void set(
            GpuBufferSlice vertexBuffer,
            @Nullable GpuBufferSlice indexBuffer,
            @Nullable IndexType indexType,
            int baseDrawIndex,
            int drawCount,
            boolean extendedColors
        ) {
            this.vertexBuffer = vertexBuffer;
            this.indexBuffer = indexBuffer;
            this.indexType = indexType;
            this.baseDrawIndex = baseDrawIndex;
            this.drawCount = drawCount;
            this.extendedColors = extendedColors;
        }
    }

    private final XenoDrawBackend backend;
    private final EnumMap<ChunkSectionLayer, List<DrawGroup>> drawGroupsPerLayer;
    private final @Nullable GpuBufferSlice sectionDataSlice;
    private final @Nullable IntBuffer vkMultiDrawView;
    private final @Nullable PointerBuffer glPtrsView;
    private final @Nullable IntBuffer glCountsView;
    private final @Nullable IntBuffer glBaseVertsView;
    private final @Nullable GpuBufferSlice indirectCmdSlice;
    private static final ByteBuffer PUSH_BUF = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
    private static final long PUSH_ADDR = MemoryAccess.getAddress(PUSH_BUF);

    public XenoChunkSectionsToRender(
        GpuBufferSlice terrainTransformUBO,
        int maxIndicesRequired,
        XenoDrawBackend backend,
        EnumMap<ChunkSectionLayer, List<DrawGroup>> drawGroupsPerLayer,
        @Nullable GpuBufferSlice sectionDataSlice,
        @Nullable IntBuffer vkMultiDrawView,
        @Nullable PointerBuffer glPtrsView,
        @Nullable IntBuffer glCountsView,
        @Nullable IntBuffer glBaseVertsView,
        @Nullable GpuBufferSlice indirectCmdSlice
    ) {
        super(terrainTransformUBO, maxIndicesRequired);
        this.backend = backend;
        this.drawGroupsPerLayer = drawGroupsPerLayer;
        this.sectionDataSlice = sectionDataSlice;
        this.vkMultiDrawView = vkMultiDrawView;
        this.glPtrsView = glPtrsView;
        this.glCountsView = glCountsView;
        this.glBaseVertsView = glBaseVertsView;
        this.indirectCmdSlice = indirectCmdSlice;
    }

    @Override
    protected void render(
            @NonNull ChunkSectionLayer layer,
            @NonNull RenderPass renderPass,
            @Nullable GpuBuffer defaultIndexBuffer,
            @Nullable IndexType defaultIndexType,
            boolean wireframe,
            boolean improvedFog,
            boolean cloudsInFog,
            @Nullable OitStage oitStage,
            boolean checkWaterMask
    ) {
        List<DrawGroup> groups = this.drawGroupsPerLayer.get(layer);
        if (groups == null || groups.isEmpty() || this.sectionDataSlice == null) {
            return;
        }

        boolean currentExtended = groups.get(0).extendedColors;
        RenderPipeline pipeline = XenoRenderPipelines.getDrawIdPipeline(
            layer, wireframe, improvedFog, cloudsInFog, oitStage, checkWaterMask, currentExtended
        );
        CompiledRenderPipeline compiled = RenderSystem.getCompiledPipeline(pipeline, renderPass.activeSubpass());
        renderPass.setPipeline(compiled);
        renderPass.setUniform("ChunkSectionBuffer", this.sectionDataSlice);

        DeviceLimits limits = RenderSystem.getDevice().getDeviceInfo().limits();
        int maxBatchDraws = switch (this.backend) {
            case VK_MULTIDRAW -> Math.max(1, limits.maxMultiDrawDirectInterleavedDrawCount());
            case VK_INDIRECT -> Math.max(1, limits.maxDrawIndirectDrawCount());
            case GL_MULTIDRAW -> XenoDriverWorkarounds.getGlMultiDrawBatchLimit();
            case VANILLA_FALLBACK -> Integer.MAX_VALUE;
        };

        MemoryAccess.putInt(PUSH_ADDR + 4L, 0);
        MemoryAccess.putInt(PUSH_ADDR + 8L, 0);
        MemoryAccess.putInt(PUSH_ADDR + 12L, 0);

        int groupCount = groups.size();
        for (int g = 0; g < groupCount; g++) {
            DrawGroup group = groups.get(g);
            int drawCount = group.drawCount;
            if (drawCount <= 0) {
                continue;
            }

            if (group.extendedColors != currentExtended) {
                currentExtended = group.extendedColors;
                RenderPipeline nextPipeline = XenoRenderPipelines.getDrawIdPipeline(
                    layer, wireframe, improvedFog, cloudsInFog, oitStage, checkWaterMask, currentExtended
                );
                renderPass.setPipeline(RenderSystem.getCompiledPipeline(nextPipeline, renderPass.activeSubpass()));
            }

            renderPass.setUniform("TerrainVertexBuffer", group.vertexBuffer);

            IndexType idxType = group.indexType != null ? group.indexType : defaultIndexType;
            GpuBuffer idxBuf = group.indexBuffer != null ? group.indexBuffer.buffer() : defaultIndexBuffer;
            if (idxBuf != null && idxType != null) {
                renderPass.setIndexBuffer(idxBuf, idxType);
            }

            this.dispatchGroup(renderPass, group, maxBatchDraws);
        }
    }

    private void dispatchGroup(
        RenderPass renderPass,
        DrawGroup group,
        int maxBatchDraws
    ) {
        int baseDraw = group.baseDrawIndex;
        int remaining = group.drawCount;
        int offset = 0;

        switch (this.backend) {
            case VK_MULTIDRAW -> {
                if (this.vkMultiDrawView == null) {
                    return;
                }
                while (remaining > 0) {
                    int batch = Math.min(remaining, maxBatchDraws);
                    int drawStart = baseDraw + offset;
                    MemoryAccess.putInt(PUSH_ADDR, drawStart);
                    PUSH_BUF.position(0);
                    renderPass.pushConstants(PUSH_BUF);

                    this.vkMultiDrawView.limit((drawStart + batch) * 3).position(drawStart * 3);
                    renderPass.multiDrawIndexed(this.vkMultiDrawView, 1, 0, batch);

                    offset += batch;
                    remaining -= batch;
                }
            }
            case GL_MULTIDRAW -> {
                if (this.glPtrsView == null || this.glCountsView == null || this.glBaseVertsView == null || this.sectionDataSlice == null) {
                    return;
                }
                boolean flushBeforeBatch = XenoDriverWorkarounds.getHardwareInfo().hasMesaMultiDrawIdSplitBug();
                // RenderPearl's OpenGl backend uses glTexBuffer (ignoring slice.offset()), so offset the draw index on CPU.
                int sectionDrawOffset = (int) (this.sectionDataSlice.offset() >> 5);
                while (remaining > 0) {
                    if (flushBeforeBatch && remaining > 1) {
                        // Drain Mesa's u_threaded_context batch so tc_draw_multi cannot split and drop drawid_offset.
                        GL33C.glFlush();
                    }
                    int batch = Math.min(remaining, maxBatchDraws);
                    int drawStart = baseDraw + offset;
                    MemoryAccess.putInt(PUSH_ADDR, drawStart + sectionDrawOffset);
                    PUSH_BUF.position(0);
                    renderPass.pushConstants(PUSH_BUF);

                    this.glPtrsView.limit(drawStart + batch).position(drawStart);
                    this.glCountsView.limit(drawStart + batch).position(drawStart);
                    this.glBaseVertsView.limit(drawStart + batch).position(drawStart);
                    renderPass.multiDrawIndexed(this.glPtrsView, this.glCountsView, this.glBaseVertsView, batch);

                    offset += batch;
                    remaining -= batch;
                }
            }
            case VK_INDIRECT -> {
                if (this.indirectCmdSlice == null) {
                    return;
                }
                while (remaining > 0) {
                    int batch = Math.min(remaining, maxBatchDraws);
                    int drawStart = baseDraw + offset;
                    MemoryAccess.putInt(PUSH_ADDR, drawStart);
                    PUSH_BUF.position(0);
                    renderPass.pushConstants(PUSH_BUF);

                    GpuBufferSlice slice = this.indirectCmdSlice.slice(
                        (long) drawStart * VK_INDIRECT_BYTES_PER_DRAW,
                        (long) batch * VK_INDIRECT_BYTES_PER_DRAW
                    );
                    renderPass.drawIndexedIndirect(slice, batch);

                    offset += batch;
                    remaining -= batch;
                }
            }
            case VANILLA_FALLBACK -> {
            }
        }
    }
}
