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

import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.xeno.client.common.render.chunk.XenoSectionUberBuffersExtension;
import net.minecraft.client.renderer.chunk.SectionMesh;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$SectionUberBuffers")
public abstract class XenoSectionUberBuffersMixin implements XenoSectionUberBuffersExtension {
    @Shadow
    @Final
    private UberGpuBuffer<SectionMesh> vertexBuffer;

    @Shadow
    @Final
    private UberGpuBuffer<SectionMesh> indexBuffer;

    @Override
    public UberGpuBuffer<SectionMesh> xeno$vertexBuffer() {
        return this.vertexBuffer;
    }

    @Override
    public UberGpuBuffer<SectionMesh> xeno$indexBuffer() {
        return this.indexBuffer;
    }
}
