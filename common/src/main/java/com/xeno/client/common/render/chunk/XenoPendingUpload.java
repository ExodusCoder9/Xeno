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

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;

public final class XenoPendingUpload {
    public final SectionRenderDispatcher.RenderSection section;
    public final long expectedSectionNode;
    public final ChunkSectionLayer layer;
    public final CompiledSectionMesh mesh;
    public final XenoUploadBufferPool.@Nullable Slice vertexSlice;
    public final XenoUploadBufferPool.@Nullable Slice indexSlice;
    public final boolean fromCompile;
    public final int byteSize;

    public XenoPendingUpload(
            SectionRenderDispatcher.RenderSection section,
            long expectedSectionNode,
            ChunkSectionLayer layer,
            CompiledSectionMesh mesh,
            XenoUploadBufferPool.@Nullable Slice vertexSlice,
            XenoUploadBufferPool.@Nullable Slice indexSlice
    ) {
        this.section = section;
        this.expectedSectionNode = expectedSectionNode;
        this.layer = layer;
        this.mesh = mesh;
        this.vertexSlice = vertexSlice;
        this.indexSlice = indexSlice;
        this.fromCompile = vertexSlice != null;
        this.byteSize = (vertexSlice != null ? vertexSlice.size() : 0) + (indexSlice != null ? indexSlice.size() : 0);
    }

    public void releaseSlices() {
        if (this.vertexSlice != null) {
            this.vertexSlice.release();
        }
        if (this.indexSlice != null) {
            this.indexSlice.release();
        }
    }
}
