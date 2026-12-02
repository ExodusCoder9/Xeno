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

package com.xeno.client.common.render.chunk;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.texture.XenoSpriteTracker;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;
import org.lwjgl.system.MemoryUtil;

import java.util.Arrays;
import java.util.Set;

public final class XenoSectionLayerBuffer implements VertexConsumer {
    public static final int FACING_COUNT = 7;
    public static final int FACING_UNASSIGNED = 6;
    private static final int DOWN_ORDINAL = Direction.DOWN.ordinal();
    private static final int UP_ORDINAL = Direction.UP.ordinal();
    private static final int NORTH_ORDINAL = Direction.NORTH.ordinal();
    private static final int SOUTH_ORDINAL = Direction.SOUTH.ordinal();
    private static final int WEST_ORDINAL = Direction.WEST.ordinal();
    private static final int EAST_ORDINAL = Direction.EAST.ordinal();
    private static final int VERTEX_SIZE = 16;
    private static final long Q_COLOR0 = MemoryAccess.fieldOffset(QuadInstance.class, "color0");
    private static final long Q_COLOR1 = MemoryAccess.fieldOffset(QuadInstance.class, "color1");
    private static final long Q_COLOR2 = MemoryAccess.fieldOffset(QuadInstance.class, "color2");
    private static final long Q_COLOR3 = MemoryAccess.fieldOffset(QuadInstance.class, "color3");
    private static final long Q_LIGHT0 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords0");
    private static final long Q_LIGHT1 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords1");
    private static final long Q_LIGHT2 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords2");
    private static final long Q_LIGHT3 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords3");

    private ByteBufferBuilder buffer;
    private final VertexFormat format;
    private final ChunkSectionLayer layer;
    private final boolean bucketed;
    private final long[] bucketPtr = new long[FACING_COUNT];
    private final int[] bucketCap = new int[FACING_COUNT];
    private final int[] bucketVertices = new int[FACING_COUNT];
    private final int[] facingRanges = new int[FACING_COUNT * 2];
    private int vertexCount;
    private final Set<TextureAtlasSprite> animatedSprites = new ReferenceOpenHashSet<>();
    private float minX = Float.POSITIVE_INFINITY;
    private float minY = Float.POSITIVE_INFINITY;
    private float minZ = Float.POSITIVE_INFINITY;
    private float maxX = Float.NEGATIVE_INFINITY;
    private float maxY = Float.NEGATIVE_INFINITY;
    private float maxZ = Float.NEGATIVE_INFINITY;

    public XenoSectionLayerBuffer(ChunkSectionLayer layer, VertexFormat format) {
        this(null, format, layer);
    }

    public XenoSectionLayerBuffer(ByteBufferBuilder buffer, VertexFormat format, ChunkSectionLayer layer) {
        this.buffer = buffer;
        this.format = format;
        this.layer = layer;
        this.bucketed = false;
    }

    public void reset(ByteBufferBuilder buffer) {
        this.buffer = buffer;
        this.vertexCount = 0;
        this.animatedSprites.clear();
        if (this.bucketed) {
            Arrays.fill(this.bucketVertices, 0);
        }
        this.minX = Float.POSITIVE_INFINITY;
        this.minY = Float.POSITIVE_INFINITY;
        this.minZ = Float.POSITIVE_INFINITY;
        this.maxX = Float.NEGATIVE_INFINITY;
        this.maxY = Float.NEGATIVE_INFINITY;
        this.maxZ = Float.NEGATIVE_INFINITY;
    }

    public void recordAnimatedSprite(TextureAtlasSprite sprite) {
        if (XenoSpriteTracker.hasAnimation(sprite)) {
            this.animatedSprites.add(sprite);
        }
    }

    public void collectAnimatedSprites(Set<TextureAtlasSprite> out) {
        if (!this.animatedSprites.isEmpty()) {
            out.addAll(this.animatedSprites);
        }
    }

    public int[] copyFacingRanges() {
        return this.bucketed ? this.facingRanges.clone() : null;
    }

