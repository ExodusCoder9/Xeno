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

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.xeno.client.common.render.chunk.XenoDistanceSorting;
import com.xeno.client.common.render.chunk.XenoSortStateHolder;
import com.xeno.client.common.render.chunk.XenoTranslucentQuadSorter;
import it.unimi.dsi.fastutil.ints.IntConsumer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "com.mojang.blaze3d.vertex.MeshData$SortState")
public abstract class XenoSortStateMixin implements XenoSortStateHolder {
    @Final
    @Shadow
    private CompactVectorArray centroids;

    @Final
    @Shadow
    private IndexType indexType;

    @Unique
    private XenoTranslucentQuadSorter xeno$sorter;

    @Override
    public XenoTranslucentQuadSorter xeno$getQuadSorter() {
        if (this.xeno$sorter == null && this.centroids != null) {
            int quadCount = this.centroids.size();
            float[] points = new float[quadCount * 3];
            for (int i = 0; i < quadCount; i++) {
                points[i * 3 + 0] = this.centroids.getX(i);
                points[i * 3 + 1] = this.centroids.getY(i);
                points[i * 3 + 2] = this.centroids.getZ(i);
            }
            this.xeno$sorter = new XenoTranslucentQuadSorter(points, quadCount, this.indexType);
        }
        return this.xeno$sorter;
    }

    @Override
    public void xeno$setQuadSorter(XenoTranslucentQuadSorter sorter) {
        this.xeno$sorter = sorter;
    }

    @Shadow
    private static void writeIndices(int[] startIndices, IntConsumer output) {
    }

    @Shadow
    private IntConsumer indexWriter(long pointer, IndexType indexType) {
        return null;
    }

    /**
     * @author ExodusCoder9
     * @reason buildSortedIndexBuffer
     */
    @Overwrite
    public ByteBufferBuilder.Result buildSortedIndexBuffer(ByteBufferBuilder target, VertexSorting sorting) {
        XenoTranslucentQuadSorter sorter = this.xeno$getQuadSorter();
        if (sorter != null && sorting instanceof XenoDistanceSorting(float camX, float camY, float camZ)) {
            ByteBufferBuilder.Result result = sorter.sortAndBuildIndexBuffer(target, camX, camY, camZ);
            if (result != null) {
                return result;
            }
        }
        int[] indices = sorting.sort(this.centroids);
        long ptr = target.reserve(indices.length * 6 * this.indexType.bytes);
        writeIndices(indices, this.indexWriter(ptr, this.indexType));
        return target.build();
    }
}
