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
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import com.xeno.client.common.render.texture.XenoSectionResultsExtension;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompiledSectionMesh.class)
public abstract class XenoCompiledSectionMeshMixin implements XenoCompiledSectionMeshExtension {
    @Unique
    private static final ChunkSectionLayer[] XENO_LAYERS = ChunkSectionLayer.values();

    @Unique
    private static final int LAYER_COUNT = XENO_LAYERS.length;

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
    private final int[] xeno$bufferStartOffset = new int[LAYER_COUNT];
    @Unique
    private final int[] xeno$bakedBufferOffset = new int[LAYER_COUNT];
    @Unique
    private final int[] xeno$firstIndex = new int[LAYER_COUNT];
    @Unique
    private final int[] xeno$indexCount = new int[LAYER_COUNT];
    @Unique
    private final boolean[] xeno$customIndex = new boolean[LAYER_COUNT];
    @Unique
    private final int[] xeno$groupKey = new int[LAYER_COUNT];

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

    @Unique
    private int xeno$extendedColorsMask;

    @Unique
    private boolean xeno$needsTranslucentResort = true;

    @Unique
    private volatile boolean xeno$important;

    @Unique
    private volatile boolean xeno$closed;

    @Unique
    private double xeno$lastSortCamX = Double.NaN;

    @Unique
    private double xeno$lastSortCamY;

    @Unique
    private double xeno$lastSortCamZ;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$copySectionData(TranslucencyPointOfView translucencyPointOfView, SectionCompiler.Results results, long compileTaskStartTimeNs, CallbackInfo ci) {
        ChunkSectionLayer[] layers = XENO_LAYERS;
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
            this.xeno$extendedColorsMask = ext.xeno$getExtendedColorsMask();
            this.xeno$needsTranslucentResort = ext.xeno$needsTranslucentResort();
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
        int texelBlockSize = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();
        long faceCount = Integer.toUnsignedLong(draw.indexCount()) / 6L;
        long perFaceOffset = slice.vertexBufferOffset();
        long bakedOffset = perFaceOffset + faceCount * layer.vertexBufferFaceSize();
        boolean extendedColors = (this.xeno$extendedColorsMask & (1 << layerIdx)) != 0;
        int key = 173 * 31 + vertexBuf.hashCode();
        key = key * 31 + (extendedColors ? 1 : 0);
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
        this.xeno$bufferStartOffset[layerIdx] = (int) (perFaceOffset / texelBlockSize);
        this.xeno$bakedBufferOffset[layerIdx] = (int) (bakedOffset / texelBlockSize);
        this.xeno$firstIndex[layerIdx] = firstIdx;
        this.xeno$indexCount[layerIdx] = draw.indexCount();
        this.xeno$customIndex[layerIdx] = hasCustomIndex;
        this.xeno$groupKey[layerIdx] = key;
        if (this.isVertexBufferUploaded(layer) && (!hasCustomIndex || this.isIndexBufferUploaded(layer))) {
            this.xeno$sliceState[layerIdx] = 2;
        }
        return true;
    }

    @Inject(method = "setVertexBufferUploaded", at = @At("HEAD"))
    private void xeno$invalidateOnVertexUpload(ChunkSectionLayer layer, CallbackInfo ci) {
        this.xeno$sliceState[layer.ordinal()] = 0;
    }

    @Inject(method = "setIndexBufferUploaded", at = @At("HEAD"))
    private void xeno$invalidateOnIndexUpload(ChunkSectionLayer layer, CallbackInfo ci) {
        this.xeno$sliceState[layer.ordinal()] = 0;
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
    public int xeno$getBufferStartOffset(int layerIdx) {
        return this.xeno$bufferStartOffset[layerIdx];
    }

    @Override
    public int xeno$getBakedBufferOffset(int layerIdx) {
        return this.xeno$bakedBufferOffset[layerIdx];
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

    @Override
    public boolean xeno$hasExtendedColors(int layerIdx) {
        return (this.xeno$extendedColorsMask & (1 << layerIdx)) != 0;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void xeno$onClose(CallbackInfo ci) {
        this.xeno$closed = true;
    }

    @Override
    public boolean xeno$needsTranslucentResort() {
        return this.xeno$needsTranslucentResort;
    }

    @Override
    public boolean xeno$isImportant() {
        return this.xeno$important;
    }

    @Override
    public void xeno$setImportant(boolean important) {
        this.xeno$important = important;
    }

    @Override
    public boolean xeno$isClosed() {
        return this.xeno$closed;
    }

    @Override
    public boolean xeno$shouldScheduleResort(Vec3 camPos, double centerX, double centerY, double centerZ) {
        if (!this.xeno$needsTranslucentResort) {
            return false;
        }
        if (Double.isNaN(this.xeno$lastSortCamX)) {
            return true;
        }
        double mx = camPos.x - this.xeno$lastSortCamX;
        double my = camPos.y - this.xeno$lastSortCamY;
        double mz = camPos.z - this.xeno$lastSortCamZ;
        double moveSq = mx * mx + my * my + mz * mz;

        double dx = camPos.x - centerX;
        double dy = camPos.y - centerY;
        double dz = camPos.z - centerZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        double thresholdSq = Math.max(1.0, distSq * 0.0025);
        return moveSq >= thresholdSq;
    }

    @Override
    public void xeno$recordResortPosition(Vec3 camPos) {
        this.xeno$lastSortCamX = camPos.x;
        this.xeno$lastSortCamY = camPos.y;
        this.xeno$lastSortCamZ = camPos.z;
    }
}
