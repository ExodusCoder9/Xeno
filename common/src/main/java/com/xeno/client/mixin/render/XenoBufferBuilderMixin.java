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
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.xeno.client.common.memory.MemoryAccess;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteOrder;

@Mixin(BufferBuilder.class)
public abstract class XenoBufferBuilderMixin implements VertexConsumer {
    @Final @Shadow
    private boolean blockFormat;
    @Final @Shadow
    private boolean entityFormat;
    @Shadow
    private long beginVertex() { return 0L; }

    @Unique
    private static final boolean IS_LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    @Unique
    private boolean xeno$particleFormat;
    @Unique
    private boolean xeno$positionColorTexLightmapFormat;
    @Unique
    private static final ThreadLocal<Vector3f> XENO$SCRATCH_NORMAL = ThreadLocal.withInitial(Vector3f::new);
    @Unique
    private static final ThreadLocal<Vector3f> XENO$SCRATCH_POS = ThreadLocal.withInitial(Vector3f::new);

    @Inject(method = "<init>(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;Lcom/mojang/renderpearl/api/pipeline/PrimitiveTopology;Lcom/mojang/blaze3d/vertex/VertexFormat;)V", at = @At("RETURN"))
    private void onInit(ByteBufferBuilder buffer, PrimitiveTopology primitiveTopology, VertexFormat format, CallbackInfo ci) {
        this.xeno$particleFormat = (format == DefaultVertexFormat.PARTICLE);
        this.xeno$positionColorTexLightmapFormat = (format == DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
    }

    @Override
    public @NonNull VertexConsumer addVertex(Matrix4fc mat, float x, float y, float z) {
        Vector3f pos = XENO$SCRATCH_POS.get();
        mat.transformPosition(x, y, z, pos);
        return this.addVertex(pos.x(), pos.y(), pos.z());
    }

    @Override
    public @NonNull VertexConsumer setNormal(PoseStack.Pose pose, float nx, float ny, float nz) {
        Vector3f normal = pose.transformNormal(nx, ny, nz, XENO$SCRATCH_NORMAL.get());
        return this.setNormal(normal.x(), normal.y(), normal.z());
    }

    @Override
    public void putBakedQuad(PoseStack.@NonNull Pose pose, @NonNull BakedQuad quad, @NonNull QuadInstance instance) {
        if (!(this.blockFormat || this.entityFormat || this.xeno$positionColorTexLightmapFormat)) {
            VertexConsumer.super.putBakedQuad(pose, quad, instance);
            return;
        }

        Vector3f normal = pose.transformNormal(quad.direction().getUnitVec3f(), XENO$SCRATCH_NORMAL.get());
        float nx = normal.x();
        float ny = normal.y();
        float nz = normal.z();

        Matrix4f mat = pose.pose();
        Vector3f pos = XENO$SCRATCH_POS.get();
        int emission = quad.materialInfo().lightEmission();
        int overlay = instance.overlayCoords();

        for (int i = 0; i < 4; i++) {
            Vector3fc p = quad.position(i);
            mat.transformPosition(p.x(), p.y(), p.z(), pos);
            long packedUv = quad.packedUV(i);
            this.addVertex(
                pos.x(), pos.y(), pos.z(),
                net.minecraft.util.ARGB.scaleRGB(instance.getColor(), instance.getBrightness(i)),
                UVPair.unpackU(packedUv), UVPair.unpackV(packedUv),
                overlay,
                instance.getLightCoordsWithEmission(i, emission),
                nx, ny, nz
            );
        }
    }

    /**
     * @author ExodusCoder9
     * @reason addVertex
     */
    @Overwrite
    public void addVertex(
        final float x, final float y, final float z, 
        final int color, 
        final float u, final float v, 
        final int overlayCoords, final int lightCoords, 
        final float nx, final float ny, final float nz
    ) {
        if (this.blockFormat || this.xeno$positionColorTexLightmapFormat) {
            long ptr = this.beginVertex();
            MemoryAccess.putLong(ptr, MemoryAccess.packFloats(x, y));
            MemoryAccess.putLong(ptr + 8L, MemoryAccess.packInts(Float.floatToRawIntBits(z), ARGB.toABGR(color)));
            MemoryAccess.putLong(ptr + 16L, MemoryAccess.packFloats(u, v));
            xeno$putPackedUv(ptr + 24L, lightCoords);
        } else if (this.entityFormat) {
            long ptr = this.beginVertex();
            MemoryAccess.putLong(ptr, MemoryAccess.packFloats(x, y));
            MemoryAccess.putLong(ptr + 8L, MemoryAccess.packInts(Float.floatToRawIntBits(z), ARGB.toABGR(color)));
            MemoryAccess.putLong(ptr + 16L, MemoryAccess.packFloats(u, v));
            xeno$putPackedUv(ptr + 24L, overlayCoords);
            xeno$putPackedUv(ptr + 28L, lightCoords);
            xeno$putNormals(ptr + 32L, nx, ny, nz);
        } else if (this.xeno$particleFormat) {
            long ptr = this.beginVertex();
            MemoryAccess.putLong(ptr, MemoryAccess.packFloats(x, y));
            MemoryAccess.putLong(ptr + 8L, MemoryAccess.packInts(Float.floatToRawIntBits(z), Float.floatToRawIntBits(u)));
            MemoryAccess.putLong(ptr + 16L, MemoryAccess.packInts(Float.floatToRawIntBits(v), ARGB.toABGR(color)));
            xeno$putPackedUv(ptr + 24L, lightCoords);
        } else {
            this.addVertex(x, y, z).setColor(color).setUv(u, v).setOverlay(overlayCoords).setLight(lightCoords).setNormal(nx, ny, nz);
        }
    }

    @Unique
    private static void xeno$putPackedUv(long pointer, int packedUv) {
        if (IS_LITTLE_ENDIAN) {
            MemoryAccess.putInt(pointer, packedUv);
        } else {
            MemoryAccess.putShort(pointer, (short)(packedUv & 65535));
            MemoryAccess.putShort(pointer + 2L, (short)(packedUv >> 16 & 65535));
        }
    }

    @Unique
    private static void xeno$putNormals(long pointer, float nx, float ny, float nz) {
        MemoryAccess.putByte(pointer, xeno$normalIntValue(nx));
        MemoryAccess.putByte(pointer + 1L, xeno$normalIntValue(ny));
        MemoryAccess.putByte(pointer + 2L, xeno$normalIntValue(nz));
    }

    @Unique
    private static byte xeno$normalIntValue(float c) {
        return (byte)((int)(Math.clamp(c, -1.0F, 1.0F) * 127.0F) & 0xFF);
    }
}
