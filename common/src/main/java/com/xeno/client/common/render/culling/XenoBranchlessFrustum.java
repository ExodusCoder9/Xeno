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

package com.xeno.client.common.render.culling;

import com.xeno.client.common.memory.MemoryAccess;
import net.minecraft.world.phys.AABB;
import org.joml.FrustumIntersection;
import org.joml.Matrix4fc;

public final class XenoBranchlessFrustum {
    public static final int INSIDE = FrustumIntersection.INSIDE;
    public static final int INTERSECT = FrustumIntersection.INTERSECT;
    public static final int OUTSIDE = FrustumIntersection.OUTSIDE;
    private static final float DEFAULT_SECTION_EXTENT = 8.0f;
    private static final float PADDED_SECTION_EXTENT = 8.25f;
    private float p0_nx, p0_ny, p0_nz, p0_d;
    private float p0_absNx, p0_absNy, p0_absNz, p0_chunkD;
    private float p1_nx, p1_ny, p1_nz, p1_d;
    private float p1_absNx, p1_absNy, p1_absNz, p1_chunkD;
    private float p2_nx, p2_ny, p2_nz, p2_d;
    private float p2_absNx, p2_absNy, p2_absNz, p2_chunkD;
    private float p3_nx, p3_ny, p3_nz, p3_d;
    private float p3_absNx, p3_absNy, p3_absNz, p3_chunkD;
    private float p4_nx, p4_ny, p4_nz, p4_d;
    private float p4_absNx, p4_absNy, p4_absNz, p4_chunkD;
    private float p5_nx, p5_ny, p5_nz, p5_d;
    private float p5_absNx, p5_absNy, p5_absNz, p5_chunkD;
    private double camX;
    private double camY;
    private double camZ;
    public XenoBranchlessFrustum() {
    }

    public XenoBranchlessFrustum(XenoBranchlessFrustum other) {
        this.copyFrom(other);
    }

