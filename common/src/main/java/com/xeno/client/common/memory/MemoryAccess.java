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

package com.xeno.client.common.memory;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import sun.misc.Unsafe;
import java.lang.ref.Cleaner;
import java.lang.reflect.Field;
import java.nio.ByteOrder;

/**
 * Utility class.
 * <p>
 * This class and its underlying implementation based on {@link sun.misc.Unsafe}
 * are explicitly marked as Deprecated by both us and
 * the Java platform (via OpenJDK JEP 471/498).
 * </p>
 * <p>
 * Despite this deprecation status, we will continue using it
 * across our mod due to its performance capabilities. We will not migrate to alternative
 * abstractions until sun.misc.Unsafe methods are entirely removed from Java.
 * </p>
 * <p>
 * That said, we will write future code to be more agnostic, ensuring it can easily be
 * patched or migrated to alternative APIs like VarHandle and FFM when Unsafe methods are removed.
 * </p>
 */
@Deprecated(since="0.1.0", forRemoval=true)
public final class MemoryAccess {
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final Unsafe UNSAFE;
    private static final Cleaner NATIVE_CLEANER = Cleaner.create();
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final boolean IS_LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long BUFFER_ADDRESS_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long INT_ARRAY_BASE_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long FLOAT_ARRAY_BASE_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long LONG_ARRAY_BASE_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long VEC3_X_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long VEC3_Y_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long VEC3_Z_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long AABB_MIN_X_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long AABB_MIN_Y_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long AABB_MIN_Z_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long AABB_MAX_X_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long AABB_MAX_Y_OFFSET;
    @Deprecated(since="0.1.0", forRemoval=true)
    private static final long AABB_MAX_Z_OFFSET;

