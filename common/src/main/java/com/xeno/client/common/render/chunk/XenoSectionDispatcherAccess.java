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

import java.nio.ByteBuffer;

public interface XenoSectionDispatcherAccess {
    boolean xeno$tryStealTask(SectionRenderDispatcher.RenderSection.SectionTask task);

    void xeno$flushStagingAndSignal();

    long xeno$getQueuedDurationNs();

    boolean xeno$enqueuePendingUpload(
            SectionRenderDispatcher.RenderSection section,
            long expectedSectionNode,
            ChunkSectionLayer layer,
            CompiledSectionMesh mesh,
            @Nullable ByteBuffer vertexBuffer,
            @Nullable ByteBuffer indexBuffer,
            boolean priority
    );

    @Nullable XenoSectionUberBuffersExtension xeno$getUberBuffers(ChunkSectionLayer layer);
}