    public void copyFrom(XenoBranchlessFrustum other) {
        this.p0_nx = other.p0_nx;
        this.p0_ny = other.p0_ny;
        this.p0_nz = other.p0_nz;
        this.p0_d = other.p0_d;
        this.p0_absNx = other.p0_absNx;
        this.p0_absNy = other.p0_absNy;
        this.p0_absNz = other.p0_absNz;
        this.p0_chunkD = other.p0_chunkD;
        this.p1_nx = other.p1_nx;
        this.p1_ny = other.p1_ny;
        this.p1_nz = other.p1_nz;
        this.p1_d = other.p1_d;
        this.p1_absNx = other.p1_absNx;
        this.p1_absNy = other.p1_absNy;
        this.p1_absNz = other.p1_absNz;
        this.p1_chunkD = other.p1_chunkD;
        this.p2_nx = other.p2_nx;
        this.p2_ny = other.p2_ny;
        this.p2_nz = other.p2_nz;
        this.p2_d = other.p2_d;
        this.p2_absNx = other.p2_absNx;
        this.p2_absNy = other.p2_absNy;
        this.p2_absNz = other.p2_absNz;
        this.p2_chunkD = other.p2_chunkD;
        this.p3_nx = other.p3_nx;
        this.p3_ny = other.p3_ny;
        this.p3_nz = other.p3_nz;
        this.p3_d = other.p3_d;
        this.p3_absNx = other.p3_absNx;
        this.p3_absNy = other.p3_absNy;
        this.p3_absNz = other.p3_absNz;
        this.p3_chunkD = other.p3_chunkD;
        this.p4_nx = other.p4_nx;
        this.p4_ny = other.p4_ny;
        this.p4_nz = other.p4_nz;
        this.p4_d = other.p4_d;
        this.p4_absNx = other.p4_absNx;
        this.p4_absNy = other.p4_absNy;
        this.p4_absNz = other.p4_absNz;
        this.p4_chunkD = other.p4_chunkD;
        this.p5_nx = other.p5_nx;
        this.p5_ny = other.p5_ny;
        this.p5_nz = other.p5_nz;
        this.p5_d = other.p5_d;
        this.p5_absNx = other.p5_absNx;
        this.p5_absNy = other.p5_absNy;
        this.p5_absNz = other.p5_absNz;
        this.p5_chunkD = other.p5_chunkD;
        this.camX = other.camX;
        this.camY = other.camY;
        this.camZ = other.camZ;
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
        this.p0_chunkD = this.p0_d + DEFAULT_SECTION_EXTENT * (this.p0_absNx + this.p0_absNy + this.p0_absNz);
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
        this.p1_chunkD = this.p1_d + DEFAULT_SECTION_EXTENT * (this.p1_absNx + this.p1_absNy + this.p1_absNz);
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
        this.p2_chunkD = this.p2_d + DEFAULT_SECTION_EXTENT * (this.p2_absNx + this.p2_absNy + this.p2_absNz);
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
        this.p3_chunkD = this.p3_d + DEFAULT_SECTION_EXTENT * (this.p3_absNx + this.p3_absNy + this.p3_absNz);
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
        this.p4_chunkD = this.p4_d + DEFAULT_SECTION_EXTENT * (this.p4_absNx + this.p4_absNy + this.p4_absNz);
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
        this.p5_chunkD = this.p5_d + DEFAULT_SECTION_EXTENT * (this.p5_absNx + this.p5_absNy + this.p5_absNz);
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
        final float v0 = this.p0_nx * cx + this.p0_ny * cy + this.p0_nz * cz + this.p0_absNx * ex + this.p0_absNy * ey + this.p0_absNz * ez + this.p0_d + 0.0f;
        final float v1 = this.p1_nx * cx + this.p1_ny * cy + this.p1_nz * cz + this.p1_absNx * ex + this.p1_absNy * ey + this.p1_absNz * ez + this.p1_d + 0.0f;
        final float v2 = this.p2_nx * cx + this.p2_ny * cy + this.p2_nz * cz + this.p2_absNx * ex + this.p2_absNy * ey + this.p2_absNz * ez + this.p2_d + 0.0f;
        final float v3 = this.p3_nx * cx + this.p3_ny * cy + this.p3_nz * cz + this.p3_absNx * ex + this.p3_absNy * ey + this.p3_absNz * ez + this.p3_d + 0.0f;
        final float v4 = this.p4_nx * cx + this.p4_ny * cy + this.p4_nz * cz + this.p4_absNx * ex + this.p4_absNy * ey + this.p4_absNz * ez + this.p4_d + 0.0f;
        final float v5 = this.p5_nx * cx + this.p5_ny * cy + this.p5_nz * cz + this.p5_absNx * ex + this.p5_absNy * ey + this.p5_absNz * ez + this.p5_d + 0.0f;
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
        final float v0 = this.p0_nx * rx + this.p0_ny * ry + this.p0_nz * rz + this.p0_d;
        final float v1 = this.p1_nx * rx + this.p1_ny * ry + this.p1_nz * rz + this.p1_d;
        final float v2 = this.p2_nx * rx + this.p2_ny * ry + this.p2_nz * rz + this.p2_d;
        final float v3 = this.p3_nx * rx + this.p3_ny * ry + this.p3_nz * rz + this.p3_d;
        final float v4 = this.p4_nx * rx + this.p4_ny * ry + this.p4_nz * rz + this.p4_d;
        final float v5 = this.p5_nx * rx + this.p5_ny * ry + this.p5_nz * rz + this.p5_d;
        final int culledMask = (Float.floatToRawIntBits(v0) |
                                Float.floatToRawIntBits(v1) |
                                Float.floatToRawIntBits(v2) |
                                Float.floatToRawIntBits(v3) |
                                Float.floatToRawIntBits(v4) |
                                Float.floatToRawIntBits(v5)) & 0x80000000;
        return culledMask == 0;
    }

