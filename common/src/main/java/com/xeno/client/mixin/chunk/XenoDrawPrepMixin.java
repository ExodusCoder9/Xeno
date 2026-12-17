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

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.render.chunk.XenoDrawPrepState;
import com.xeno.client.common.render.entity.XenoSubmitPosePool;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.Util;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class XenoDrawPrepMixin {
    @Shadow
    @Final
    public ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

    @Shadow
    private @Nullable SectionRenderDispatcher sectionRenderDispatcher;

    @Shadow
    @Final
    private OptionsRenderState optionsRenderState;

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Shadow
    @Final
    private TextureManager textureManager;

    @Unique
    private final XenoDrawPrepState xeno$drawPrep = new XenoDrawPrepState();

    @Shadow
    protected abstract int extractSectionDrawGroups(
        boolean respectTranslucentOrder,
        List<DynamicGpuData.ChunkSectionInfo> sectionInfos,
        Map<ChunkSectionLayer, List<LevelRenderer.ChunkDrawGroup>> drawGroups
    );

    @Overwrite
    public ChunkSectionsToRender prepareChunkRenders(
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder
    ) {
        ChunkSectionsToRender result = this.xeno$drawPrep.prepareChunkRenders(
            this.visibleSections,
            this.sectionRenderDispatcher,
            this.optionsRenderState,
            this.levelRenderState,
            this.textureManager,
            modelViewMatrix,
            respectTranslucentOrder
        );
        if (result != null) {
            return result;
        }
        Map<ChunkSectionLayer, List<LevelRenderer.ChunkDrawGroup>> drawGroupsByLayer =
            Util.makeEnumMap(ChunkSectionLayer.class, layer -> new ReferenceArrayList<>());
        List<DynamicGpuData.ChunkSectionInfo> sectionInfos = new ArrayList<>();
        GpuTextureView blocksTexture = this.textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
        int atlasWidth = blocksTexture.getWidth(0);
        int atlasHeight = blocksTexture.getHeight(0);
        int maxIndices = this.extractSectionDrawGroups(respectTranslucentOrder, sectionInfos, drawGroupsByLayer);
        Map<ChunkSectionLayer, List<ChunkSectionsToRender.DrawSeparateDrawGroup>> renderGroupsByLayer =
            Util.makeEnumMap(ChunkSectionLayer.class, layer -> new ReferenceArrayList<>());
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            List<LevelRenderer.ChunkDrawGroup> layerGroups = drawGroupsByLayer.get(layer);
            if (layer.translucent() && respectTranslucentOrder) {
                layerGroups = layerGroups.reversed();
            }
            for (LevelRenderer.ChunkDrawGroup group : layerGroups) {
                List<DynamicGpuData.IndexedDraw> draws = group.draws();
                if (layer.translucent() && respectTranslucentOrder) {
                    draws = draws.reversed();
                }
                List<RenderPass.Draw<GpuBufferSlice[]>> passDraws = new ArrayList<>(draws.size());
                for (DynamicGpuData.IndexedDraw draw : draws) {
                    int baseInstance = draw.baseInstance();
                    passDraws.add(new RenderPass.Draw<>(
                        draw.firstIndex(),
                        draw.indexCount(),
                        draw.baseVertex(),
                        (slices, uploader) -> uploader.setUniform("ChunkSection", slices[baseInstance])
                    ));
                }
                renderGroupsByLayer.get(layer).add(new ChunkSectionsToRender.DrawSeparateDrawGroup(
                    group.vertexBuffer(),
                    group.indexBuffer(),
                    group.indexType(),
                    passDraws
                ));
            }
        }
        GpuBufferSlice terrainTransform = RenderSystem.getDynamicUniforms().writeTerrainTransform(modelViewMatrix, atlasWidth, atlasHeight);
        GpuBufferSlice[] sectionSlices = RenderSystem.getDynamicUniforms().writeChunkSections(sectionInfos.toArray(new DynamicGpuData.ChunkSectionInfo[0]));
        RenderSystem.AutoStorageIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        if (maxIndices != 0) {
            sequentialBuffer.requestIndexCount(maxIndices);
        }
        return new ChunkSectionsToRender.DrawSeparate(terrainTransform, renderGroupsByLayer, maxIndices, sectionSlices);
    }

    /**
     * @author ExodusCoder9
     * @reason prepareChunkRendersIndirect
     */
    @Overwrite
    public ChunkSectionsToRender prepareChunkRendersIndirect(
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder
    ) {
        ChunkSectionsToRender result = this.xeno$drawPrep.prepareChunkRenders(
            this.visibleSections,
            this.sectionRenderDispatcher,
            this.optionsRenderState,
            this.levelRenderState,
            this.textureManager,
            modelViewMatrix,
            respectTranslucentOrder
        );
        if (result != null) {
            return result;
        }
        EnumMap<ChunkSectionLayer, List<LevelRenderer.ChunkDrawGroup>> drawGroupsByLayer = new EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            drawGroupsByLayer.put(layer, new ReferenceArrayList<>());
        }
        List<DynamicGpuData.ChunkSectionInfo> sectionInfos = new ArrayList<>();
        GpuTextureView blocksTexture = this.textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
        int atlasWidth = blocksTexture.getWidth(0);
        int atlasHeight = blocksTexture.getHeight(0);
        int maxIndices = this.extractSectionDrawGroups(respectTranslucentOrder, sectionInfos, drawGroupsByLayer);
        EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> renderGroupsByLayer =
            new EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            renderGroupsByLayer.put(layer, new ArrayList<>());
        }
        List<List<DynamicGpuData.IndexedDraw>> drawLists = new ArrayList<>();
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            List<LevelRenderer.ChunkDrawGroup> layerGroups = drawGroupsByLayer.get(layer);
            if (layer.translucent() && respectTranslucentOrder) {
                layerGroups = layerGroups.reversed();
            }
            for (LevelRenderer.ChunkDrawGroup group : layerGroups) {
                List<DynamicGpuData.IndexedDraw> draws = group.draws();
                if (layer.translucent() && respectTranslucentOrder) {
                    draws = draws.reversed();
                }
                drawLists.add(draws);
            }
        }
        GpuBufferSlice[] commandSlices = RenderSystem.getDynamicUniforms().writeChunkSectionCommands(drawLists);
        int commandIndex = 0;
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            List<LevelRenderer.ChunkDrawGroup> layerGroups = drawGroupsByLayer.get(layer);
            if (layer.translucent() && respectTranslucentOrder) {
                layerGroups = layerGroups.reversed();
            }
            for (LevelRenderer.ChunkDrawGroup group : layerGroups) {
                List<DynamicGpuData.IndexedDraw> draws = group.draws();
                GpuBufferSlice commandSlice = commandSlices[commandIndex++];
                renderGroupsByLayer.get(layer).add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                    group.vertexBuffer(),
                    group.indexBuffer(),
                    group.indexType(),
                    commandSlice,
                    draws.size()
                ));
            }
        }
        GpuBufferSlice terrainTransform = RenderSystem.getDynamicUniforms().writeTerrainTransform(modelViewMatrix, atlasWidth, atlasHeight);
        GpuBufferSlice instancedSections = RenderSystem.getDynamicUniforms().writeChunkSectionsInstanced(sectionInfos);
        RenderSystem.AutoStorageIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        if (maxIndices != 0) {
            sequentialBuffer.requestIndexCount(maxIndices);
        }
        return new ChunkSectionsToRender.DrawIndirect(terrainTransform, renderGroupsByLayer, maxIndices, instancedSections);
    }

    @Inject(method = "endFrame", at = @At("TAIL"))
    private void xeno$endDrawPrepFrame(CallbackInfo ci) {
        this.xeno$drawPrep.endFrame();
        XenoSubmitPosePool.reset();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void xeno$closeDrawPrep(CallbackInfo ci) {
        this.xeno$drawPrep.close();
    }
}