    private long reserveVertices(int facing, int vertices) {
        if (!this.bucketed) {
            this.vertexCount += vertices;
            return this.buffer.reserve(VERTEX_SIZE * vertices);
        }
        int curVerts = this.bucketVertices[facing];
        int newVerts = curVerts + vertices;
        int neededBytes = newVerts * VERTEX_SIZE;
        int cap = this.bucketCap[facing];
        long basePtr = this.bucketPtr[facing];
        if (neededBytes > cap) {
            int newCap = Math.max(1024, cap << 1);
            while (newCap < neededBytes) {
                newCap <<= 1;
            }
            basePtr = basePtr == 0L ? MemoryUtil.nmemAlloc(newCap) : MemoryUtil.nmemRealloc(basePtr, newCap);
            if (basePtr == 0L) {
                throw new OutOfMemoryError("Failed to allocate XenoSectionLayerBuffer scratch");
            }
            this.bucketPtr[facing] = basePtr;
            this.bucketCap[facing] = newCap;
        }
        this.bucketVertices[facing] = newVerts;
        this.vertexCount += vertices;
        return basePtr + (long) curVerts * VERTEX_SIZE;
    }

    private static int computeFacing(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3
    ) {
        float e1x = x2 - x0;
        float e1y = y2 - y0;
        float e1z = z2 - z0;
        float e2x = x3 - x1;
        float e2y = y3 - y1;
        float e2z = z3 - z1;
        float nx = e1y * e2z - e1z * e2y;
        float ny = e1z * e2x - e1x * e2z;
        float nz = e1x * e2y - e1y * e2x;
        float ax = Math.abs(nx);
        float ay = Math.abs(ny);
        float az = Math.abs(nz);
        float max = Math.max(ax, Math.max(ay, az));
        if (max <= 1.0e-6F) {
            return FACING_UNASSIGNED;
        }
        float eps = max * 1.0e-4F;
        if (ax == max && ay <= eps && az <= eps) {
            return nx >= 0.0F ? EAST_ORDINAL : WEST_ORDINAL;
        }
        if (ay == max && ax <= eps && az <= eps) {
            return ny >= 0.0F ? UP_ORDINAL : DOWN_ORDINAL;
        }
        if (az == max && ax <= eps && ay <= eps) {
            return nz >= 0.0F ? SOUTH_ORDINAL : NORTH_ORDINAL;
        }
        return FACING_UNASSIGNED;
    }

    public float minX() {
        return this.minX;
    }

    public float minY() {
        return this.minY;
    }

    public float minZ() {
        return this.minZ;
    }

    public float maxX() {
        return this.maxX;
    }

    public float maxY() {
        return this.maxY;
    }

    public float maxZ() {
        return this.maxZ;
    }

    public ByteBufferBuilder buffer() {
        return this.buffer;
    }

    public int vertexCount() {
        return this.vertexCount;
    }

    public ChunkSectionLayer layer() {
        return this.layer;
    }

    public MeshData build() {
        if (this.vertexCount == 0 || this.buffer == null) {
            return null;
        }
        if (this.bucketed) {
            long dst = this.buffer.reserve(this.vertexCount * VERTEX_SIZE);
            int offset = 0;
            for (int f = 0; f < FACING_COUNT; f++) {
                int count = this.bucketVertices[f];
                this.facingRanges[f * 2] = offset;
                this.facingRanges[f * 2 + 1] = count;
                if (count > 0) {
                    MemoryUtil.memCopy(this.bucketPtr[f], dst + (long) offset * VERTEX_SIZE, (long) count * VERTEX_SIZE);
                    offset += count;
                }
            }
        }
        ByteBufferBuilder.Result vertexBuffer = this.buffer.build();
        if (vertexBuffer == null) {
            return null;
        }
        int indexCount = PrimitiveTopology.QUADS.indexCount(this.vertexCount);
        IndexType indexType = IndexType.least(this.vertexCount);
        return new MeshData(vertexBuffer, new MeshData.DrawState(this.format, this.vertexCount, indexCount, PrimitiveTopology.QUADS, indexType));
    }

    public void writeBlockQuad(float x, float y, float z, BakedQuad quad, QuadInstance instance) {
        this.writeBlockQuad(x, y, z, quad, instance, false);
    }

