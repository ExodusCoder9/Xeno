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

import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.chunk.XenoSectionLayerBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

import java.nio.ByteBuffer;

@Mixin(MeshData.class)
public abstract class XenoMeshDataMixin {
    @Unique
    private static final float BAKED_POS_SCALE = 1.0F / 65536.0F;
    @Unique
    private static final float BAKED_POS_BIAS = -8.0F;

    /**
     * @author ExodusCoder9
     * @reason Decode Quad Centroids From Per Face Data using MemoryAccess
     */
    @Overwrite
    public static void decodeQuadCentroidsFromPerFaceData(
        ByteBuffer vertexBuffer, int vertexCount, ChunkSectionLayer layer, CompactVectorArray output, int outputIndex
    ) {
        int pos = vertexBuffer.position();
        int faceSize = layer.vertexBufferFaceSize();
        int bakedFaceSize = Boolean.TRUE.equals(XenoSectionLayerBuffer.XENO_EXTENDED_BAKED_STRIDE.get())
            ? XenoSectionLayerBuffer.EXTENDED_BAKED_FACE_SIZE
            : layer.vertexBufferBakedFaceSize();
        int bakedCornerSize = bakedFaceSize / 4;
        int quadCount = vertexCount / 4;
        int bakedRegionOffset = pos + quadCount * faceSize;
        long baseAddress = MemoryAccess.getAddress(vertexBuffer);

        for (int i = 0; i < quadCount; i++) {
            long faceAddr = baseAddress + pos + (long) i * faceSize;
            int posPacked = MemoryAccess.getInt(faceAddr);
            int bakedIdx = (MemoryAccess.getInt(faceAddr + 4L) >>> 16) & 0xFFFF;

            float ox = SectionBufferBuilder.unpackPositionChannel(posPacked);
            float oy = SectionBufferBuilder.unpackPositionChannel(posPacked >>> 8);
            float oz = SectionBufferBuilder.unpackPositionChannel(posPacked >>> 16);

            long bakedBase = baseAddress + bakedRegionOffset + (long) bakedIdx * bakedFaceSize;
            long c2 = bakedBase + (long) bakedCornerSize * 2L;

            int w0a = MemoryAccess.getInt(bakedBase);
            int w1a = MemoryAccess.getInt(bakedBase + 4L);
            float x0 = (w0a & 0x1FFFFF) * BAKED_POS_SCALE + BAKED_POS_BIAS + ox;
            float y0 = (w1a & 0x1FFFFF) * BAKED_POS_SCALE + BAKED_POS_BIAS + oy;
            float z0 = (((w0a >>> 21) & 0x7FF) | ((w1a >>> 21) << 11)) * BAKED_POS_SCALE + BAKED_POS_BIAS + oz;

            int w0b = MemoryAccess.getInt(c2);
            int w1b = MemoryAccess.getInt(c2 + 4L);
            float x1 = (w0b & 0x1FFFFF) * BAKED_POS_SCALE + BAKED_POS_BIAS + ox;
            float y1 = (w1b & 0x1FFFFF) * BAKED_POS_SCALE + BAKED_POS_BIAS + oy;
            float z1 = (((w0b >>> 21) & 0x7FF) | ((w1b >>> 21) << 11)) * BAKED_POS_SCALE + BAKED_POS_BIAS + oz;

            output.set(outputIndex + i, (x0 + x1) * 0.5F, (y0 + y1) * 0.5F, (z0 + z1) * 0.5F);
        }
    }
}
