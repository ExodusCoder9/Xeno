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

package com.xeno.client.common.render.culling;

import net.minecraft.world.phys.AABB;
import org.joml.FrustumIntersection;
import org.joml.Matrix4fc;

public final class XenoBranchlessFrustum {
    public static final int INSIDE = FrustumIntersection.INSIDE;
    public static final int INTERSECT = FrustumIntersection.INTERSECT;
    public static final int OUTSIDE = FrustumIntersection.OUTSIDE;
    public static final float SECTION_PADDED_EXTENT = 9.125f;
    private static final float DEFAULT_SECTION_EXTENT = SECTION_PADDED_EXTENT;
    private float p0_nx, p0_ny, p0_nz, p0_d;
    private float p0_absNx, p0_absNy, p0_absNz, p0_absSum, p0_chunkD;
    private float p1_nx, p1_ny, p1_nz, p1_d;
    private float p1_absNx, p1_absNy, p1_absNz, p1_absSum, p1_chunkD;
    private float p2_nx, p2_ny, p2_nz, p2_d;
    private float p2_absNx, p2_absNy, p2_absNz, p2_absSum, p2_chunkD;
    private float p3_nx, p3_ny, p3_nz, p3_d;
    private float p3_absNx, p3_absNy, p3_absNz, p3_absSum, p3_chunkD;
    private float p4_nx, p4_ny, p4_nz, p4_d;
    private float p4_absNx, p4_absNy, p4_absNz, p4_absSum, p4_chunkD;
    private float p5_nx, p5_ny, p5_nz, p5_d;
    private float p5_absNx, p5_absNy, p5_absNz, p5_absSum, p5_chunkD;
    private double camX;
    private double camY;
    private double camZ;
    public XenoBranchlessFrustum() {
    }

