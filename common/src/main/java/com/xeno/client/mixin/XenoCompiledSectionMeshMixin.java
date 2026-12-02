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

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import com.xeno.client.common.render.texture.XenoSectionResultsExtension;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompiledSectionMesh.class)
public abstract class XenoCompiledSectionMeshMixin implements XenoCompiledSectionMeshExtension {
    @Unique
    private static final Direction[] XENO_DIRECTIONS = Direction.values();
    @Unique
    private static final int LAYER_COUNT = ChunkSectionLayer.values().length;

    @Shadow
    @Final
    private VisibilitySet visibilitySet;

    @Shadow
    public abstract SectionMesh.@Nullable SectionDraw getSectionDraw(ChunkSectionLayer layer);

    @Shadow
    public abstract boolean isVertexBufferUploaded(ChunkSectionLayer layer);

    @Shadow
    public abstract boolean isIndexBufferUploaded(ChunkSectionLayer layer);

    @Unique
    private int @Nullable [] @Nullable [] xeno$facingRanges;

    @Unique
    private final byte[] xeno$sliceState = new byte[LAYER_COUNT];
    @Unique
    private final GpuBufferSlice[] xeno$vertexSlice = new GpuBufferSlice[LAYER_COUNT];
    @Unique
    private final GpuBufferSlice[] xeno$indexSlice = new GpuBufferSlice[LAYER_COUNT];
    @Unique
    private final IndexType[] xeno$indexType = new IndexType[LAYER_COUNT];
    @Unique
    private final int[] xeno$baseVertex = new int[LAYER_COUNT];
    @Unique
    private final int[] xeno$firstIndex = new int[LAYER_COUNT];
    @Unique
    private final int[] xeno$indexCount = new int[LAYER_COUNT];
    @Unique
    private final boolean[] xeno$customIndex = new boolean[LAYER_COUNT];
    @Unique
    private final int[] xeno$groupKey = new int[LAYER_COUNT];

    @Unique
    private long xeno$visibilityMask;

    @Unique
    private long @Nullable [] xeno$directionalMasks;

    @Unique
    private boolean xeno$hasTightBounds;

    @Unique
    private float xeno$minX, xeno$minY, xeno$minZ;

    @Unique
    private float xeno$maxX, xeno$maxY, xeno$maxZ;

    @Unique
    private TextureAtlasSprite @Nullable [] xeno$animatedSprites;

    @Unique
    private int xeno$activeLayersMask;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$copySectionData(TranslucencyPointOfView translucencyPointOfView, SectionCompiler.Results results, long compileTaskStartTimeNs, CallbackInfo ci) {
        ChunkSectionLayer[] layers = ChunkSectionLayer.values();
        int activeMask = 0;
        for (int i = 0; i < layers.length; i++) {
            if (results.renderedLayers.containsKey(layers[i])) {
                activeMask |= 1 << i;
            }
        }
        this.xeno$activeLayersMask = activeMask;

        if ((Object) results instanceof XenoSectionResultsExtension ext) {
            this.xeno$directionalMasks = ext.xeno$getDirectionalMasks();
            this.xeno$animatedSprites = ext.xeno$getAnimatedSprites();
            for (int i = 0; i < layers.length; i++) {
                int[] ranges = ext.xeno$getFacingRanges(layers[i]);
                if (ranges != null) {
                    if (this.xeno$facingRanges == null) {
                        this.xeno$facingRanges = new int[layers.length][];
                    }
                    this.xeno$facingRanges[i] = ranges;
                }
            }

            if (ext.xeno$hasTightBounds()) {
                this.xeno$hasTightBounds = true;
                this.xeno$minX = ext.xeno$minX();
                this.xeno$minY = ext.xeno$minY();
                this.xeno$minZ = ext.xeno$minZ();
                this.xeno$maxX = ext.xeno$maxX();
                this.xeno$maxY = ext.xeno$maxY();
                this.xeno$maxZ = ext.xeno$maxZ();
            }
        }

        if (this.xeno$directionalMasks != null) {
            if (this.xeno$directionalMasks.length > 0) {
                this.xeno$visibilityMask = this.xeno$directionalMasks[0];
            }
            return;
        }
        long mask = 0L;
        VisibilitySet vis = this.visibilitySet;
        if (vis != null) {
            for (int exit = 0; exit < 6; exit++) {
                Direction exitDir = XENO_DIRECTIONS[exit];
                int rowShift = exit * 6;
                for (int enter = 0; enter < 6; enter++) {
                    if (vis.visibilityBetween(XENO_DIRECTIONS[enter].getOpposite(), exitDir)) {
                        mask |= 1L << (rowShift + enter);
                    }
                }
            }
        }
        this.xeno$visibilityMask = mask;
    }

