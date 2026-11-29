/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.xeno.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.render.XenoDynamicGpuDataExtension;
import com.xeno.client.common.render.chunk.XenoSectionLayerBuffer;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;

@Mixin(LevelRenderer.class)
public abstract class XenoDrawPrepMixin {
    @Unique
    private static final ChunkSectionLayer[] XENO_LAYERS = ChunkSectionLayer.values();
    @Unique
    private static final int DOWN_BIT = 1 << Direction.DOWN.ordinal();
    @Unique
    private static final int UP_BIT = 1 << Direction.UP.ordinal();
    @Unique
    private static final int NORTH_BIT = 1 << Direction.NORTH.ordinal();
    @Unique
    private static final int SOUTH_BIT = 1 << Direction.SOUTH.ordinal();
    @Unique
    private static final int WEST_BIT = 1 << Direction.WEST.ordinal();
    @Unique
    private static final int EAST_BIT = 1 << Direction.EAST.ordinal();
    @Unique
    private static final int UNASSIGNED_BIT = 1 << XenoSectionLayerBuffer.FACING_UNASSIGNED;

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
    private final EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> xeno$outDrawGroups = createLayerGroupMap();

    @Unique
    private final ArrayList<GroupScratch>[] xeno$layerGroups = createLayerScratchArrays();

    @Unique
    private final Int2ObjectOpenHashMap<GroupScratch> xeno$groupMap = new Int2ObjectOpenHashMap<>();

    @Unique
    private final ArrayList<GroupScratch> xeno$groupPool = new ArrayList<>();

    @Unique
    private int[] xeno$sectionXyz = new int[4096 * 3];

    @Unique
    private float[] xeno$sectionVis = new float[4096];

    @Unique
    private int[] xeno$packedDraws = new int[4096 * 5];

    @Unique
    private int[] xeno$groupOffsets = new int[64];

    @Unique
    private int[] xeno$groupCounts = new int[64];

    @Unique
    private GpuBufferSlice[] xeno$groupSlices = new GpuBufferSlice[64];