    public void set(Matrix4fc matrix, double camX, double camY, double camZ) {
        this.camX = camX;
        this.camY = camY;
        this.camZ = camZ;
        float x0 = matrix.m03() + matrix.m00();
        float y0 = matrix.m13() + matrix.m10();
        float z0 = matrix.m23() + matrix.m20();
        float w0 = matrix.m33() + matrix.m30();
        float invL0 = 1.0f / (float) Math.sqrt(x0 * x0 + y0 * y0 + z0 * z0);
        this.p0_nx = x0 * invL0;
        this.p0_ny = y0 * invL0;
        this.p0_nz = z0 * invL0;
        this.p0_d = w0 * invL0;
        this.p0_absNx = Math.abs(this.p0_nx);
        this.p0_absNy = Math.abs(this.p0_ny);
        this.p0_absNz = Math.abs(this.p0_nz);
        this.p0_absSum = this.p0_absNx + this.p0_absNy + this.p0_absNz;
        this.p0_chunkD = Math.fma(DEFAULT_SECTION_EXTENT, this.p0_absSum, this.p0_d);
        float x1 = matrix.m03() - matrix.m00();
        float y1 = matrix.m13() - matrix.m10();
        float z1 = matrix.m23() - matrix.m20();
        float w1 = matrix.m33() - matrix.m30();
        float invL1 = 1.0f / (float) Math.sqrt(x1 * x1 + y1 * y1 + z1 * z1);
        this.p1_nx = x1 * invL1;
        this.p1_ny = y1 * invL1;
        this.p1_nz = z1 * invL1;
        this.p1_d = w1 * invL1;
        this.p1_absNx = Math.abs(this.p1_nx);
        this.p1_absNy = Math.abs(this.p1_ny);
        this.p1_absNz = Math.abs(this.p1_nz);
        this.p1_absSum = this.p1_absNx + this.p1_absNy + this.p1_absNz;
        this.p1_chunkD = Math.fma(DEFAULT_SECTION_EXTENT, this.p1_absSum, this.p1_d);
        float x2 = matrix.m03() + matrix.m01();
        float y2 = matrix.m13() + matrix.m11();
        float z2 = matrix.m23() + matrix.m21();
        float w2 = matrix.m33() + matrix.m31();
        float invL2 = 1.0f / (float) Math.sqrt(x2 * x2 + y2 * y2 + z2 * z2);
        this.p2_nx = x2 * invL2;
        this.p2_ny = y2 * invL2;
        this.p2_nz = z2 * invL2;
        this.p2_d = w2 * invL2;
        this.p2_absNx = Math.abs(this.p2_nx);
        this.p2_absNy = Math.abs(this.p2_ny);
        this.p2_absNz = Math.abs(this.p2_nz);
        this.p2_absSum = this.p2_absNx + this.p2_absNy + this.p2_absNz;
        this.p2_chunkD = Math.fma(DEFAULT_SECTION_EXTENT, this.p2_absSum, this.p2_d);
        float x3 = matrix.m03() - matrix.m01();
        float y3 = matrix.m13() - matrix.m11();
        float z3 = matrix.m23() - matrix.m21();
        float w3 = matrix.m33() - matrix.m31();
        float invL3 = 1.0f / (float) Math.sqrt(x3 * x3 + y3 * y3 + z3 * z3);
        this.p3_nx = x3 * invL3;
        this.p3_ny = y3 * invL3;
        this.p3_nz = z3 * invL3;
        this.p3_d = w3 * invL3;
        this.p3_absNx = Math.abs(this.p3_nx);
        this.p3_absNy = Math.abs(this.p3_ny);
        this.p3_absNz = Math.abs(this.p3_nz);
        this.p3_absSum = this.p3_absNx + this.p3_absNy + this.p3_absNz;
        this.p3_chunkD = Math.fma(DEFAULT_SECTION_EXTENT, this.p3_absSum, this.p3_d);
        float x4 = matrix.m03() + matrix.m02();
        float y4 = matrix.m13() + matrix.m12();
        float z4 = matrix.m23() + matrix.m22();
        float w4 = matrix.m33() + matrix.m32();
        float invL4 = 1.0f / (float) Math.sqrt(x4 * x4 + y4 * y4 + z4 * z4);
        this.p4_nx = x4 * invL4;
        this.p4_ny = y4 * invL4;
        this.p4_nz = z4 * invL4;
        this.p4_d = w4 * invL4;
        this.p4_absNx = Math.abs(this.p4_nx);
        this.p4_absNy = Math.abs(this.p4_ny);
        this.p4_absNz = Math.abs(this.p4_nz);
        this.p4_absSum = this.p4_absNx + this.p4_absNy + this.p4_absNz;
        this.p4_chunkD = Math.fma(DEFAULT_SECTION_EXTENT, this.p4_absSum, this.p4_d);
        float x5 = matrix.m03() - matrix.m02();
        float y5 = matrix.m13() - matrix.m12();
        float z5 = matrix.m23() - matrix.m22();
        float w5 = matrix.m33() - matrix.m32();
        float invL5 = 1.0f / (float) Math.sqrt(x5 * x5 + y5 * y5 + z5 * z5);
        this.p5_nx = x5 * invL5;
        this.p5_ny = y5 * invL5;
        this.p5_nz = z5 * invL5;
        this.p5_d = w5 * invL5;
        this.p5_absNx = Math.abs(this.p5_nx);
        this.p5_absNy = Math.abs(this.p5_ny);
        this.p5_absNz = Math.abs(this.p5_nz);
        this.p5_absSum = this.p5_absNx + this.p5_absNy + this.p5_absNz;
        this.p5_chunkD = Math.fma(DEFAULT_SECTION_EXTENT, this.p5_absSum, this.p5_d);
    }

    public void setCameraPos(double camX, double camY, double camZ) {
        this.camX = camX;
        this.camY = camY;
        this.camZ = camZ;
    }