    @Override
    public int @Nullable [] xeno$getFacingRanges(ChunkSectionLayer layer) {
        return this.xeno$facingRanges != null ? this.xeno$facingRanges[layer.ordinal()] : null;
    }

    @Override
    public boolean xeno$ensureLayerSlice(int layerIdx, ChunkSectionLayer layer, SectionRenderDispatcher dispatcher) {
        byte state = this.xeno$sliceState[layerIdx];
        if (state == 2) {
            return true;
        }
        if (state == 1) {
            return false;
        }
        SectionMesh.SectionDraw draw = this.getSectionDraw(layer);
        if (draw == null) {
            this.xeno$sliceState[layerIdx] = 1;
            return false;
        }
        SectionRenderDispatcher.RenderSectionBufferSlice slice = dispatcher.getRenderSectionSlice((SectionMesh) this, layer);
        if (slice == null) {
            return false;
        }
        boolean hasCustomIndex = draw.hasCustomIndexBuffer();
        GpuBuffer indexBuf = slice.indexBuffer();
        if (hasCustomIndex && indexBuf == null) {
            return false;
        }
        GpuBuffer vertexBuf = slice.vertexBuffer();
        int vertexSize = layer.pipeline(false).getVertexFormatBinding(0).getVertexSize();
        int key = 173 * 31 + vertexBuf.hashCode();
        int firstIdx = 0;
        IndexType idxType = null;
        if (hasCustomIndex) {
            idxType = draw.indexType();
            key = key * 31 + indexBuf.hashCode();
            key = key * 31 + idxType.hashCode();
            firstIdx = (int) (slice.indexBufferOffset() / idxType.bytes);
            this.xeno$indexSlice[layerIdx] = indexBuf.slice();
        } else {
            this.xeno$indexSlice[layerIdx] = null;
        }
        this.xeno$vertexSlice[layerIdx] = vertexBuf.slice();
        this.xeno$indexType[layerIdx] = idxType;
        this.xeno$baseVertex[layerIdx] = (int) (slice.vertexBufferOffset() / vertexSize);
        this.xeno$firstIndex[layerIdx] = firstIdx;
        this.xeno$indexCount[layerIdx] = draw.indexCount();
        this.xeno$customIndex[layerIdx] = hasCustomIndex;
        this.xeno$groupKey[layerIdx] = key;
        if (!hasCustomIndex && !layer.translucent() && this.isVertexBufferUploaded(layer)) {
            this.xeno$sliceState[layerIdx] = 2;
        }
        return true;
    }

    @Override
    public @Nullable GpuBufferSlice xeno$getVertexSlice(int layerIdx) {
        return this.xeno$vertexSlice[layerIdx];
    }

    @Override
    public @Nullable GpuBufferSlice xeno$getIndexSlice(int layerIdx) {
        return this.xeno$indexSlice[layerIdx];
    }

    @Override
    public @Nullable IndexType xeno$getIndexType(int layerIdx) {
        return this.xeno$indexType[layerIdx];
    }

    @Override
    public int xeno$getBaseVertex(int layerIdx) {
        return this.xeno$baseVertex[layerIdx];
    }

    @Override
    public int xeno$getFirstIndex(int layerIdx) {
        return this.xeno$firstIndex[layerIdx];
    }

    @Override
    public int xeno$getIndexCount(int layerIdx) {
        return this.xeno$indexCount[layerIdx];
    }

    @Override
    public boolean xeno$hasCustomIndexBuffer(int layerIdx) {
        return this.xeno$customIndex[layerIdx];
    }

    @Override
    public int xeno$getDrawGroupKey(int layerIdx) {
        return this.xeno$groupKey[layerIdx];
    }

    @Override
    public long xeno$getVisibilityMask() {
        return this.xeno$visibilityMask;
    }

    @Override
    public long @Nullable [] xeno$getDirectionalMasks() {
        return this.xeno$directionalMasks;
    }

    @Override
    public boolean xeno$hasTightBounds() {
        return this.xeno$hasTightBounds;
    }

    @Override
    public float xeno$minX() {
        return this.xeno$minX;
    }

    @Override
    public float xeno$minY() {
        return this.xeno$minY;
    }

    @Override
    public float xeno$minZ() {
        return this.xeno$minZ;
    }

    @Override
    public float xeno$maxX() {
        return this.xeno$maxX;
    }

    @Override
    public float xeno$maxY() {
        return this.xeno$maxY;
    }

    @Override
    public float xeno$maxZ() {
        return this.xeno$maxZ;
    }

    @Override
    public TextureAtlasSprite @Nullable [] xeno$getAnimatedSprites() {
        return this.xeno$animatedSprites;
    }

    @Override
    public int xeno$getActiveLayersMask() {
        return this.xeno$activeLayersMask;
    }
}