    public boolean isSectionVisibleRel(float relCenterX, float relCenterY, float relCenterZ) {
        final float v0 = this.p0_nx * relCenterX + this.p0_ny * relCenterY + this.p0_nz * relCenterZ + this.p0_chunkD + 0.0f;
        final float v1 = this.p1_nx * relCenterX + this.p1_ny * relCenterY + this.p1_nz * relCenterZ + this.p1_chunkD + 0.0f;
        final float v2 = this.p2_nx * relCenterX + this.p2_ny * relCenterY + this.p2_nz * relCenterZ + this.p2_chunkD + 0.0f;
        final float v3 = this.p3_nx * relCenterX + this.p3_ny * relCenterY + this.p3_nz * relCenterZ + this.p3_chunkD + 0.0f;
        final float v4 = this.p4_nx * relCenterX + this.p4_ny * relCenterY + this.p4_nz * relCenterZ + this.p4_chunkD + 0.0f;
        final float v5 = this.p5_nx * relCenterX + this.p5_ny * relCenterY + this.p5_nz * relCenterZ + this.p5_chunkD + 0.0f;
        final int culledMask = (Float.floatToRawIntBits(v0) |
                                Float.floatToRawIntBits(v1) |
                                Float.floatToRawIntBits(v2) |
                                Float.floatToRawIntBits(v3) |
                                Float.floatToRawIntBits(v4) |
                                Float.floatToRawIntBits(v5)) & 0x80000000;

        return culledMask == 0;
    }

