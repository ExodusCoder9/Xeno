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

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.texture.XenoSpriteTracker;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3fc;

import java.util.Arrays;
import java.util.Set;

public final class XenoSectionLayerBuffer {
    public static final int FACING_COUNT = 7;
    public static final int FACING_UNASSIGNED = 6;
    public static final int FACE_SIZE = 16;
    public static final int BAKED_CORNER_SIZE = 16;
    public static final int BAKED_FACE_SIZE = 64;
    public static final int EXTENDED_BAKED_CORNER_SIZE = 32;
    public static final int EXTENDED_BAKED_FACE_SIZE = 128;
    public static final ThreadLocal<Boolean> XENO_EXTENDED_BAKED_STRIDE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final float BAKED_POS_SCALE = 65536.0F;
    private static final float BAKED_POS_BIAS = 8.0F;
    private static final int BAKED_POS_MAX = 0x1FFFFF;

    private static final int DOWN_ORDINAL = Direction.DOWN.ordinal();
    private static final int UP_ORDINAL = Direction.UP.ordinal();
    private static final int NORTH_ORDINAL = Direction.NORTH.ordinal();
    private static final int SOUTH_ORDINAL = Direction.SOUTH.ordinal();
    private static final int WEST_ORDINAL = Direction.WEST.ordinal();
    private static final int EAST_ORDINAL = Direction.EAST.ordinal();

    private static final long Q_LIGHT0 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords0");
    private static final long Q_LIGHT1 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords1");
    private static final long Q_LIGHT2 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords2");
    private static final long Q_LIGHT3 = MemoryAccess.fieldOffset(QuadInstance.class, "lightCoords3");

    private ByteBufferBuilder buffer;
    private final ChunkSectionLayer layer;
    private final boolean bucketed;
    private final long[] bucketPtr = new long[FACING_COUNT];
    private final int[] bucketCap = new int[FACING_COUNT];
    private final int[] bucketFaces = new int[FACING_COUNT];
    private final int[] facingRanges = new int[FACING_COUNT * 2];

    private final QuadIdentityTable bakedQuadCache = new QuadIdentityTable(512);
    private final QuadIdentityTable flippedBakedQuadCache = new QuadIdentityTable(256);
    private final FluidQuadTable fluidQuadCache = new FluidQuadTable();

    private long bakedPtr;
    private final CleanupState cleanupState;
    private int bakedCapBytes;
    private int bakedCount;
    private int faceCount;
    private boolean extendedVertexColors;
    private boolean translucentCoplanarEligible;
    private int translucentFacing = -1;
    private float translucentPlaneCoord;

    private final Set<TextureAtlasSprite> animatedSprites = new ReferenceOpenHashSet<>();
    private float minX = Float.POSITIVE_INFINITY;
    private float minY = Float.POSITIVE_INFINITY;
    private float minZ = Float.POSITIVE_INFINITY;
    private float maxX = Float.NEGATIVE_INFINITY;
    private float maxY = Float.NEGATIVE_INFINITY;
    private float maxZ = Float.NEGATIVE_INFINITY;

    public XenoSectionLayerBuffer(ChunkSectionLayer layer) {
        this(null, layer);
    }

    public XenoSectionLayerBuffer(ByteBufferBuilder buffer, ChunkSectionLayer layer) {
        this.buffer = buffer;
        this.layer = layer;
        this.bucketed = layer != null && !layer.translucent();
        this.cleanupState = new CleanupState(this.bucketPtr);
        MemoryAccess.registerCleanup(this, this.cleanupState);
    }

