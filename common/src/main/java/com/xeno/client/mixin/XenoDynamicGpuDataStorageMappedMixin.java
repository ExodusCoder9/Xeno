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
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.XenoDynamicGpuDataStorageMappedExtension;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.nio.ByteBuffer;

@Mixin(DynamicGpuDataStorageMapped.class)
public abstract class XenoDynamicGpuDataStorageMappedMixin implements XenoDynamicGpuDataStorageMappedExtension {
    @Shadow
    @Final
    private int blockSize;

    @Shadow
    private MappableRingBuffer ringBuffer;

    @Shadow
    private int nextBlock;

    @Shadow
    private int capacity;

    @Shadow
    private DynamicGpuDataStorage.@Nullable DynamicGpuData lastData;

    @Shadow
    protected abstract void resizeBuffers(int newCapacity);

    @Unique
    private GpuBuffer ensureRingCapacity(int count) {
        if (this.nextBlock + count > this.capacity) {
            int target = Math.max(this.capacity + 1, this.nextBlock + count);
            this.resizeBuffers(Mth.smallestEncompassingPowerOfTwo(target));
        }
        return this.ringBuffer.currentBuffer();
    }

    @Override
    public GpuBufferSlice xeno$writeChunkSectionInfosRaw(int count, long xyzAddr, long visibilityAddr) {
        if (count == 0) {
            return new GpuBufferSlice(null, 0L, 0L);
        }
        GpuBuffer buffer = this.ensureRingCapacity(count);
        int startBlock = this.nextBlock;
        int stride = this.blockSize;
        GpuBufferSlice slice = buffer.slice((long) startBlock * stride, (long) count * stride);
        try (GpuBufferSlice.MappedView view = slice.map(false, true)) {
            ByteBuffer data = view.data();
            long dstBase = data.isDirect() ? MemoryAccess.getAddress(data) : 0L;
            if (dstBase != 0L) {
                long dst = dstBase + data.position();
                for (int i = 0; i < count; i++) {
                    long i12 = (long) i * 12L;
                    MemoryAccess.putInt(dst, MemoryAccess.getInt(xyzAddr + i12));
                    MemoryAccess.putInt(dst + 4L, MemoryAccess.getInt(xyzAddr + i12 + 4L));
                    MemoryAccess.putInt(dst + 8L, MemoryAccess.getInt(xyzAddr + i12 + 8L));
                    MemoryAccess.putFloat(dst + 12L, MemoryAccess.getFloat(visibilityAddr + (long) i * 4L));
                    dst += stride;
                }
            } else {
                for (int i = 0; i < count; i++) {
                    int base = i * stride;
                    long i12 = (long) i * 12L;
                    data.putInt(base, MemoryAccess.getInt(xyzAddr + i12));
                    data.putInt(base + 4, MemoryAccess.getInt(xyzAddr + i12 + 4L));
                    data.putInt(base + 8, MemoryAccess.getInt(xyzAddr + i12 + 8L));
                    data.putFloat(base + 12, MemoryAccess.getFloat(visibilityAddr + (long) i * 4L));
                }
            }
        }
        this.nextBlock = startBlock + count;
        this.lastData = null;
        return slice;
    }

    @Override
    public void xeno$writeIndexedDrawsRaw(
        int totalDraws,
        int groupCount,
        int[] groupOffsets,
        int[] groupCounts,
        long drawsAddr,
        GpuBufferSlice[] outSlices
    ) {
        if (totalDraws == 0) {
            return;
        }
        GpuBuffer buffer = this.ensureRingCapacity(totalDraws);
        int startBlock = this.nextBlock;
        int stride = this.blockSize;
        GpuBufferSlice fullSlice = buffer.slice((long) startBlock * stride, (long) totalDraws * stride);
        try (GpuBufferSlice.MappedView view = fullSlice.map(false, true)) {
            ByteBuffer data = view.data();
            long dstBase = data.isDirect() ? MemoryAccess.getAddress(data) : 0L;
            if (dstBase != 0L) {
                long dst = dstBase + data.position();
                if (stride == 20) {
                    MemoryAccess.copyMemory(drawsAddr, dst, (long) totalDraws * 20L);
                } else {
                    for (int i = 0; i < totalDraws; i++) {
                        long d20 = drawsAddr + (long) i * 20L;
                        MemoryAccess.putInt(dst, MemoryAccess.getInt(d20));
                        MemoryAccess.putInt(dst + 4L, MemoryAccess.getInt(d20 + 4L));
                        MemoryAccess.putInt(dst + 8L, MemoryAccess.getInt(d20 + 8L));
                        MemoryAccess.putInt(dst + 12L, MemoryAccess.getInt(d20 + 12L));
                        MemoryAccess.putInt(dst + 16L, MemoryAccess.getInt(d20 + 16L));
                        dst += stride;
                    }
                }
            } else {
                for (int i = 0; i < totalDraws; i++) {
                    int base = i * stride;
                    long d20 = (long) i * 20L;
                    data.putInt(base, MemoryAccess.getInt(drawsAddr + d20));
                    data.putInt(base + 4, MemoryAccess.getInt(drawsAddr + d20 + 4L));
                    data.putInt(base + 8, MemoryAccess.getInt(drawsAddr + d20 + 8L));
                    data.putInt(base + 12, MemoryAccess.getInt(drawsAddr + d20 + 12L));
                    data.putInt(base + 16, MemoryAccess.getInt(drawsAddr + d20 + 16L));
                }
            }
        }
        this.nextBlock = startBlock + totalDraws;
        this.lastData = null;
        for (int g = 0; g < groupCount; g++) {
            outSlices[g] = buffer.slice((long) (startBlock + groupOffsets[g]) * stride, (long) groupCounts[g] * stride);
        }
    }
}