    static {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            UNSAFE = (Unsafe) field.get(null);
            BUFFER_ADDRESS_OFFSET = UNSAFE.objectFieldOffset(java.nio.Buffer.class.getDeclaredField("address"));
            INT_ARRAY_BASE_OFFSET = UNSAFE.arrayBaseOffset(int[].class);
            FLOAT_ARRAY_BASE_OFFSET = UNSAFE.arrayBaseOffset(float[].class);
            LONG_ARRAY_BASE_OFFSET = UNSAFE.arrayBaseOffset(long[].class);
            VEC3_X_OFFSET = UNSAFE.objectFieldOffset(Vec3.class.getDeclaredField("x"));
            VEC3_Y_OFFSET = UNSAFE.objectFieldOffset(Vec3.class.getDeclaredField("y"));
            VEC3_Z_OFFSET = UNSAFE.objectFieldOffset(Vec3.class.getDeclaredField("z"));
            AABB_MIN_X_OFFSET = UNSAFE.objectFieldOffset(AABB.class.getDeclaredField("minX"));
            AABB_MIN_Y_OFFSET = UNSAFE.objectFieldOffset(AABB.class.getDeclaredField("minY"));
            AABB_MIN_Z_OFFSET = UNSAFE.objectFieldOffset(AABB.class.getDeclaredField("minZ"));
            AABB_MAX_X_OFFSET = UNSAFE.objectFieldOffset(AABB.class.getDeclaredField("maxX"));
            AABB_MAX_Y_OFFSET = UNSAFE.objectFieldOffset(AABB.class.getDeclaredField("maxY"));
            AABB_MAX_Z_OFFSET = UNSAFE.objectFieldOffset(AABB.class.getDeclaredField("maxZ"));
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new RuntimeException("Strange! , Couldn't obtain reference to sun.misc.unsafe ", e);
        }
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    private MemoryAccess() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long getAddress(java.nio.ByteBuffer buffer) {
        return UNSAFE.getLong(buffer, BUFFER_ADDRESS_OFFSET);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static int packShorts(short first, short second) {
        int packed = ((int) second & 0xFFFF) << 16 | ((int) first & 0xFFFF);
        return IS_LITTLE_ENDIAN ? packed : Integer.reverseBytes(packed);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long packShorts(short first, short second, short third, short fourth) {
        long packed = ((long) fourth & 0xFFFFL) << 48
                | ((long) third & 0xFFFFL) << 32
                | ((long) second & 0xFFFFL) << 16
                | ((long) first & 0xFFFFL);
        if (!IS_LITTLE_ENDIAN) {
            packed = Long.rotateLeft(Long.reverseBytes(packed), 16);
        }
        return packed;
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long fieldOffset(Class<?> owner, String fieldName) {
        try {
            return UNSAFE.objectFieldOffset(owner.getDeclaredField(fieldName));
        } catch (NoSuchFieldException e) {
            throw new RuntimeException("Field not found: " + owner.getName() + "." + fieldName, e);
        }
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static int getInt(Object target, long offset) {
        return UNSAFE.getInt(target, offset);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static int getInt(long address) {
        return UNSAFE.getInt(null, address);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long getLong(long address) {
        return UNSAFE.getLong(null, address);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static float getFloat(long address) {
        return UNSAFE.getFloat(null, address);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static short getShort(long address) {
        return UNSAFE.getShort(null, address);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static byte getByte(long address) {
        return UNSAFE.getByte(null, address);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void putLong(long address, long value) {
        UNSAFE.putLong(null, address, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void putFloat(long address, float value) {
        UNSAFE.putFloat(null, address, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void putInt(long address, int value) {
        UNSAFE.putInt(null, address, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void putShort(long address, short value) {
        UNSAFE.putShort(null, address, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void putByte(long address, byte value) {
        UNSAFE.putByte(null, address, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long packFloats(float first, float second) {
        final int f1 = Float.floatToRawIntBits(first);
        final int f2 = Float.floatToRawIntBits(second);
        long packed = ((long) f2 << 32) | (f1 & 0xFFFFFFFFL);
        return IS_LITTLE_ENDIAN ? packed : Long.reverseBytes(((long) f1 << 32) | (f2 & 0xFFFFFFFFL));
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long allocateMemory(long bytes) {
        return UNSAFE.allocateMemory(bytes);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long reallocateMemory(long address, long bytes) {
        return address == 0L ? UNSAFE.allocateMemory(bytes) : UNSAFE.reallocateMemory(address, bytes);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void freeMemory(long address) {
        if (address != 0L) {
            UNSAFE.freeMemory(address);
        }
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void registerCleanup(Object owner, Runnable action) {
        NATIVE_CLEANER.register(owner, action);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void putAddress(long address, long value) {
        UNSAFE.putAddress(address, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void copyMemory(long srcAddress, long dstAddress, long bytes) {
        UNSAFE.copyMemory(null, srcAddress, null, dstAddress, bytes);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void setMemory(long address, long bytes, byte value) {
        UNSAFE.setMemory(null, address, bytes, value);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void copyFromFloatArray(float[] src, int srcOffset, long dstAddress, int floatCount) {
        UNSAFE.copyMemory(src, FLOAT_ARRAY_BASE_OFFSET + (long) srcOffset * 4L, null, dstAddress, (long) floatCount * 4L);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void copyFromIntArray(int[] src, int srcOffset, long dstAddress, int intCount) {
        UNSAFE.copyMemory(src, INT_ARRAY_BASE_OFFSET + (long) srcOffset * 4L, null, dstAddress, (long) intCount * 4L);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void copyToIntArray(long srcAddress, int[] dst, int dstOffset, int intCount) {
        UNSAFE.copyMemory(null, srcAddress, dst, INT_ARRAY_BASE_OFFSET + (long) dstOffset * 4L, (long) intCount * 4L);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void copyFromLongArray(long[] src, int srcOffset, long dstAddress, int longCount) {
        UNSAFE.copyMemory(src, LONG_ARRAY_BASE_OFFSET + (long) srcOffset * 8L, null, dstAddress, (long) longCount * 8L);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void copyToLongArray(long srcAddress, long[] dst, int dstOffset, int longCount) {
        UNSAFE.copyMemory(null, srcAddress, dst, LONG_ARRAY_BASE_OFFSET + (long) dstOffset * 8L, (long) longCount * 8L);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static long packInts(int first, int second) {
        long packed = ((long) second << 32) | (first & 0xFFFFFFFFL);
        return IS_LITTLE_ENDIAN ? packed : Long.reverseBytes(((long) first << 32) | (second & 0xFFFFFFFFL));
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void setVec3(Vec3 vec, double vx, double vy, double vz) {
        UNSAFE.putDouble(vec, VEC3_X_OFFSET, vx);
        UNSAFE.putDouble(vec, VEC3_Y_OFFSET, vy);
        UNSAFE.putDouble(vec, VEC3_Z_OFFSET, vz);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void setAabb(AABB bb, double ax0, double ay0, double az0, double ax1, double ay1, double az1) {
        UNSAFE.putDouble(bb, AABB_MIN_X_OFFSET, ax0);
        UNSAFE.putDouble(bb, AABB_MIN_Y_OFFSET, ay0);
        UNSAFE.putDouble(bb, AABB_MIN_Z_OFFSET, az0);
        UNSAFE.putDouble(bb, AABB_MAX_X_OFFSET, ax1);
        UNSAFE.putDouble(bb, AABB_MAX_Y_OFFSET, ay1);
        UNSAFE.putDouble(bb, AABB_MAX_Z_OFFSET, az1);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void moveAabb(AABB bb, double dx, double dy, double dz) {
        UNSAFE.putDouble(bb, AABB_MIN_X_OFFSET, UNSAFE.getDouble(bb, AABB_MIN_X_OFFSET) + dx);
        UNSAFE.putDouble(bb, AABB_MIN_Y_OFFSET, UNSAFE.getDouble(bb, AABB_MIN_Y_OFFSET) + dy);
        UNSAFE.putDouble(bb, AABB_MIN_Z_OFFSET, UNSAFE.getDouble(bb, AABB_MIN_Z_OFFSET) + dz);
        UNSAFE.putDouble(bb, AABB_MAX_X_OFFSET, UNSAFE.getDouble(bb, AABB_MAX_X_OFFSET) + dx);
        UNSAFE.putDouble(bb, AABB_MAX_Y_OFFSET, UNSAFE.getDouble(bb, AABB_MAX_Y_OFFSET) + dy);
        UNSAFE.putDouble(bb, AABB_MAX_Z_OFFSET, UNSAFE.getDouble(bb, AABB_MAX_Z_OFFSET) + dz);
    }

    @Deprecated(since="0.1.0", forRemoval=true)
    public static void writeMat4f(long addr, Matrix4fc m) {
        UNSAFE.putLong(null, addr, packFloats(m.m00(), m.m01()));
        UNSAFE.putLong(null, addr + 8L, packFloats(m.m02(), m.m03()));
        UNSAFE.putLong(null, addr + 16L, packFloats(m.m10(), m.m11()));
        UNSAFE.putLong(null, addr + 24L, packFloats(m.m12(), m.m13()));
        UNSAFE.putLong(null, addr + 32L, packFloats(m.m20(), m.m21()));
        UNSAFE.putLong(null, addr + 40L, packFloats(m.m22(), m.m23()));
        UNSAFE.putLong(null, addr + 48L, packFloats(m.m30(), m.m31()));
        UNSAFE.putLong(null, addr + 56L, packFloats(m.m32(), m.m33()));
    }
}