    @Unique
    private static EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> createLayerGroupMap() {
        EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> map = new EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : XENO_LAYERS) {
            map.put(layer, new ArrayList<>());
        }
        return map;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static ArrayList<GroupScratch>[] createLayerScratchArrays() {
        ArrayList<GroupScratch>[] arr = new ArrayList[XENO_LAYERS.length];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = new ArrayList<>();
        }
        return arr;
    }

    @Unique
    private GroupScratch obtainGroup(
        int poolIdx,
        ChunkSectionLayer layer,
        GpuBufferSlice vertexSlice,
        @Nullable GpuBufferSlice indexSlice,
        @Nullable IndexType indexType
    ) {
        GroupScratch g;
        if (poolIdx < this.xeno$groupPool.size()) {
            g = this.xeno$groupPool.get(poolIdx);
        } else {
            g = new GroupScratch();
            this.xeno$groupPool.add(g);
        }
        g.layer = layer;
        g.vertexSlice = vertexSlice;
        g.indexSlice = indexSlice;
        g.indexType = indexType;
        g.drawCount = 0;
        return g;
    }

    @Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"), cancellable = true)
    private void xeno$prepareChunkRendersIndirectFast(
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder,
        CallbackInfoReturnable<ChunkSectionsToRender> cir
    ) {
        DynamicGpuData dynamicGpuData = RenderSystem.getDynamicUniforms();
        if (!((Object) dynamicGpuData instanceof XenoDynamicGpuDataExtension dynExt) || !dynExt.xeno$supportsZeroAllocIndirect()) {
            return;
        }

        SectionRenderDispatcher dispatcher = this.sectionRenderDispatcher;
        EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> outGroups = this.xeno$outDrawGroups;
        ChunkSectionLayer[] layers = XENO_LAYERS;
        ArrayList<GroupScratch>[] layerGroups = this.xeno$layerGroups;
        for (int l = 0; l < layers.length; l++) {
            outGroups.get(layers[l]).clear();
            layerGroups[l].clear();
        }

        GpuTextureView blockAtlas = this.textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        int atlasW = blockAtlas.getWidth(0);
        int atlasH = blockAtlas.getHeight(0);

        if (dispatcher == null) {
            GpuBufferSlice terrainUbo = dynamicGpuData.writeTerrainTransform(modelViewMatrix, atlasW, atlasH);
            GpuBufferSlice secInfoSlice = dynExt.xeno$writeChunkSectionsRaw(0, this.xeno$sectionXyz, this.xeno$sectionVis);
            cir.setReturnValue(new ChunkSectionsToRender.DrawIndirect(terrainUbo, outGroups, 0, secInfoSlice));
            return;
        }

        int sectionInfoCount = 0;
        int maxIndexCount = 0;
        int poolUsed = 0;
        Int2ObjectOpenHashMap<GroupScratch> groupMap = this.xeno$groupMap;
        groupMap.clear();

        dispatcher.lock();
        try {
            long fadeInMs = Util.toMillis(this.optionsRenderState.chunkSectionFadeInTime);
            long nowMs = Util.getMillis();
            int lastTranslucentKey = 0;

            Vec3 camPos = this.levelRenderState.cameraRenderState.pos;
            double camX = camPos.x;
            double camY = camPos.y;
            double camZ = camPos.z;

            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections = this.visibleSections;
            int sectionCount = sections.size();

            for (int s = 0; s < sectionCount; s++) {
                SectionRenderDispatcher.RenderSection section = sections.get(s);
                SectionMesh mesh = section.getSectionMesh();
                if (!(mesh instanceof XenoCompiledSectionMeshExtension ext)) {
                    continue;
                }

                BlockPos origin = section.getRenderOrigin();
                int ox = origin.getX();
                int oy = origin.getY();
                int oz = origin.getZ();

                double minX, minY, minZ, maxX, maxY, maxZ;
                if (ext.xeno$hasTightBounds()) {
                    minX = ox + ext.xeno$minX();
                    minY = oy + ext.xeno$minY();
                    minZ = oz + ext.xeno$minZ();
                    maxX = ox + ext.xeno$maxX();
                    maxY = oy + ext.xeno$maxY();
                    maxZ = oz + ext.xeno$maxZ();
                } else {
                    minX = ox;
                    minY = oy;
                    minZ = oz;
                    maxX = ox + 16.0;
                    maxY = oy + 16.0;
                    maxZ = oz + 16.0;
                }

                int facingMask = UNASSIGNED_BIT;
                if (camX >= minX - 0.01) facingMask |= EAST_BIT;
                if (camX <= maxX + 0.01) facingMask |= WEST_BIT;
                if (camY >= minY - 0.01) facingMask |= UP_BIT;
                if (camY <= maxY + 0.01) facingMask |= DOWN_BIT;
                if (camZ >= minZ - 0.01) facingMask |= SOUTH_BIT;
                if (camZ <= maxZ + 0.01) facingMask |= NORTH_BIT;

                int sectionInfoIndex = -1;

                for (int l = 0; l < layers.length; l++) {
                    ChunkSectionLayer layer = layers[l];
                    if (!ext.xeno$ensureLayerSlice(l, layer, dispatcher)) {
                        continue;
                    }

                    if (sectionInfoIndex == -1) {
                        sectionInfoIndex = sectionInfoCount++;
                        if (sectionInfoCount > this.xeno$sectionVis.length) {
                            int newCap = this.xeno$sectionVis.length << 1;
                            this.xeno$sectionVis = Arrays.copyOf(this.xeno$sectionVis, newCap);
                            this.xeno$sectionXyz = Arrays.copyOf(this.xeno$sectionXyz, newCap * 3);
                        }
                        int i3 = sectionInfoIndex * 3;
                        this.xeno$sectionXyz[i3] = ox;
                        this.xeno$sectionXyz[i3 + 1] = oy;
                        this.xeno$sectionXyz[i3 + 2] = oz;
                        this.xeno$sectionVis[sectionInfoIndex] = section.getVisibility(nowMs, fadeInMs);
                    }

                    int key = ext.xeno$getDrawGroupKey(l);
                    GroupScratch drawGroup = null;
                    boolean isTranslucent = layer.translucent();
                    if (isTranslucent && respectTranslucentOrder) {
                        if (key == lastTranslucentKey) {
                            ArrayList<GroupScratch> lg = layerGroups[l];
                            drawGroup = lg.get(lg.size() - 1);
                        }
                        lastTranslucentKey = key;
                    } else {
                        drawGroup = groupMap.get(key);
                    }

                    if (drawGroup == null) {
                        drawGroup = this.obtainGroup(
                            poolUsed++,
                            layer,
                            ext.xeno$getVertexSlice(l),
                            ext.xeno$getIndexSlice(l),
                            ext.xeno$getIndexType(l)
                        );
                        layerGroups[l].add(drawGroup);
                        if (!isTranslucent || !respectTranslucentOrder) {
                            groupMap.put(key, drawGroup);
                        }
                    }

                    int baseVertex = ext.xeno$getBaseVertex(l);
                    int firstIndex = ext.xeno$getFirstIndex(l);
                    boolean customIndex = ext.xeno$hasCustomIndexBuffer(l);
                    int[] facingRanges = !customIndex ? ext.xeno$getFacingRanges(layer) : null;

                    if (facingRanges != null) {
                        int runStart = -1;
                        int runVerts = 0;
                        for (int f = 0; f < XenoSectionLayerBuffer.FACING_COUNT; f++) {
                            int count = facingRanges[f * 2 + 1];
                            if (count > 0 && (facingMask & (1 << f)) != 0) {
                                int offset = facingRanges[f * 2];
                                if (runStart < 0) {
                                    runStart = offset;
                                    runVerts = count;
                                } else if (offset == runStart + runVerts) {
                                    runVerts += count;
                                } else {
                                    int idxCount = (runVerts >> 2) * 6;
                                    if (idxCount > maxIndexCount) {
                                        maxIndexCount = idxCount;
                                    }
                                    drawGroup.addDraw(idxCount, 0, baseVertex + runStart, sectionInfoIndex);
                                    runStart = offset;
                                    runVerts = count;
                                }
                            } else if (runStart >= 0) {
                                int idxCount = (runVerts >> 2) * 6;
                                if (idxCount > maxIndexCount) {
                                    maxIndexCount = idxCount;
                                }
                                drawGroup.addDraw(idxCount, 0, baseVertex + runStart, sectionInfoIndex);
                                runStart = -1;
                                runVerts = 0;
                            }
                        }
                        if (runStart >= 0) {
                            int idxCount = (runVerts >> 2) * 6;
                            if (idxCount > maxIndexCount) {
                                maxIndexCount = idxCount;
                            }
                            drawGroup.addDraw(idxCount, 0, baseVertex + runStart, sectionInfoIndex);
                        }
                    } else {
                        int idxCount = ext.xeno$getIndexCount(l);
                        if (!customIndex && idxCount > maxIndexCount) {
                            maxIndexCount = idxCount;
                        }
                        drawGroup.addDraw(idxCount, firstIndex, baseVertex, sectionInfoIndex);
                    }
                }
            }
        } finally {
            dispatcher.unlock();
            groupMap.clear();
        }

        int totalDraws = 0;
        int totalGroups = 0;
        for (int l = 0; l < layers.length; l++) {
            ArrayList<GroupScratch> lg = layerGroups[l];
            int lgSize = lg.size();
            totalGroups += lgSize;
            for (int i = 0; i < lgSize; i++) {
                totalDraws += lg.get(i).drawCount;
            }
        }

        if (totalGroups > this.xeno$groupOffsets.length) {
            int newCap = Math.max(totalGroups, this.xeno$groupOffsets.length << 1);
            this.xeno$groupOffsets = new int[newCap];
            this.xeno$groupCounts = new int[newCap];
            this.xeno$groupSlices = new GpuBufferSlice[newCap];
        }
        if (totalDraws * 5 > this.xeno$packedDraws.length) {
            this.xeno$packedDraws = new int[Math.max(totalDraws * 5, this.xeno$packedDraws.length << 1)];
        }

        int[] groupOffsets = this.xeno$groupOffsets;
        int[] groupCounts = this.xeno$groupCounts;
        int[] packedDraws = this.xeno$packedDraws;
        int groupCursor = 0;
        int drawCursor = 0;

        for (int l = 0; l < layers.length; l++) {
            ChunkSectionLayer layer = layers[l];
            ArrayList<GroupScratch> lg = layerGroups[l];
            int lgSize = lg.size();
            boolean reverseTranslucent = layer.translucent() && respectTranslucentOrder;
            for (int i = 0; i < lgSize; i++) {
                GroupScratch g = lg.get(reverseTranslucent ? (lgSize - 1 - i) : i);
                int count = g.drawCount;
                groupOffsets[groupCursor] = drawCursor;
                groupCounts[groupCursor] = count;
                groupCursor++;

                int[] src = g.drawInts;
                if (reverseTranslucent) {
                    for (int d = count - 1; d >= 0; d--) {
                        int s5 = d * 5;
                        int dst5 = drawCursor * 5;
                        packedDraws[dst5] = src[s5];
                        packedDraws[dst5 + 1] = src[s5 + 1];
                        packedDraws[dst5 + 2] = src[s5 + 2];
                        packedDraws[dst5 + 3] = src[s5 + 3];
                        packedDraws[dst5 + 4] = src[s5 + 4];
                        drawCursor++;
                    }
                } else {
                    System.arraycopy(src, 0, packedDraws, drawCursor * 5, count * 5);
                    drawCursor += count;
                }
            }
        }

        GpuBufferSlice[] groupSlices = this.xeno$groupSlices;
        dynExt.xeno$writeIndexedDrawsRaw(totalDraws, groupCursor, groupOffsets, groupCounts, packedDraws, groupSlices);

        groupCursor = 0;
        for (int l = 0; l < layers.length; l++) {
            ChunkSectionLayer layer = layers[l];
            ArrayList<GroupScratch> lg = layerGroups[l];
            int lgSize = lg.size();
            boolean reverseTranslucent = layer.translucent() && respectTranslucentOrder;
            List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect> outList = outGroups.get(layer);
            for (int i = 0; i < lgSize; i++) {
                GroupScratch g = lg.get(reverseTranslucent ? (lgSize - 1 - i) : i);
                outList.add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                    g.vertexSlice,
                    g.indexSlice,
                    g.indexType,
                    groupSlices[groupCursor],
                    g.drawCount
                ));
                groupSlices[groupCursor] = null;
                groupCursor++;
            }
        }

        GpuBufferSlice terrainUbo = dynamicGpuData.writeTerrainTransform(modelViewMatrix, atlasW, atlasH);
        GpuBufferSlice sectionInfoSlice = dynExt.xeno$writeChunkSectionsRaw(sectionInfoCount, this.xeno$sectionXyz, this.xeno$sectionVis);
        if (maxIndexCount > 0) {
            RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(maxIndexCount);
        }
        cir.setReturnValue(new ChunkSectionsToRender.DrawIndirect(terrainUbo, outGroups, maxIndexCount, sectionInfoSlice));
    }

    @Unique
    private static final class GroupScratch {
        ChunkSectionLayer layer;
        GpuBufferSlice vertexSlice;
        @Nullable GpuBufferSlice indexSlice;
        @Nullable IndexType indexType;
        int[] drawInts = new int[512 * 5];
        int drawCount;

        void addDraw(int indexCount, int firstIndex, int baseVertex, int baseInstance) {
            int idx = this.drawCount++;
            int base = idx * 5;
            if (base + 5 > this.drawInts.length) {
                this.drawInts = Arrays.copyOf(this.drawInts, this.drawInts.length << 1);
            }
            this.drawInts[base] = indexCount;
            this.drawInts[base + 1] = 1;
            this.drawInts[base + 2] = firstIndex;
            this.drawInts[base + 3] = baseVertex;
            this.drawInts[base + 4] = baseInstance;
        }
    }
}
