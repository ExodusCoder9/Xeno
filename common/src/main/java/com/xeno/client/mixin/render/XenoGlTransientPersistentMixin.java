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

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.util.TransientBlockAllocator;
import com.xeno.client.common.render.XenoGlPersistentAllocAccess;
import com.xeno.client.common.render.XenoTransientBlockAllocatorAccess;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlTransientMemory$PersistentMapping", remap = false)
public abstract class XenoGlTransientPersistentMixin {
    @Shadow
    @Final
    private TransientBlockAllocator<?> stagingBlockAllocator;

    @Shadow
    @Final
    private TransientBlockAllocator<?> gpuBlockAllocator;

    @Shadow
    @Final
    private TransientBlockAllocator<?> gpuMappedBlockAllocator;

    @Unique
    private static final Runnable XENO$NO_OP = () -> {};

    @Unique
    private static final MethodHandle XENO$TRANSIENT_BUFFER_CTOR;

    @Unique
    private static final MethodHandle XENO$DEVICE_GETTER;

    static {
        try {
            Class<?> tmCls = Class.forName("com.mojang.renderpearl.backend.opengl.GlTransientMemory");
            Class<?> devCls = Class.forName("com.mojang.renderpearl.backend.opengl.GlDevice");
            Class<?> bufCls = Class.forName("com.mojang.renderpearl.backend.opengl.GlTransientMemory$TransientGpuBuffer");
            Constructor<?> ctor = bufCls.getDeclaredConstructor(tmCls, devCls, int.class, int.class, long.class);
            ctor.setAccessible(true);
            XENO$TRANSIENT_BUFFER_CTOR = MethodHandles.lookup().unreflectConstructor(ctor);

            Field devField = tmCls.getDeclaredField("device");
            devField.setAccessible(true);
            XENO$DEVICE_GETTER = MethodHandles.lookup().unreflectGetter(devField);
        } catch (Throwable t) {
            throw new ExceptionInInitializerError(t);
        }
    }

    @Unique
    private GpuBuffer xeno$newTransientGpuBuffer(int glBuffer, int usage, long size) {
        try {
            Object dev = XENO$DEVICE_GETTER.invoke(this);
            return (GpuBuffer) XENO$TRANSIENT_BUFFER_CTOR.invoke(this, dev, glBuffer, usage, size);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    /**
     * @author ExodusCoder9
     * @reason allocateStaging
     */
    @Overwrite
    public GpuBufferSlice.MappedView allocateStaging(long size, long alignment, int usage, long minSize, long step) {
        XenoTransientBlockAllocatorAccess alloc = (XenoTransientBlockAllocatorAccess) this.stagingBlockAllocator;
        alloc.xeno$allocateRaw(size, alignment, minSize, step);
        XenoGlPersistentAllocAccess block = (XenoGlPersistentAllocAccess) alloc.xeno$lastBlock();
        long offset = alloc.xeno$lastOffset();
        long actualSize = alloc.xeno$lastSize();
        GpuBuffer buffer = this.xeno$newTransientGpuBuffer(block.xeno$glBuffer(), usage, (int) block.xeno$size());
        ByteBuffer data = MemoryUtil.memByteBuffer(block.xeno$hostPtr() + offset, (int) actualSize);
        return new GpuBufferSlice.MappedView(new GpuBufferSlice(buffer, offset, actualSize), data, XENO$NO_OP);
    }

    /**
     * @author ExodusCoder9
     * @reason allocateGpu
     */
    @Overwrite
    public GpuBufferSlice allocateGpu(long size, long alignment, int usage, long minSize, long step) {
        XenoTransientBlockAllocatorAccess alloc = (XenoTransientBlockAllocatorAccess) this.gpuBlockAllocator;
        alloc.xeno$allocateRaw(size, alignment, minSize, step);
        XenoGlPersistentAllocAccess block = (XenoGlPersistentAllocAccess) alloc.xeno$lastBlock();
        long offset = alloc.xeno$lastOffset();
        long actualSize = alloc.xeno$lastSize();
        GpuBuffer buffer = this.xeno$newTransientGpuBuffer(block.xeno$glBuffer(), usage, (int) block.xeno$size());
        return new GpuBufferSlice(buffer, offset, actualSize);
    }

    /**
     * @author ExodusCoder9
     * @reason allocateGpuMapped
     */
    @Overwrite
    public GpuBufferSlice.MappedView allocateGpuMapped(long size, long alignment, int usage, long minSize, long step) {
        XenoTransientBlockAllocatorAccess alloc = (XenoTransientBlockAllocatorAccess) this.gpuMappedBlockAllocator;
        alloc.xeno$allocateRaw(size, alignment, minSize, step);
        XenoGlPersistentAllocAccess block = (XenoGlPersistentAllocAccess) alloc.xeno$lastBlock();
        long offset = alloc.xeno$lastOffset();
        long actualSize = alloc.xeno$lastSize();
        GpuBuffer buffer = this.xeno$newTransientGpuBuffer(block.xeno$glBuffer(), usage, (int) block.xeno$size());
        ByteBuffer data = MemoryUtil.memByteBuffer(block.xeno$hostPtr() + offset, (int) actualSize);
        return new GpuBufferSlice.MappedView(new GpuBufferSlice(buffer, offset, actualSize), data, XENO$NO_OP);
    }
}
