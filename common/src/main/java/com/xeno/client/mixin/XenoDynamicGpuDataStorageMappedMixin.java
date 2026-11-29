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
    public GpuBufferSlice xeno$writeChunkSectionInfosRaw(int count, int[] xyz, float[] visibility) {
        if (count == 0) {
            return new GpuBufferSlice(null, 0L, 0L);
        }
        GpuBuffer buffer = this.ensureRingCapacity(count);
        int startBlock = this.nextBlock;
        int stride = this.blockSize;
        GpuBufferSlice slice = buffer.slice((long) startBlock * stride, (long) count * stride);
        try (GpuBufferSlice.MappedView view = slice.map(false, true)) {
            ByteBuffer data = view.data();
            for (int i = 0; i < count; i++) {
                int base = i * stride;
                int i3 = i * 3;
                data.putInt(base, xyz[i3]);
                data.putInt(base + 4, xyz[i3 + 1]);
                data.putInt(base + 8, xyz[i3 + 2]);
                data.putFloat(base + 12, visibility[i]);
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
        int[] drawInts,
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
            for (int i = 0; i < totalDraws; i++) {
                int base = i * stride;
                int d5 = i * 5;
                data.putInt(base, drawInts[d5]);
                data.putInt(base + 4, drawInts[d5 + 1]);
                data.putInt(base + 8, drawInts[d5 + 2]);
                data.putInt(base + 12, drawInts[d5 + 3]);
                data.putInt(base + 16, drawInts[d5 + 4]);
            }
        }
        this.nextBlock = startBlock + totalDraws;
        this.lastData = null;
        for (int g = 0; g < groupCount; g++) {
            outSlices[g] = buffer.slice((long) (startBlock + groupOffsets[g]) * stride, (long) groupCounts[g] * stride);
        }
    }
}