    public boolean isVisibleRel(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        final float cx = (minX + maxX) * 0.5f;
        final float cy = (minY + maxY) * 0.5f;
        final float cz = (minZ + maxZ) * 0.5f;
        final float ex = (maxX - minX) * 0.5f;
        final float ey = (maxY - minY) * 0.5f;
        final float ez = (maxZ - minZ) * 0.5f;
        final float v0 = Math.fma(this.p0_nx, cx, Math.fma(this.p0_ny, cy, Math.fma(this.p0_nz, cz, Math.fma(this.p0_absNx, ex, Math.fma(this.p0_absNy, ey, Math.fma(this.p0_absNz, ez, this.p0_d)))))) + 0.0f;
        final float v1 = Math.fma(this.p1_nx, cx, Math.fma(this.p1_ny, cy, Math.fma(this.p1_nz, cz, Math.fma(this.p1_absNx, ex, Math.fma(this.p1_absNy, ey, Math.fma(this.p1_absNz, ez, this.p1_d)))))) + 0.0f;
        final float v2 = Math.fma(this.p2_nx, cx, Math.fma(this.p2_ny, cy, Math.fma(this.p2_nz, cz, Math.fma(this.p2_absNx, ex, Math.fma(this.p2_absNy, ey, Math.fma(this.p2_absNz, ez, this.p2_d)))))) + 0.0f;
        final float v3 = Math.fma(this.p3_nx, cx, Math.fma(this.p3_ny, cy, Math.fma(this.p3_nz, cz, Math.fma(this.p3_absNx, ex, Math.fma(this.p3_absNy, ey, Math.fma(this.p3_absNz, ez, this.p3_d)))))) + 0.0f;
        final float v4 = Math.fma(this.p4_nx, cx, Math.fma(this.p4_ny, cy, Math.fma(this.p4_nz, cz, Math.fma(this.p4_absNx, ex, Math.fma(this.p4_absNy, ey, Math.fma(this.p4_absNz, ez, this.p4_d)))))) + 0.0f;
        final float v5 = Math.fma(this.p5_nx, cx, Math.fma(this.p5_ny, cy, Math.fma(this.p5_nz, cz, Math.fma(this.p5_absNx, ex, Math.fma(this.p5_absNy, ey, Math.fma(this.p5_absNz, ez, this.p5_d)))))) + 0.0f;
        final int culledMask = (Float.floatToRawIntBits(v0) |
                                Float.floatToRawIntBits(v1) |
                                Float.floatToRawIntBits(v2) |
                                Float.floatToRawIntBits(v3) |
                                Float.floatToRawIntBits(v4) |
                                Float.floatToRawIntBits(v5)) & 0x80000000;
        return culledMask == 0;
    }

