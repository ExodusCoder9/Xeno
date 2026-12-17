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

package com.xeno.client.mixin.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.entity.XenoBufferWriter;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.nio.ByteOrder;
import java.util.Map;

@Mixin(QuadParticleRenderState.class)
public abstract class XenoQuadParticleRenderStateMixin {
    @Unique
    private static final boolean XENO$IS_LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

    @Shadow
    @Final
    private Map<SingleQuadParticle.Layer, ?> particles;

    @Shadow
    protected abstract void renderRotatedQuad(
            VertexConsumer builder,
            float x, float y, float z,
            float xRot, float yRot, float zRot, float wRot,
            float scale,
            float u0, float u1, float v0, float v1,
            int color, int lightCoords
    );

    /**
     * @author ExodusCoder9
     * @reason buildLayer
     */
    @Overwrite
    public void buildLayer(
        SingleQuadParticle.Layer layer,
        VertexConsumer bufferBuilder
    ) {
        Object rawStorage = this.particles.get(layer);
        if (rawStorage == null) {
            return;
        }

        XenoQuadParticleStorageAccessor storage = (XenoQuadParticleStorageAccessor) rawStorage;
        int count = storage.xeno$getCount();
        if (count <= 0) {
            return;
        }

        float[] floats = storage.xeno$getFloatValues();
        int[] ints = storage.xeno$getIntValues();

        if (!XenoConfig.isParticleBatching()
                || !(bufferBuilder instanceof XenoBufferWriter writer)
                || !writer.xeno$isParticleFormat()) {
            for (int i = 0; i < count; i++) {
                int fBase = i * 12;
                int iBase = i * 2;
                this.renderRotatedQuad(
                    bufferBuilder,
                    floats[fBase], floats[fBase + 1], floats[fBase + 2],
                    floats[fBase + 4], floats[fBase + 5], floats[fBase + 6], floats[fBase + 7],
                    floats[fBase + 3],
                    floats[fBase + 8], floats[fBase + 9], floats[fBase + 10], floats[fBase + 11],
                    ints[iBase], ints[iBase + 1]
                );
            }
            return;
        }

        long ptr = writer.xeno$reserveVertices(count * 4);

        for (int i = 0; i < count; i++) {
            int fBase = i * 12;
            float x = floats[fBase];
            float y = floats[fBase + 1];
            float z = floats[fBase + 2];
            float qx = floats[fBase + 3];
            float qy = floats[fBase + 4];
            float qz = floats[fBase + 5];
            float qw = floats[fBase + 6];
            float size = floats[fBase + 7];
            float u0 = floats[fBase + 8];
            float u1 = floats[fBase + 9];
            float v0 = floats[fBase + 10];
            float v1 = floats[fBase + 11];

            int iBase = i * 2;
            int abgr = ARGB.toABGR(ints[iBase]);
            int light = ints[iBase + 1];

            float xx = qx * qx;
            float yy = qy * qy;
            float zz = qz * qz;
            float xy = qx * qy;
            float xz = qx * qz;
            float yz = qy * qz;
            float wx = qw * qx;
            float wy = qw * qy;
            float wz = qw * qz;

            float axX = (1.0F - 2.0F * (yy + zz)) * size;
            float axY = (2.0F * (xy + wz)) * size;
            float axZ = (2.0F * (xz - wy)) * size;

            float ayX = (2.0F * (xy - wz)) * size;
            float ayY = (1.0F - 2.0F * (xx + zz)) * size;
            float ayZ = (2.0F * (yz + wx)) * size;

            int u0Bits = Float.floatToRawIntBits(u0);
            int u1Bits = Float.floatToRawIntBits(u1);
            int v0Bits = Float.floatToRawIntBits(v0);
            int v1Bits = Float.floatToRawIntBits(v1);

            xeno$writeParticleVertex(ptr, x + axX - ayX, y + axY - ayY, z + axZ - ayZ, u1Bits, v1Bits, abgr, light);
            xeno$writeParticleVertex(ptr + 28L, x + axX + ayX, y + axY + ayY, z + axZ + ayZ, u1Bits, v0Bits, abgr, light);
            xeno$writeParticleVertex(ptr + 56L, x - axX + ayX, y - axY + ayY, z - axZ + ayZ, u0Bits, v0Bits, abgr, light);
            xeno$writeParticleVertex(ptr + 84L, x - axX - ayX, y - axY - ayY, z - axZ - ayZ, u0Bits, v1Bits, abgr, light);

            ptr += 112L;
        }
    }

    @Unique
    private static void xeno$writeParticleVertex(
        long ptr,
        float vx,
        float vy,
        float vz,
        int uBits,
        int vBits,
        int abgr,
        int light
    ) {
        MemoryAccess.putLong(ptr, MemoryAccess.packFloats(vx, vy));
        MemoryAccess.putLong(ptr + 8L, MemoryAccess.packInts(Float.floatToRawIntBits(vz), uBits));
        MemoryAccess.putLong(ptr + 16L, MemoryAccess.packInts(vBits, abgr));
        if (XENO$IS_LITTLE_ENDIAN) {
            MemoryAccess.putInt(ptr + 24L, light);
        } else {
            MemoryAccess.putShort(ptr + 24L, (short) (light & 0xFFFF));
            MemoryAccess.putShort(ptr + 26L, (short) ((light >>> 16) & 0xFFFF));
        }
    }
}
