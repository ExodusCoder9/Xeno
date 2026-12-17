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

package com.xeno.client.mixin.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.xeno.client.common.render.entity.XenoBufferWriter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements XenoBufferWriter {
    @Shadow private int vertices;
    @Final
    @Shadow private ByteBufferBuilder buffer;
    @Final
    @Shadow private int vertexSize;
    @Final
    @Shadow private boolean entityFormat;
    @Final
    @Shadow private VertexFormat format;
    @Final
    @Shadow private PrimitiveTopology primitiveTopology;
    @Shadow private long vertexPointer;
    @Shadow private int elementsToFill;
    @Shadow private boolean building;

    @Shadow private void ensureBuilding() {}
    @Shadow private void endLastVertex() {}

    @Override
    public boolean xeno$isEntityFormat() {
        return this.entityFormat;
    }

    @Override
    public boolean xeno$isGlyphFormat() {
        return this.format == DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR;
    }

    @Override
    public boolean xeno$isParticleFormat() {
        return this.format == DefaultVertexFormat.PARTICLE;
    }

    @Override
    public long xeno$reserveVertices(int count) {
        this.ensureBuilding();
        this.endLastVertex();
        this.vertices += count;
        return this.buffer.reserve(this.vertexSize * count);
    }

    @Override
    public boolean xeno$matches(PrimitiveTopology topology, VertexFormat format) {
        return this.primitiveTopology == topology && this.format == format;
    }

    @Override
    public void xeno$resetForReuse() {
        this.vertices = 0;
        this.vertexPointer = -1L;
        this.elementsToFill = 0;
        this.building = true;
    }
}