    public void writeBlockQuad(float x, float y, float z, BakedQuad quad, QuadInstance instance, boolean flipDiagonal) {
        int emission = quad.materialInfo().lightEmission();

        float u0 = unpackU(quad.packedUV0()); float v0 = unpackV(quad.packedUV0());
        float u1 = unpackU(quad.packedUV1()); float v1 = unpackV(quad.packedUV1());
        float u2 = unpackU(quad.packedUV2()); float v2 = unpackV(quad.packedUV2());
        float u3 = unpackU(quad.packedUV3()); float v3 = unpackV(quad.packedUV3());

        Vector3fc p0 = quad.position0();
        Vector3fc p1 = quad.position1();
        Vector3fc p2 = quad.position2();
        Vector3fc p3 = quad.position3();

        int facing = this.bucketed
                ? computeFacing(p0.x(), p0.y(), p0.z(), p1.x(), p1.y(), p1.z(), p2.x(), p2.y(), p2.z(), p3.x(), p3.y(), p3.z())
                : FACING_UNASSIGNED;
        long ptr = this.reserveVertices(facing, 4);

        int c0 = MemoryAccess.getInt(instance, Q_COLOR0);
        int c1 = MemoryAccess.getInt(instance, Q_COLOR1);
        int c2 = MemoryAccess.getInt(instance, Q_COLOR2);
        int c3 = MemoryAccess.getInt(instance, Q_COLOR3);

        int l0 = LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT0), emission);
        int l1 = LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT1), emission);
        int l2 = LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT2), emission);
        int l3 = LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT3), emission);

        if (!flipDiagonal) {
            this.writeBlockVertex(ptr, x, y, z, p0.x(), p0.y(), p0.z(), c0, u0, v0, l0);
            this.writeBlockVertex(ptr + VERTEX_SIZE, x, y, z, p1.x(), p1.y(), p1.z(), c1, u1, v1, l1);
            this.writeBlockVertex(ptr + VERTEX_SIZE * 2, x, y, z, p2.x(), p2.y(), p2.z(), c2, u2, v2, l2);
            this.writeBlockVertex(ptr + VERTEX_SIZE * 3, x, y, z, p3.x(), p3.y(), p3.z(), c3, u3, v3, l3);
        } else {
            this.writeBlockVertex(ptr, x, y, z, p1.x(), p1.y(), p1.z(), c1, u1, v1, l1);
            this.writeBlockVertex(ptr + VERTEX_SIZE, x, y, z, p2.x(), p2.y(), p2.z(), c2, u2, v2, l2);
            this.writeBlockVertex(ptr + VERTEX_SIZE * 2, x, y, z, p3.x(), p3.y(), p3.z(), c3, u3, v3, l3);
            this.writeBlockVertex(ptr + VERTEX_SIZE * 3, x, y, z, p0.x(), p0.y(), p0.z(), c0, u0, v0, l0);
        }
    }

    private static float unpackU(long packedUv) {
        return Float.intBitsToFloat((int) (packedUv >> 32));
    }

    private static float unpackV(long packedUv) {
        return Float.intBitsToFloat((int) packedUv);
    }

    public void writeQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color, int lightCoords, boolean addBackFace
    ) {
        this.writeQuad(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, color, lightCoords, lightCoords, lightCoords, lightCoords, addBackFace);
    }

    public void writeQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color, int light0, int light1, int light2, int light3, boolean addBackFace
    ) {
        int vertexCount = addBackFace ? 8 : 4;
        int facing = (!addBackFace && this.bucketed)
                ? computeFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3)
                : FACING_UNASSIGNED;
        long ptr = this.reserveVertices(facing, vertexCount);

        this.writeVertex(ptr, x0, y0, z0, color, u0, v0, light0);
        this.writeVertex(ptr + VERTEX_SIZE, x1, y1, z1, color, u1, v1, light1);
        this.writeVertex(ptr + VERTEX_SIZE * 2, x2, y2, z2, color, u2, v2, light2);
        this.writeVertex(ptr + VERTEX_SIZE * 3, x3, y3, z3, color, u3, v3, light3);
        if (addBackFace) {
            this.writeVertex(ptr + VERTEX_SIZE * 4, x0, y0, z0, color, u0, v0, light0);
            this.writeVertex(ptr + VERTEX_SIZE * 5, x3, y3, z3, color, u3, v3, light3);
            this.writeVertex(ptr + VERTEX_SIZE * 6, x2, y2, z2, color, u2, v2, light2);
            this.writeVertex(ptr + VERTEX_SIZE * 7, x1, y1, z1, color, u1, v1, light1);
        }
    }

    public void writeFrapiQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color0, int color1, int color2, int color3,
            int light0, int light1, int light2, int light3
    ) {
        int facing = this.bucketed
                ? computeFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3)
                : FACING_UNASSIGNED;
        long ptr = this.reserveVertices(facing, 4);

        this.writeVertex(ptr, x0, y0, z0, color0, u0, v0, light0);
        this.writeVertex(ptr + VERTEX_SIZE, x1, y1, z1, color1, u1, v1, light1);
        this.writeVertex(ptr + VERTEX_SIZE * 2, x2, y2, z2, color2, u2, v2, light2);
        this.writeVertex(ptr + VERTEX_SIZE * 3, x3, y3, z3, color3, u3, v3, light3);
    }

    private void recordVertexBounds(float x, float y, float z) {
        if (x < this.minX) this.minX = x;
        if (y < this.minY) this.minY = y;
        if (z < this.minZ) this.minZ = z;
        if (x > this.maxX) this.maxX = x;
        if (y > this.maxY) this.maxY = y;
        if (z > this.maxZ) this.maxZ = z;
    }

    private void writeBlockVertex(long ptr, float ox, float oy, float oz, float lx, float ly, float lz, int color, float u, float v, int light) {
        this.recordVertexBounds(ox + lx, oy + ly, oz + lz);
        int qx = XenoVertexEncoder.quantizeBlockPosition(ox, lx);
        int qy = XenoVertexEncoder.quantizeBlockPosition(oy, ly);
        int qz = XenoVertexEncoder.quantizeBlockPosition(oz, lz);

        int packedUv = XenoVertexEncoder.packUV(u, v);
        int packedLight = XenoVertexEncoder.packLight(light);

        MemoryAccess.putShort(ptr, (short) qx);
        MemoryAccess.putShort(ptr + 2L, (short) qy);
        MemoryAccess.putShort(ptr + 4L, (short) qz);
        MemoryAccess.putInt(ptr + 6L, ARGB.toABGR(color));
        MemoryAccess.putInt(ptr + 10L, packedUv);
        MemoryAccess.putShort(ptr + 14L, (short) packedLight);
    }

    private void writeVertex(long ptr, float px, float py, float pz, int color, float u, float v, int light) {
        this.recordVertexBounds(px, py, pz);
        int qx = XenoVertexEncoder.quantizePosition(px);
        int qy = XenoVertexEncoder.quantizePosition(py);
        int qz = XenoVertexEncoder.quantizePosition(pz);

        int packedUv = XenoVertexEncoder.packUV(u, v);
        int packedLight = XenoVertexEncoder.packLight(light);

        MemoryAccess.putShort(ptr, (short) qx);
        MemoryAccess.putShort(ptr + 2L, (short) qy);
        MemoryAccess.putShort(ptr + 4L, (short) qz);
        MemoryAccess.putInt(ptr + 6L, ARGB.toABGR(color));
        MemoryAccess.putInt(ptr + 10L, packedUv);
        MemoryAccess.putShort(ptr + 14L, (short) packedLight);
    }

    @Override
    public @NonNull VertexConsumer addVertex(float x, float y, float z) {
        this.reserveVertices(FACING_UNASSIGNED, 1);
        return this;
    }

    @Override
    public @NonNull VertexConsumer setColor(int r, int g, int b, int a) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setColor(int color) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setUv(float u, float v) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setUv1(int u, int v) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setUv2(int u, int v) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setUv3(float u, float v) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setNormal(float x, float y, float z) {
        return this;
    }

    @Override
    public @NonNull VertexConsumer setLineWidth(float width) {
        return this;
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords, float nx, float ny, float nz) {
        long ptr = this.reserveVertices(FACING_UNASSIGNED, 1);
        this.writeVertex(ptr, x, y, z, color, u, v, lightCoords);
    }
}