    public boolean isPaddedSectionCulledRel(float relCenterX, float relCenterY, float relCenterZ) {
        final float v0 = this.p0_nx * relCenterX + this.p0_ny * relCenterY + this.p0_nz * relCenterZ + this.p0_absNx * PADDED_SECTION_EXTENT + this.p0_absNy * PADDED_SECTION_EXTENT + this.p0_absNz * PADDED_SECTION_EXTENT + this.p0_d;
        final float v1 = this.p1_nx * relCenterX + this.p1_ny * relCenterY + this.p1_nz * relCenterZ + this.p1_absNx * PADDED_SECTION_EXTENT + this.p1_absNy * PADDED_SECTION_EXTENT + this.p1_absNz * PADDED_SECTION_EXTENT + this.p1_d;
        final float v2 = this.p2_nx * relCenterX + this.p2_ny * relCenterY + this.p2_nz * relCenterZ + this.p2_absNx * PADDED_SECTION_EXTENT + this.p2_absNy * PADDED_SECTION_EXTENT + this.p2_absNz * PADDED_SECTION_EXTENT + this.p2_d;
        final float v3 = this.p3_nx * relCenterX + this.p3_ny * relCenterY + this.p3_nz * relCenterZ + this.p3_absNx * PADDED_SECTION_EXTENT + this.p3_absNy * PADDED_SECTION_EXTENT + this.p3_absNz * PADDED_SECTION_EXTENT + this.p3_d;
        final float v4 = this.p4_nx * relCenterX + this.p4_ny * relCenterY + this.p4_nz * relCenterZ + this.p4_absNx * PADDED_SECTION_EXTENT + this.p4_absNy * PADDED_SECTION_EXTENT + this.p4_absNz * PADDED_SECTION_EXTENT + this.p4_d;
        final float v5 = this.p5_nx * relCenterX + this.p5_ny * relCenterY + this.p5_nz * relCenterZ + this.p5_absNx * PADDED_SECTION_EXTENT + this.p5_absNy * PADDED_SECTION_EXTENT + this.p5_absNz * PADDED_SECTION_EXTENT + this.p5_d;
        final int culledMask = (Float.floatToRawIntBits(v0) |
                                Float.floatToRawIntBits(v1) |
                                Float.floatToRawIntBits(v2) |
                                Float.floatToRawIntBits(v3) |
                                Float.floatToRawIntBits(v4) |
                                Float.floatToRawIntBits(v5)) & 0x80000000;

        return culledMask != 0;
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
        final float vp0 = this.p0_nx * cx + this.p0_ny * cy + this.p0_nz * cz + this.p0_absNx * ex + this.p0_absNy * ey + this.p0_absNz * ez + this.p0_d + 0.0f;
        final float vp1 = this.p1_nx * cx + this.p1_ny * cy + this.p1_nz * cz + this.p1_absNx * ex + this.p1_absNy * ey + this.p1_absNz * ez + this.p1_d + 0.0f;
        final float vp2 = this.p2_nx * cx + this.p2_ny * cy + this.p2_nz * cz + this.p2_absNx * ex + this.p2_absNy * ey + this.p2_absNz * ez + this.p2_d + 0.0f;
        final float vp3 = this.p3_nx * cx + this.p3_ny * cy + this.p3_nz * cz + this.p3_absNx * ex + this.p3_absNy * ey + this.p3_absNz * ez + this.p3_d + 0.0f;
        final float vp4 = this.p4_nx * cx + this.p4_ny * cy + this.p4_nz * cz + this.p4_absNx * ex + this.p4_absNy * ey + this.p4_absNz * ez + this.p4_d + 0.0f;
        final float vp5 = this.p5_nx * cx + this.p5_ny * cy + this.p5_nz * cz + this.p5_absNx * ex + this.p5_absNy * ey + this.p5_absNz * ez + this.p5_d + 0.0f;
        final int outsideMask = (Float.floatToRawIntBits(vp0) |
                                 Float.floatToRawIntBits(vp1) |
                                 Float.floatToRawIntBits(vp2) |
                                 Float.floatToRawIntBits(vp3) |
                                 Float.floatToRawIntBits(vp4) |
                                 Float.floatToRawIntBits(vp5)) & 0x80000000;

        if (outsideMask != 0) {
            return OUTSIDE;
        }
        final float vn0 = this.p0_nx * cx + this.p0_ny * cy + this.p0_nz * cz - (this.p0_absNx * ex + this.p0_absNy * ey + this.p0_absNz * ez) + this.p0_d + 0.0f;
        final float vn1 = this.p1_nx * cx + this.p1_ny * cy + this.p1_nz * cz - (this.p1_absNx * ex + this.p1_absNy * ey + this.p1_absNz * ez) + this.p1_d + 0.0f;
        final float vn2 = this.p2_nx * cx + this.p2_ny * cy + this.p2_nz * cz - (this.p2_absNx * ex + this.p2_absNy * ey + this.p2_absNz * ez) + this.p2_d + 0.0f;
        final float vn3 = this.p3_nx * cx + this.p3_ny * cy + this.p3_nz * cz - (this.p3_absNx * ex + this.p3_absNy * ey + this.p3_absNz * ez) + this.p3_d + 0.0f;
        final float vn4 = this.p4_nx * cx + this.p4_ny * cy + this.p4_nz * cz - (this.p4_absNx * ex + this.p4_absNy * ey + this.p4_absNz * ez) + this.p4_d + 0.0f;
        final float vn5 = this.p5_nx * cx + this.p5_ny * cy + this.p5_nz * cz - (this.p5_absNx * ex + this.p5_absNy * ey + this.p5_absNz * ez) + this.p5_d + 0.0f;
        final int intersectMask = (Float.floatToRawIntBits(vn0) |
                                   Float.floatToRawIntBits(vn1) |
                                   Float.floatToRawIntBits(vn2) |
                                   Float.floatToRawIntBits(vn3) |
                                   Float.floatToRawIntBits(vn4) |
                                   Float.floatToRawIntBits(vn5)) & 0x80000000;
        return intersectMask != 0 ? INTERSECT : INSIDE;
    }

