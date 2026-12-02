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

package com.xeno.client.common.render;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;

public interface XenoDynamicGpuDataExtension {
    boolean xeno$supportsZeroAllocIndirect();

    GpuBufferSlice xeno$writeChunkSectionsRaw(int count, long xyzAddr, long visibilityAddr);

    void xeno$writeIndexedDrawsRaw(
        int totalDraws,
        int groupCount,
        int[] groupOffsets,
        int[] groupCounts,
        long drawsAddr,
        GpuBufferSlice[] outSlices
    );
}