    public void reset(ByteBufferBuilder buffer) {
        this.buffer = buffer;
        this.faceCount = 0;
        this.bakedCount = 0;
        this.extendedVertexColors = false;
        this.translucentCoplanarEligible = this.layer != null && this.layer.translucent();
        this.translucentFacing = -1;
        this.translucentPlaneCoord = 0.0F;
        this.bakedQuadCache.clear();
        this.flippedBakedQuadCache.clear();
        this.fluidQuadCache.clear();
        this.animatedSprites.clear();
        if (this.bucketed) {
            Arrays.fill(this.bucketFaces, 0);
            Arrays.fill(this.facingRanges, 0);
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

    private long reserveFaces(int facing, int faces) {
        if (!this.bucketed) {
            this.faceCount += faces;
            return this.buffer.reserve(FACE_SIZE * faces);
        }
        int curFaces = this.bucketFaces[facing];
        int newFaces = curFaces + faces;
        int neededBytes = newFaces * FACE_SIZE;
        int cap = this.bucketCap[facing];
        long basePtr = this.bucketPtr[facing];
        if (neededBytes > cap) {
            int newCap = Math.max(1024, cap << 1);
            while (newCap < neededBytes) {
                newCap <<= 1;
            }
            basePtr = MemoryAccess.reallocateMemory(basePtr, newCap);
            if (basePtr == 0L) {
                throw new OutOfMemoryError("Failed to allocate XenoSectionLayerBuffer scratch");
            }
            this.bucketPtr[facing] = basePtr;
            this.bucketCap[facing] = newCap;
        }
        this.bucketFaces[facing] = newFaces;
        this.faceCount += faces;
        return basePtr + (long) curFaces * FACE_SIZE;
    }

    public boolean hasExtendedVertexColors() {
        return this.extendedVertexColors;
    }

    public boolean requiresTranslucentResort() {
        return this.faceCount > 1 && !this.translucentCoplanarEligible;
    }

    private void recordTranslucentCoplanar(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3
    ) {
        if (!this.translucentCoplanarEligible) {
            return;
        }
        int f = computeFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3);
        if (f == FACING_UNASSIGNED) {
            this.translucentCoplanarEligible = false;
            return;
        }
        float coord;
        if (f == DOWN_ORDINAL || f == UP_ORDINAL) {
            coord = y0;
        } else if (f == NORTH_ORDINAL || f == SOUTH_ORDINAL) {
            coord = z0;
        } else {
            coord = x0;
        }
        if (this.translucentFacing == -1) {
            this.translucentFacing = f;
            this.translucentPlaneCoord = coord;
        } else if (this.translucentFacing != f || Math.abs(coord - this.translucentPlaneCoord) > 1.0e-4F) {
            this.translucentCoplanarEligible = false;
        }
    }

    private void enableExtendedVertexColors() {
        if (this.extendedVertexColors) {
            return;
        }
        this.extendedVertexColors = true;
        if (this.bakedCount > 0) {
            int cornerCount = this.bakedCount * 4;
            int neededBytes = cornerCount * EXTENDED_BAKED_CORNER_SIZE;
            int newCap = Math.max(8192, this.bakedCapBytes << 1);
            while (newCap < neededBytes) {
                newCap <<= 1;
            }
            long newPtr = MemoryAccess.allocateMemory(newCap);
            if (newPtr == 0L) {
                throw new OutOfMemoryError("Failed to allocate extended baked cache( this shouldn't happen )");
            }
            long oldPtr = this.bakedPtr;
            for (int i = 0; i < cornerCount; i++) {
                long src = oldPtr + (long) i * BAKED_CORNER_SIZE;
                long dst = newPtr + (long) i * EXTENDED_BAKED_CORNER_SIZE;
                MemoryAccess.copyMemory(src, dst, BAKED_CORNER_SIZE);
                MemoryAccess.putInt(dst + 16L, 0xFFFFFFFF);
                MemoryAccess.putInt(dst + 20L, 0);
                MemoryAccess.putLong(dst + 24L, 0L);
            }
            MemoryAccess.freeMemory(oldPtr);
            this.bakedPtr = newPtr;
            this.cleanupState.bakedPtr = newPtr;
            this.bakedCapBytes = newCap;
        }
    }

    private long reserveBakedFace() {
        int idx = this.bakedCount;
        this.bakedCount = idx + 1;
        int faceSize = this.extendedVertexColors ? EXTENDED_BAKED_FACE_SIZE : BAKED_FACE_SIZE;
        int neededBytes = this.bakedCount * faceSize;
        if (neededBytes > this.bakedCapBytes) {
            int newCap = Math.max(8192, this.bakedCapBytes << 1);
            while (newCap < neededBytes) {
                newCap <<= 1;
            }
            this.bakedPtr = MemoryAccess.reallocateMemory(this.bakedPtr, newCap);
            if (this.bakedPtr == 0L) {
                throw new OutOfMemoryError("Failed to allocate XenoSectionLayerBuffer baked cache");
            }
            this.cleanupState.bakedPtr = this.bakedPtr;
            this.bakedCapBytes = newCap;
        }
        return this.bakedPtr + (long) idx * faceSize;
    }

    private int getOrRegisterBakedQuad(BakedQuad quad, boolean flipDiagonal) {
        QuadIdentityTable cache = flipDiagonal ? this.flippedBakedQuadCache : this.bakedQuadCache;
        int existing = cache.get(quad);
        if (existing != -1) {
            return existing;
        }
        int idx = this.bakedCount;
        long dst = this.reserveBakedFace();
        cache.put(quad, idx);
        int cornerSize = this.extendedVertexColors ? EXTENDED_BAKED_CORNER_SIZE : BAKED_CORNER_SIZE;

        if (!flipDiagonal) {
            writeBakedCorner(dst, quad.position0(), quad.packedUV0(), this.extendedVertexColors, 0xFFFFFFFF);
            writeBakedCorner(dst + cornerSize, quad.position1(), quad.packedUV1(), this.extendedVertexColors, 0xFFFFFFFF);
            writeBakedCorner(dst + cornerSize * 2L, quad.position2(), quad.packedUV2(), this.extendedVertexColors, 0xFFFFFFFF);
            writeBakedCorner(dst + cornerSize * 3L, quad.position3(), quad.packedUV3(), this.extendedVertexColors, 0xFFFFFFFF);
        } else {
            writeBakedCorner(dst, quad.position1(), quad.packedUV1(), this.extendedVertexColors, 0xFFFFFFFF);
            writeBakedCorner(dst + cornerSize, quad.position2(), quad.packedUV2(), this.extendedVertexColors, 0xFFFFFFFF);
            writeBakedCorner(dst + cornerSize * 2L, quad.position3(), quad.packedUV3(), this.extendedVertexColors, 0xFFFFFFFF);
            writeBakedCorner(dst + cornerSize * 3L, quad.position0(), quad.packedUV0(), this.extendedVertexColors, 0xFFFFFFFF);
        }
        return idx;
    }

    private static int quantizePos21(float v) {
        return Math.clamp(Math.round((v + BAKED_POS_BIAS) * BAKED_POS_SCALE), 0, BAKED_POS_MAX);
    }

    private static void writeBakedCorner(long dst, Vector3fc pos, long packedUv, boolean extended, int abgrColor) {
        writeRawBakedCorner(dst, pos.x(), pos.y(), pos.z(), packedUv, extended, abgrColor);
    }

    private static void writeRawBakedCorner(long dst, float x, float y, float z, long packedUv, boolean extended, int abgrColor) {
        int qx = quantizePos21(x);
        int qy = quantizePos21(y);
        int qz = quantizePos21(z);
        MemoryAccess.putLong(dst, MemoryAccess.packInts(qx | ((qz & 0x7FF) << 21), qy | ((qz >>> 11) << 21)));
        MemoryAccess.putLong(dst + 8L, packedUv);
        if (extended) {
            MemoryAccess.putLong(dst + 16L, MemoryAccess.packInts(abgrColor, 0));
            MemoryAccess.putLong(dst + 24L, 0L);
        }
    }

    private int getOrRegisterFluidQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3
    ) {
        int ix0 = Float.floatToRawIntBits(x0), iy0 = Float.floatToRawIntBits(y0), iz0 = Float.floatToRawIntBits(z0);
        int iu0 = Float.floatToRawIntBits(u0), iv0 = Float.floatToRawIntBits(v0);
        int ix1 = Float.floatToRawIntBits(x1), iy1 = Float.floatToRawIntBits(y1), iz1 = Float.floatToRawIntBits(z1);
        int iu1 = Float.floatToRawIntBits(u1), iv1 = Float.floatToRawIntBits(v1);
        int ix2 = Float.floatToRawIntBits(x2), iy2 = Float.floatToRawIntBits(y2), iz2 = Float.floatToRawIntBits(z2);
        int iu2 = Float.floatToRawIntBits(u2), iv2 = Float.floatToRawIntBits(v2);
        int ix3 = Float.floatToRawIntBits(x3), iy3 = Float.floatToRawIntBits(y3), iz3 = Float.floatToRawIntBits(z3);
        int iu3 = Float.floatToRawIntBits(u3), iv3 = Float.floatToRawIntBits(v3);

        int hash = mixFluidHash(
                ix0, iy0, iz0, iu0, iv0,
                ix1, iy1, iz1, iu1, iv1,
                ix2, iy2, iz2, iu2, iv2,
                ix3, iy3, iz3, iu3, iv3
        );
        int existing = this.fluidQuadCache.find(
                hash,
                ix0, iy0, iz0, iu0, iv0,
                ix1, iy1, iz1, iu1, iv1,
                ix2, iy2, iz2, iu2, iv2,
                ix3, iy3, iz3, iu3, iv3
        );
        if (existing != -1) {
            return existing;
        }
        int idx = this.bakedCount;
        long dst = this.reserveBakedFace();
        this.fluidQuadCache.insert(
                hash, idx,
                ix0, iy0, iz0, iu0, iv0,
                ix1, iy1, iz1, iu1, iv1,
                ix2, iy2, iz2, iu2, iv2,
                ix3, iy3, iz3, iu3, iv3
        );
        boolean extended = this.extendedVertexColors;
        if (extended) {
            writeRawBakedCorner(dst, x0, y0, z0, u0, v0, true, 0xFFFFFFFF);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE, x1, y1, z1, u1, v1, true, 0xFFFFFFFF);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE * 2L, x2, y2, z2, u2, v2, true, 0xFFFFFFFF);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE * 3L, x3, y3, z3, u3, v3, true, 0xFFFFFFFF);
        } else {
            writeRawBakedCorner(dst, x0, y0, z0, u0, v0, false, 0xFFFFFFFF);
            writeRawBakedCorner(dst + BAKED_CORNER_SIZE, x1, y1, z1, u1, v1, false, 0xFFFFFFFF);
            writeRawBakedCorner(dst + BAKED_CORNER_SIZE * 2L, x2, y2, z2, u2, v2, false, 0xFFFFFFFF);
            writeRawBakedCorner(dst + BAKED_CORNER_SIZE * 3L, x3, y3, z3, u3, v3, false, 0xFFFFFFFF);
        }
        return idx;
    }

    private static void writeRawBakedCorner(long dst, float x, float y, float z, float u, float v, boolean extended, int abgrColor) {
        writeRawBakedCorner(dst, x, y, z, UVPair.pack(u, v), extended, abgrColor);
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
        return this.faceCount * 4;
    }

    public ChunkSectionLayer layer() {
        return this.layer;
    }

    public MeshData build() {
        if (this.faceCount == 0 || this.buffer == null) {
            return null;
        }
        if (this.bucketed) {
            long dst = this.buffer.reserve(this.faceCount * FACE_SIZE);
            int vertOffset = 0;
            for (int f = 0; f < FACING_COUNT; f++) {
                int faces = this.bucketFaces[f];
                int verts = faces * 4;
                this.facingRanges[f * 2] = vertOffset;
                this.facingRanges[f * 2 + 1] = verts;
                if (faces > 0) {
                    MemoryAccess.copyMemory(this.bucketPtr[f], dst + (long) (vertOffset >> 2) * FACE_SIZE, (long) faces * FACE_SIZE);
                    vertOffset += verts;
                }
            }
        }
        if (this.bakedCount > 0) {
            int bakedFaceSize = this.extendedVertexColors ? EXTENDED_BAKED_FACE_SIZE : BAKED_FACE_SIZE;
            long bakedBytes = (long) this.bakedCount * bakedFaceSize;
            long bakedDst = this.buffer.reserve((int) bakedBytes);
            MemoryAccess.copyMemory(this.bakedPtr, bakedDst, bakedBytes);
        }

        ByteBufferBuilder.Result vertexBuffer = this.buffer.build();
        if (vertexBuffer == null) {
            return null;
        }
        int vertCount = this.faceCount * 4;
        int indexCount = PrimitiveTopology.QUADS.indexCount(vertCount);
        IndexType indexType = IndexType.least(vertCount);
        return new MeshData(vertexBuffer, new MeshData.DrawState(vertCount, indexCount, PrimitiveTopology.QUADS, indexType));
    }

    public void writeBlockQuad(float x, float y, float z, BakedQuad quad, QuadInstance instance, boolean flipDiagonal) {
        Vector3fc p0 = quad.position0();
        Vector3fc p1 = quad.position1();
        Vector3fc p2 = quad.position2();
        Vector3fc p3 = quad.position3();

        this.recordVertexBounds(x + p0.x(), y + p0.y(), z + p0.z());
        this.recordVertexBounds(x + p1.x(), y + p1.y(), z + p1.z());
        this.recordVertexBounds(x + p2.x(), y + p2.y(), z + p2.z());
        this.recordVertexBounds(x + p3.x(), y + p3.y(), z + p3.z());

        int facing = this.bucketed
                ? computeFacing(p0.x(), p0.y(), p0.z(), p1.x(), p1.y(), p1.z(), p2.x(), p2.y(), p2.z(), p3.x(), p3.y(), p3.z())
                : FACING_UNASSIGNED;
        if (this.translucentCoplanarEligible) {
            this.recordTranslucentCoplanar(
                    x + p0.x(), y + p0.y(), z + p0.z(),
                    x + p1.x(), y + p1.y(), z + p1.z(),
                    x + p2.x(), y + p2.y(), z + p2.z(),
                    x + p3.x(), y + p3.y(), z + p3.z()
            );
        }
        long ptr = this.reserveFaces(facing, 1);

        int bakedIdx = this.getOrRegisterBakedQuad(quad, flipDiagonal);
        int emission = quad.materialInfo().lightEmission();
        int color = instance.getColor();

        int lb0 = packCornerLB16(instance.getBrightness(0), LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT0), emission));
        int lb1 = packCornerLB16(instance.getBrightness(1), LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT1), emission));
        int lb2 = packCornerLB16(instance.getBrightness(2), LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT2), emission));
        int lb3 = packCornerLB16(instance.getBrightness(3), LightCoordsUtil.lightCoordsWithEmission(MemoryAccess.getInt(instance, Q_LIGHT3), emission));

        int posPacked = SectionBufferBuilder.packPositionChannel(x)
                | (SectionBufferBuilder.packPositionChannel(y) << 8)
                | (SectionBufferBuilder.packPositionChannel(z) << 16);

        if (!flipDiagonal) {
            writeFaceRecord(ptr, posPacked, color, bakedIdx, lb0, lb1, lb2, lb3);
        } else {
            writeFaceRecord(ptr, posPacked, color, bakedIdx, lb1, lb2, lb3, lb0);
        }
    }

    public void writeQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color, int brightness, int lightCoords, boolean addBackFace
    ) {
        this.writeQuad(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, color, brightness, lightCoords, lightCoords, lightCoords, lightCoords, addBackFace);
    }

    public void writeQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color, int brightness, int light0, int light1, int light2, int light3, boolean addBackFace
    ) {
        this.writeDynamicQuad(
                x0, y0, z0, u0, v0,
                x1, y1, z1, u1, v1,
                x2, y2, z2, u2, v2,
                x3, y3, z3, u3, v3,
                color, brightness, brightness, brightness, brightness,
                light0, light1, light2, light3, addBackFace, false
        );
    }

    public void writeColoredQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color0, int color1, int color2, int color3,
            int light0, int light1, int light2, int light3
    ) {
        int baseColor;
        int b0, b1, b2, b3;
        boolean flipDiagonal;
        if (!this.extendedVertexColors && color0 == color1 && color1 == color2 && color2 == color3 && ARGB.alpha(color0) == 255) {
            baseColor = color0;
            b0 = 255;
            b1 = 255;
            b2 = 255;
            b3 = 255;
            flipDiagonal = shouldFlipDiagonal(255, 255, 255, 255, light0, light1, light2, light3);
            this.writeDynamicQuad(
                    x0, y0, z0, u0, v0,
                    x1, y1, z1, u1, v1,
                    x2, y2, z2, u2, v2,
                    x3, y3, z3, u3, v3,
                    baseColor, b0, b1, b2, b3,
                    light0, light1, light2, light3, false, flipDiagonal
            );
            return;
        }

        this.enableExtendedVertexColors();
        this.writeExtendedColoredQuad(
                x0, y0, z0, u0, v0,
                x1, y1, z1, u1, v1,
                x2, y2, z2, u2, v2,
                x3, y3, z3, u3, v3,
                ARGB.toABGR(color0), ARGB.toABGR(color1), ARGB.toABGR(color2), ARGB.toABGR(color3),
                light0, light1, light2, light3
        );
    }

    private void writeExtendedColoredQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int abgr0, int abgr1, int abgr2, int abgr3,
            int light0, int light1, int light2, int light3
    ) {
        this.recordVertexBounds(x0, y0, z0);
        this.recordVertexBounds(x1, y1, z1);
        this.recordVertexBounds(x2, y2, z2);
        this.recordVertexBounds(x3, y3, z3);

        int ox = Math.clamp((int) Math.floor(x0), 0, 15);
        int oy = Math.clamp((int) Math.floor(y0), 0, 15);
        int oz = Math.clamp((int) Math.floor(z0), 0, 15);
        int posPacked = SectionBufferBuilder.packPositionChannel((float) ox)
                | (SectionBufferBuilder.packPositionChannel((float) oy) << 8)
                | (SectionBufferBuilder.packPositionChannel((float) oz) << 16);

        float dx0 = x0 - ox, dy0 = y0 - oy, dz0 = z0 - oz;
        float dx1 = x1 - ox, dy1 = y1 - oy, dz1 = z1 - oz;
        float dx2 = x2 - ox, dy2 = y2 - oy, dz2 = z2 - oz;
        float dx3 = x3 - ox, dy3 = y3 - oy, dz3 = z3 - oz;

        int lb0 = packCornerLB16(255, light0);
        int lb1 = packCornerLB16(255, light1);
        int lb2 = packCornerLB16(255, light2);
        int lb3 = packCornerLB16(255, light3);
        boolean flipDiagonal = shouldFlipDiagonal(255, 255, 255, 255, light0, light1, light2, light3);

        int facing = this.bucketed
                ? computeFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3)
                : FACING_UNASSIGNED;
        if (this.translucentCoplanarEligible) {
            this.recordTranslucentCoplanar(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3);
        }
        long ptr = this.reserveFaces(facing, 1);

        int idx = this.bakedCount;
        long dst = this.reserveBakedFace();
        if (!flipDiagonal) {
            writeRawBakedCorner(dst, dx0, dy0, dz0, u0, v0, true, abgr0);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE, dx1, dy1, dz1, u1, v1, true, abgr1);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE * 2L, dx2, dy2, dz2, u2, v2, true, abgr2);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE * 3L, dx3, dy3, dz3, u3, v3, true, abgr3);
            writeFaceRecord(ptr, posPacked, 0xFFFFFFFF, idx, lb0, lb1, lb2, lb3);
        } else {
            writeRawBakedCorner(dst, dx1, dy1, dz1, u1, v1, true, abgr1);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE, dx2, dy2, dz2, u2, v2, true, abgr2);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE * 2L, dx3, dy3, dz3, u3, v3, true, abgr3);
            writeRawBakedCorner(dst + EXTENDED_BAKED_CORNER_SIZE * 3L, dx0, dy0, dz0, u0, v0, true, abgr0);
            writeFaceRecord(ptr, posPacked, 0xFFFFFFFF, idx, lb1, lb2, lb3, lb0);
        }
    }

    private void writeDynamicQuad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color, int b0, int b1, int b2, int b3,
            int light0, int light1, int light2, int light3,
            boolean addBackFace, boolean flipDiagonal
    ) {
        this.recordVertexBounds(x0, y0, z0);
        this.recordVertexBounds(x1, y1, z1);
        this.recordVertexBounds(x2, y2, z2);
        this.recordVertexBounds(x3, y3, z3);

        int ox = Math.clamp((int) Math.floor(x0), 0, 15);
        int oy = Math.clamp((int) Math.floor(y0), 0, 15);
        int oz = Math.clamp((int) Math.floor(z0), 0, 15);
        int posPacked = SectionBufferBuilder.packPositionChannel((float) ox)
                | (SectionBufferBuilder.packPositionChannel((float) oy) << 8)
                | (SectionBufferBuilder.packPositionChannel((float) oz) << 16);

        float dx0 = x0 - ox, dy0 = y0 - oy, dz0 = z0 - oz;
        float dx1 = x1 - ox, dy1 = y1 - oy, dz1 = z1 - oz;
        float dx2 = x2 - ox, dy2 = y2 - oy, dz2 = z2 - oz;
        float dx3 = x3 - ox, dy3 = y3 - oy, dz3 = z3 - oz;

        int lb0 = packCornerLB16(b0, light0);
        int lb1 = packCornerLB16(b1, light1);
        int lb2 = packCornerLB16(b2, light2);
        int lb3 = packCornerLB16(b3, light3);

        int faces = addBackFace ? 2 : 1;
        int facing = (!addBackFace && this.bucketed)
                ? computeFacing(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3)
                : FACING_UNASSIGNED;
        if (this.translucentCoplanarEligible) {
            if (addBackFace) {
                this.translucentCoplanarEligible = false;
            } else {
                this.recordTranslucentCoplanar(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3);
            }
        }
        long ptr = this.reserveFaces(facing, faces);

        if (!flipDiagonal) {
            int frontBakedIdx = this.getOrRegisterFluidQuad(
                    dx0, dy0, dz0, u0, v0,
                    dx1, dy1, dz1, u1, v1,
                    dx2, dy2, dz2, u2, v2,
                    dx3, dy3, dz3, u3, v3
            );
            writeFaceRecord(ptr, posPacked, color, frontBakedIdx, lb0, lb1, lb2, lb3);
        } else {
            int frontBakedIdx = this.getOrRegisterFluidQuad(
                    dx1, dy1, dz1, u1, v1,
                    dx2, dy2, dz2, u2, v2,
                    dx3, dy3, dz3, u3, v3,
                    dx0, dy0, dz0, u0, v0
            );
            writeFaceRecord(ptr, posPacked, color, frontBakedIdx, lb1, lb2, lb3, lb0);
        }

        if (addBackFace) {
            int backBakedIdx = this.getOrRegisterFluidQuad(
                    dx0, dy0, dz0, u0, v0,
                    dx3, dy3, dz3, u3, v3,
                    dx2, dy2, dz2, u2, v2,
                    dx1, dy1, dz1, u1, v1
            );
            writeFaceRecord(ptr + FACE_SIZE, posPacked, color, backBakedIdx, lb0, lb3, lb2, lb1);
        }
    }

    private static boolean shouldFlipDiagonal(
            int b0, int b1, int b2, int b3,
            int light0, int light1, int light2, int light3
    ) {
        int diag02 = b0 + b2;
        int diag13 = b1 + b3;
        if (diag02 != diag13) {
            return diag02 < diag13;
        }
        int l02 = LightCoordsUtil.block(light0) + LightCoordsUtil.sky(light0)
                + LightCoordsUtil.block(light2) + LightCoordsUtil.sky(light2);
        int l13 = LightCoordsUtil.block(light1) + LightCoordsUtil.sky(light1)
                + LightCoordsUtil.block(light3) + LightCoordsUtil.sky(light3);
        return l02 < l13;
    }

    private static void writeFaceRecord(
            long ptr, int posPacked, int colorARGB, int bakedQuadIdx,
            int lb0, int lb1, int lb2, int lb3
    ) {
        int abgr = ARGB.toABGR(colorARGB);
        MemoryAccess.putInt(ptr, (posPacked & 0xFFFFFF) | ((abgr & 0xFF) << 24));
        MemoryAccess.putInt(ptr + 4L, ((abgr >>> 8) & 0xFFFF) | ((bakedQuadIdx & 0xFFFF) << 16));
        MemoryAccess.putInt(ptr + 8L, lb0 | (lb1 << 16));
        MemoryAccess.putInt(ptr + 12L, lb2 | (lb3 << 16));
    }

    private static int packCornerLB16(int brightnessByte, int lightCoords) {
        int qb = Math.min(60, ((brightnessByte & 0xFF) * 60 + 127) / 255);
        int qBlock = Math.min(30, (LightCoordsUtil.smoothBlock(lightCoords) + 4) >> 3);
        int qSky = Math.min(30, (LightCoordsUtil.smoothSky(lightCoords) + 4) >> 3);
        return qb | (qBlock << 6) | (qSky << 11);
    }

    private void recordVertexBounds(float x, float y, float z) {
        if (x < this.minX) this.minX = x;
        if (y < this.minY) this.minY = y;
        if (z < this.minZ) this.minZ = z;
        if (x > this.maxX) this.maxX = x;
        if (y > this.maxY) this.maxY = y;
        if (z > this.maxZ) this.maxZ = z;
    }

    private static int mixFluidHash(
            int ix0, int iy0, int iz0, int iu0, int iv0,
            int ix1, int iy1, int iz1, int iu1, int iv1,
            int ix2, int iy2, int iz2, int iu2, int iv2,
            int ix3, int iy3, int iz3, int iu3, int iv3
    ) {
        int h = ix0;
        h = 31 * h + iy0;
        h = 31 * h + iz0;
        h = 31 * h + iu0;
        h = 31 * h + iv0;
        h = 31 * h + ix1;
        h = 31 * h + iy1;
        h = 31 * h + iz1;
        h = 31 * h + iu1;
        h = 31 * h + iv1;
        h = 31 * h + ix2;
        h = 31 * h + iy2;
        h = 31 * h + iz2;
        h = 31 * h + iu2;
        h = 31 * h + iv2;
        h = 31 * h + ix3;
        h = 31 * h + iy3;
        h = 31 * h + iz3;
        h = 31 * h + iu3;
        h = 31 * h + iv3;
        return h ^ (h >>> 16);
    }

    private static final class CleanupState implements Runnable {
        private final long[] bucketPtrs;
        volatile long bakedPtr;

        CleanupState(long[] bucketPtrs) {
            this.bucketPtrs = bucketPtrs;
        }

        @Override
        public void run() {
            for (int i = 0; i < this.bucketPtrs.length; i++) {
                long ptr = this.bucketPtrs[i];
                if (ptr != 0L) {
                    MemoryAccess.freeMemory(ptr);
                    this.bucketPtrs[i] = 0L;
                }
            }
            if (this.bakedPtr != 0L) {
                MemoryAccess.freeMemory(this.bakedPtr);
                this.bakedPtr = 0L;
            }
        }
    }

    private static final class QuadIdentityTable {
        private BakedQuad[] keys;
        private int[] vals;
        private int[] epochs;
        private int mask;
        private int size;
        private int epoch = 1;

        QuadIdentityTable(int initialCapacity) {
            int cap = Integer.highestOneBit(Math.max(16, initialCapacity - 1)) << 1;
            this.keys = new BakedQuad[cap];
            this.vals = new int[cap];
            this.epochs = new int[cap];
            this.mask = cap - 1;
        }

        void clear() {
            this.size = 0;
            this.epoch++;
            if (this.epoch == 0) {
                Arrays.fill(this.epochs, 0);
                this.epoch = 1;
            }
        }

        int get(BakedQuad quad) {
            int h = System.identityHashCode(quad);
            int slot = (h ^ (h >>> 16)) & this.mask;
            int ep = this.epoch;
            while (this.epochs[slot] == ep) {
                if (this.keys[slot] == quad) {
                    return this.vals[slot];
                }
                slot = (slot + 1) & this.mask;
            }
            return -1;
        }

        void put(BakedQuad quad, int val) {
            if ((this.size + 1) * 2 >= this.keys.length) {
                this.rehash(this.keys.length << 1);
            }
            int h = System.identityHashCode(quad);
            int slot = (h ^ (h >>> 16)) & this.mask;
            int ep = this.epoch;
            while (this.epochs[slot] == ep) {
                if (this.keys[slot] == quad) {
                    this.vals[slot] = val;
                    return;
                }
                slot = (slot + 1) & this.mask;
            }
            this.keys[slot] = quad;
            this.vals[slot] = val;
            this.epochs[slot] = ep;
            this.size++;
        }

        private void rehash(int newCap) {
            BakedQuad[] oldKeys = this.keys;
            int[] oldVals = this.vals;
            int[] oldEpochs = this.epochs;
            int oldEp = this.epoch;

            BakedQuad[] newKeys = new BakedQuad[newCap];
            int[] newVals = new int[newCap];
            int[] newEpochs = new int[newCap];
            int newMask = newCap - 1;

            for (int i = 0; i < oldKeys.length; i++) {
                if (oldEpochs[i] == oldEp) {
                    BakedQuad q = oldKeys[i];
                    int h = System.identityHashCode(q);
                    int slot = (h ^ (h >>> 16)) & newMask;
                    while (newEpochs[slot] == 1) {
                        slot = (slot + 1) & newMask;
                    }
                    newKeys[slot] = q;
                    newVals[slot] = oldVals[i];
                    newEpochs[slot] = 1;
                }
            }

            this.keys = newKeys;
            this.vals = newVals;
            this.epochs = newEpochs;
            this.mask = newMask;
            this.epoch = 1;
        }
    }

    private static final class FluidQuadTable {
        private static final int CAP = 256;
        private static final int MASK = CAP - 1;
        private static final int STRIDE = 20;
        private static final int PROBE_LIMIT = 8;

        private final int[] keys = new int[CAP * STRIDE];
        private final int[] hashes = new int[CAP];
        private final int[] vals = new int[CAP];
        private final int[] epochs = new int[CAP];
        private int epoch = 1;

        void clear() {
            this.epoch++;
            if (this.epoch == 0) {
                Arrays.fill(this.epochs, 0);
                this.epoch = 1;
            }
        }

        int find(
                int hash,
                int ix0, int iy0, int iz0, int iu0, int iv0,
                int ix1, int iy1, int iz1, int iu1, int iv1,
                int ix2, int iy2, int iz2, int iu2, int iv2,
                int ix3, int iy3, int iz3, int iu3, int iv3
        ) {
            int ep = this.epoch;
            int base = hash & MASK;
            for (int p = 0; p < PROBE_LIMIT; p++) {
                int slot = (base + p) & MASK;
                if (this.epochs[slot] != ep) {
                    return -1;
                }
                if (this.hashes[slot] == hash) {
                    int k = slot * STRIDE;
                    int[] a = this.keys;
                    if (a[k] == ix0 && a[k + 1] == iy0 && a[k + 2] == iz0 && a[k + 3] == iu0 && a[k + 4] == iv0
                            && a[k + 5] == ix1 && a[k + 6] == iy1 && a[k + 7] == iz1 && a[k + 8] == iu1 && a[k + 9] == iv1
                            && a[k + 10] == ix2 && a[k + 11] == iy2 && a[k + 12] == iz2 && a[k + 13] == iu2 && a[k + 14] == iv2
                            && a[k + 15] == ix3 && a[k + 16] == iy3 && a[k + 17] == iz3 && a[k + 18] == iu3 && a[k + 19] == iv3) {
                        return this.vals[slot];
                    }
                }
            }
            return -1;
        }

        void insert(
                int hash, int val,
                int ix0, int iy0, int iz0, int iu0, int iv0,
                int ix1, int iy1, int iz1, int iu1, int iv1,
                int ix2, int iy2, int iz2, int iu2, int iv2,
                int ix3, int iy3, int iz3, int iu3, int iv3
        ) {
            int ep = this.epoch;
            int base = hash & MASK;
            int targetSlot = base;
            for (int p = 0; p < PROBE_LIMIT; p++) {
                int slot = (base + p) & MASK;
                if (this.epochs[slot] != ep) {
                    targetSlot = slot;
                    break;
                }
            }
            int k = targetSlot * STRIDE;
            int[] a = this.keys;
            a[k] = ix0; a[k + 1] = iy0; a[k + 2] = iz0; a[k + 3] = iu0; a[k + 4] = iv0;
            a[k + 5] = ix1; a[k + 6] = iy1; a[k + 7] = iz1; a[k + 8] = iu1; a[k + 9] = iv1;
            a[k + 10] = ix2; a[k + 11] = iy2; a[k + 12] = iz2; a[k + 13] = iu2; a[k + 14] = iv2;
            a[k + 15] = ix3; a[k + 16] = iy3; a[k + 17] = iz3; a[k + 18] = iu3; a[k + 19] = iv3;
            this.hashes[targetSlot] = hash;
            this.vals[targetSlot] = val;
            this.epochs[targetSlot] = ep;
        }
    }
}