    public boolean isVisible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return isVisibleRel(
                (float) (minX - this.camX),
                (float) (minY - this.camY),
                (float) (minZ - this.camZ),
                (float) (maxX - this.camX),
                (float) (maxY - this.camY),
                (float) (maxZ - this.camZ)
        );
    }

    public boolean isVisible(AABB aabb) {
        return isVisibleRel(
                (float) (aabb.minX - this.camX),
                (float) (aabb.minY - this.camY),
                (float) (aabb.minZ - this.camZ),
                (float) (aabb.maxX - this.camX),
                (float) (aabb.maxY - this.camY),
                (float) (aabb.maxZ - this.camZ)
        );
    }

    public boolean pointInFrustum(double x, double y, double z) {
        final float rx = (float) (x - this.camX);
        final float ry = (float) (y - this.camY);
        final float rz = (float) (z - this.camZ);
        final float v0 = Math.fma(this.p0_nx, rx, Math.fma(this.p0_ny, ry, Math.fma(this.p0_nz, rz, this.p0_d))) + 0.0f;
        final float v1 = Math.fma(this.p1_nx, rx, Math.fma(this.p1_ny, ry, Math.fma(this.p1_nz, rz, this.p1_d))) + 0.0f;
        final float v2 = Math.fma(this.p2_nx, rx, Math.fma(this.p2_ny, ry, Math.fma(this.p2_nz, rz, this.p2_d))) + 0.0f;
        final float v3 = Math.fma(this.p3_nx, rx, Math.fma(this.p3_ny, ry, Math.fma(this.p3_nz, rz, this.p3_d))) + 0.0f;
        final float v4 = Math.fma(this.p4_nx, rx, Math.fma(this.p4_ny, ry, Math.fma(this.p4_nz, rz, this.p4_d))) + 0.0f;
        final float v5 = Math.fma(this.p5_nx, rx, Math.fma(this.p5_ny, ry, Math.fma(this.p5_nz, rz, this.p5_d))) + 0.0f;
        final int culledMask = (Float.floatToRawIntBits(v0) |
                                Float.floatToRawIntBits(v1) |
                                Float.floatToRawIntBits(v2) |
                                Float.floatToRawIntBits(v3) |
                                Float.floatToRawIntBits(v4) |
                                Float.floatToRawIntBits(v5)) & 0x80000000;
        return culledMask == 0;
    }

    public boolean isSectionVisibleRel(float relCenterX, float relCenterY, float relCenterZ) {
        final float v0 = Math.fma(this.p0_nx, relCenterX, Math.fma(this.p0_ny, relCenterY, Math.fma(this.p0_nz, relCenterZ, this.p0_chunkD))) + 0.0f;
        final float v1 = Math.fma(this.p1_nx, relCenterX, Math.fma(this.p1_ny, relCenterY, Math.fma(this.p1_nz, relCenterZ, this.p1_chunkD))) + 0.0f;
        final float v2 = Math.fma(this.p2_nx, relCenterX, Math.fma(this.p2_ny, relCenterY, Math.fma(this.p2_nz, relCenterZ, this.p2_chunkD))) + 0.0f;
        final float v3 = Math.fma(this.p3_nx, relCenterX, Math.fma(this.p3_ny, relCenterY, Math.fma(this.p3_nz, relCenterZ, this.p3_chunkD))) + 0.0f;
        final float v4 = Math.fma(this.p4_nx, relCenterX, Math.fma(this.p4_ny, relCenterY, Math.fma(this.p4_nz, relCenterZ, this.p4_chunkD))) + 0.0f;
        final float v5 = Math.fma(this.p5_nx, relCenterX, Math.fma(this.p5_ny, relCenterY, Math.fma(this.p5_nz, relCenterZ, this.p5_chunkD))) + 0.0f;
        final int culledMask = (Float.floatToRawIntBits(v0) |
                                Float.floatToRawIntBits(v1) |
                                Float.floatToRawIntBits(v2) |
                                Float.floatToRawIntBits(v3) |
                                Float.floatToRawIntBits(v4) |
                                Float.floatToRawIntBits(v5)) & 0x80000000;

        return culledMask == 0;
    }

    public int cubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        final float relMinX = (float) (minX - this.camX);
        final float relMinY = (float) (minY - this.camY);
        final float relMinZ = (float) (minZ - this.camZ);
        final float relMaxX = (float) (maxX - this.camX);
        final float relMaxY = (float) (maxY - this.camY);
        final float relMaxZ = (float) (maxZ - this.camZ);
        final float cx = (relMinX + relMaxX) * 0.5f;
        final float cy = (relMinY + relMaxY) * 0.5f;
        final float cz = (relMinZ + relMaxZ) * 0.5f;
        final float ex = (relMaxX - relMinX) * 0.5f;
        final float ey = (relMaxY - relMinY) * 0.5f;
        final float ez = (relMaxZ - relMinZ) * 0.5f;
        final float d0 = Math.fma(this.p0_nx, cx, Math.fma(this.p0_ny, cy, Math.fma(this.p0_nz, cz, this.p0_d)));
        final float r0 = Math.fma(this.p0_absNx, ex, Math.fma(this.p0_absNy, ey, this.p0_absNz * ez));
        final float d1 = Math.fma(this.p1_nx, cx, Math.fma(this.p1_ny, cy, Math.fma(this.p1_nz, cz, this.p1_d)));
        final float r1 = Math.fma(this.p1_absNx, ex, Math.fma(this.p1_absNy, ey, this.p1_absNz * ez));
        final float d2 = Math.fma(this.p2_nx, cx, Math.fma(this.p2_ny, cy, Math.fma(this.p2_nz, cz, this.p2_d)));
        final float r2 = Math.fma(this.p2_absNx, ex, Math.fma(this.p2_absNy, ey, this.p2_absNz * ez));
        final float d3 = Math.fma(this.p3_nx, cx, Math.fma(this.p3_ny, cy, Math.fma(this.p3_nz, cz, this.p3_d)));
        final float r3 = Math.fma(this.p3_absNx, ex, Math.fma(this.p3_absNy, ey, this.p3_absNz * ez));
        final float d4 = Math.fma(this.p4_nx, cx, Math.fma(this.p4_ny, cy, Math.fma(this.p4_nz, cz, this.p4_d)));
        final float r4 = Math.fma(this.p4_absNx, ex, Math.fma(this.p4_absNy, ey, this.p4_absNz * ez));
        final float d5 = Math.fma(this.p5_nx, cx, Math.fma(this.p5_ny, cy, Math.fma(this.p5_nz, cz, this.p5_d)));
        final float r5 = Math.fma(this.p5_absNx, ex, Math.fma(this.p5_absNy, ey, this.p5_absNz * ez));
        final int outsideMask = (Float.floatToRawIntBits((d0 + r0) + 0.0f) |
                                 Float.floatToRawIntBits((d1 + r1) + 0.0f) |
                                 Float.floatToRawIntBits((d2 + r2) + 0.0f) |
                                 Float.floatToRawIntBits((d3 + r3) + 0.0f) |
                                 Float.floatToRawIntBits((d4 + r4) + 0.0f) |
                                 Float.floatToRawIntBits((d5 + r5) + 0.0f)) & 0x80000000;

        if (outsideMask != 0) {
            return OUTSIDE;
        }
        final int intersectMask = (Float.floatToRawIntBits((d0 - r0) + 0.0f) |
                                   Float.floatToRawIntBits((d1 - r1) + 0.0f) |
                                   Float.floatToRawIntBits((d2 - r2) + 0.0f) |
                                   Float.floatToRawIntBits((d3 - r3) + 0.0f) |
                                   Float.floatToRawIntBits((d4 - r4) + 0.0f) |
                                   Float.floatToRawIntBits((d5 - r5) + 0.0f)) & 0x80000000;
        return intersectMask != 0 ? INTERSECT : INSIDE;
    }

    public int cubeInFrustumRel(float cx, float cy, float cz, float halfExtent) {
        final float d0 = Math.fma(this.p0_nx, cx, Math.fma(this.p0_ny, cy, Math.fma(this.p0_nz, cz, this.p0_d)));
        final float r0 = halfExtent * this.p0_absSum;
        final float d1 = Math.fma(this.p1_nx, cx, Math.fma(this.p1_ny, cy, Math.fma(this.p1_nz, cz, this.p1_d)));
        final float r1 = halfExtent * this.p1_absSum;
        final float d2 = Math.fma(this.p2_nx, cx, Math.fma(this.p2_ny, cy, Math.fma(this.p2_nz, cz, this.p2_d)));
        final float r2 = halfExtent * this.p2_absSum;
        final float d3 = Math.fma(this.p3_nx, cx, Math.fma(this.p3_ny, cy, Math.fma(this.p3_nz, cz, this.p3_d)));
        final float r3 = halfExtent * this.p3_absSum;
        final float d4 = Math.fma(this.p4_nx, cx, Math.fma(this.p4_ny, cy, Math.fma(this.p4_nz, cz, this.p4_d)));
        final float r4 = halfExtent * this.p4_absSum;
        final float d5 = Math.fma(this.p5_nx, cx, Math.fma(this.p5_ny, cy, Math.fma(this.p5_nz, cz, this.p5_d)));
        final float r5 = halfExtent * this.p5_absSum;

        final int outsideMask = (Float.floatToRawIntBits((d0 + r0) + 0.0f) |
                                 Float.floatToRawIntBits((d1 + r1) + 0.0f) |
                                 Float.floatToRawIntBits((d2 + r2) + 0.0f) |
                                 Float.floatToRawIntBits((d3 + r3) + 0.0f) |
                                 Float.floatToRawIntBits((d4 + r4) + 0.0f) |
                                 Float.floatToRawIntBits((d5 + r5) + 0.0f)) & 0x80000000;
        if (outsideMask != 0) {
            return OUTSIDE;
        }
        final int intersectMask = (Float.floatToRawIntBits((d0 - r0) + 0.0f) |
                                   Float.floatToRawIntBits((d1 - r1) + 0.0f) |
                                   Float.floatToRawIntBits((d2 - r2) + 0.0f) |
                                   Float.floatToRawIntBits((d3 - r3) + 0.0f) |
                                   Float.floatToRawIntBits((d4 - r4) + 0.0f) |
                                   Float.floatToRawIntBits((d5 - r5) + 0.0f)) & 0x80000000;
        return intersectMask != 0 ? INTERSECT : INSIDE;
    }

    public double getCamX() {
        return this.camX;
    }
    public double getCamY() {
        return this.camY;
    }
    public double getCamZ() {
        return this.camZ;
    }

    public void writeChunkPlanes(float[] out) {
        out[0] = this.p0_nx;
        out[1] = this.p0_ny;
        out[2] = this.p0_nz;
        out[3] = this.p0_chunkD;
        out[4] = this.p0_absNy;
        out[5] = this.p1_nx;
        out[6] = this.p1_ny;
        out[7] = this.p1_nz;
        out[8] = this.p1_chunkD;
        out[9] = this.p1_absNy;
        out[10] = this.p2_nx;
        out[11] = this.p2_ny;
        out[12] = this.p2_nz;
        out[13] = this.p2_chunkD;
        out[14] = this.p2_absNy;
        out[15] = this.p3_nx;
        out[16] = this.p3_ny;
        out[17] = this.p3_nz;
        out[18] = this.p3_chunkD;
        out[19] = this.p3_absNy;
        out[20] = this.p4_nx;
        out[21] = this.p4_ny;
        out[22] = this.p4_nz;
        out[23] = this.p4_chunkD;
        out[24] = this.p4_absNy;
        out[25] = this.p5_nx;
        out[26] = this.p5_ny;
        out[27] = this.p5_nz;
        out[28] = this.p5_chunkD;
        out[29] = this.p5_absNy;
    }
}