    public int cubeInFrustumRel(float cx, float cy, float cz, float halfExtent) {
        final float d0 = this.p0_nx * cx + this.p0_ny * cy + this.p0_nz * cz + this.p0_d;
        final float r0 = halfExtent * (this.p0_absNx + this.p0_absNy + this.p0_absNz);
        final float d1 = this.p1_nx * cx + this.p1_ny * cy + this.p1_nz * cz + this.p1_d;
        final float r1 = halfExtent * (this.p1_absNx + this.p1_absNy + this.p1_absNz);
        final float d2 = this.p2_nx * cx + this.p2_ny * cy + this.p2_nz * cz + this.p2_d;
        final float r2 = halfExtent * (this.p2_absNx + this.p2_absNy + this.p2_absNz);
        final float d3 = this.p3_nx * cx + this.p3_ny * cy + this.p3_nz * cz + this.p3_d;
        final float r3 = halfExtent * (this.p3_absNx + this.p3_absNy + this.p3_absNz);
        final float d4 = this.p4_nx * cx + this.p4_ny * cy + this.p4_nz * cz + this.p4_d;
        final float r4 = halfExtent * (this.p4_absNx + this.p4_absNy + this.p4_absNz);
        final float d5 = this.p5_nx * cx + this.p5_ny * cy + this.p5_nz * cz + this.p5_d;
        final float r5 = halfExtent * (this.p5_absNx + this.p5_absNy + this.p5_absNz);

        final int outsideMask = (Float.floatToRawIntBits(d0 + r0) |
                                 Float.floatToRawIntBits(d1 + r1) |
                                 Float.floatToRawIntBits(d2 + r2) |
                                 Float.floatToRawIntBits(d3 + r3) |
                                 Float.floatToRawIntBits(d4 + r4) |
                                 Float.floatToRawIntBits(d5 + r5)) & 0x80000000;
        if (outsideMask != 0) {
            return OUTSIDE;
        }
        final int intersectMask = (Float.floatToRawIntBits(d0 - r0) |
                                   Float.floatToRawIntBits(d1 - r1) |
                                   Float.floatToRawIntBits(d2 - r2) |
                                   Float.floatToRawIntBits(d3 - r3) |
                                   Float.floatToRawIntBits(d4 - r4) |
                                   Float.floatToRawIntBits(d5 - r5)) & 0x80000000;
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

    public void writeChunkPlanes(long addr) {
        MemoryAccess.putFloat(addr, this.p0_nx);
        MemoryAccess.putFloat(addr + 4L, this.p0_ny);
        MemoryAccess.putFloat(addr + 8L, this.p0_nz);
        MemoryAccess.putFloat(addr + 12L, this.p0_chunkD);
        MemoryAccess.putFloat(addr + 16L, this.p1_nx);
        MemoryAccess.putFloat(addr + 20L, this.p1_ny);
        MemoryAccess.putFloat(addr + 24L, this.p1_nz);
        MemoryAccess.putFloat(addr + 28L, this.p1_chunkD);
        MemoryAccess.putFloat(addr + 32L, this.p2_nx);
        MemoryAccess.putFloat(addr + 36L, this.p2_ny);
        MemoryAccess.putFloat(addr + 40L, this.p2_nz);
        MemoryAccess.putFloat(addr + 44L, this.p2_chunkD);
        MemoryAccess.putFloat(addr + 48L, this.p3_nx);
        MemoryAccess.putFloat(addr + 52L, this.p3_ny);
        MemoryAccess.putFloat(addr + 56L, this.p3_nz);
        MemoryAccess.putFloat(addr + 60L, this.p3_chunkD);
        MemoryAccess.putFloat(addr + 64L, this.p4_nx);
        MemoryAccess.putFloat(addr + 68L, this.p4_ny);
        MemoryAccess.putFloat(addr + 72L, this.p4_nz);
        MemoryAccess.putFloat(addr + 76L, this.p4_chunkD);
        MemoryAccess.putFloat(addr + 80L, this.p5_nx);
        MemoryAccess.putFloat(addr + 84L, this.p5_ny);
        MemoryAccess.putFloat(addr + 88L, this.p5_nz);
        MemoryAccess.putFloat(addr + 92L, this.p5_chunkD);
    }
}
