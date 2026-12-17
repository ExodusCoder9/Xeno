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
import com.mojang.renderpearl.backend.vulkan.VulkanTransientMemory;
import com.xeno.client.common.render.XenoTransientBlockAllocatorAccess;
import com.xeno.client.common.render.XenoVulkanAllocAccess;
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

@Mixin(value = VulkanTransientMemory.class, remap = false)
public abstract class XenoVulkanTransientMemoryMixin {
    @Shadow
    @Final
    private TransientBlockAllocator<TransientBlockAllocator.Allocator.CpuBlock> cpuBlockAllocator;

    @Shadow
    @Final
    private TransientBlockAllocator<?> stagingBlockAllocator;

    @Shadow
    @Final
    private TransientBlockAllocator<?> gpuBlockAllocator;

    @Shadow
    @Final
    private TransientBlockAllocator<?> gpuMappedBlockAllocator;

    @Shadow
    private long submitIndex;

    @Unique
    private static final Runnable XENO$NO_OP = () -> {};

    @Unique
    private static final MethodHandle XENO$VK_TRANSIENT_BUFFER_CTOR;

    @Unique
    private static final MethodHandle XENO$PAIR_CPU_GETTER;

    @Unique
    private static final MethodHandle XENO$PAIR_GPU_GETTER;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Class<?> bufCls = Class.forName("com.mojang.renderpearl.backend.vulkan.VulkanTransientMemory$TransientGpuBuffer");
            Constructor<?> ctor = bufCls.getDeclaredConstructor(
                    VulkanTransientMemory.class, long.class, int.class, int.class, long.class
            );
            ctor.setAccessible(true);
            XENO$VK_TRANSIENT_BUFFER_CTOR = lookup.unreflectConstructor(ctor);

            Class<?> pairCls = Class.forName("com.mojang.renderpearl.backend.vulkan.VulkanTransientMemory$TransferPair");
            Field cpuField = pairCls.getDeclaredField("cpu");
            cpuField.setAccessible(true);
            XENO$PAIR_CPU_GETTER = lookup.unreflectGetter(cpuField);

            Field gpuField = pairCls.getDeclaredField("gpu");
            gpuField.setAccessible(true);
            XENO$PAIR_GPU_GETTER = lookup.unreflectGetter(gpuField);
        } catch (Throwable t) {
            throw new ExceptionInInitializerError(t);
        }
    }

    @Unique
    private GpuBuffer xeno$newTransientGpuBuffer(long vkBuffer, int usage, int size) {
        try {
            return (GpuBuffer) XENO$VK_TRANSIENT_BUFFER_CTOR.invoke(this, vkBuffer, usage, size, this.submitIndex);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    /**
     * @author ExodusCoder9
     * @reason allocateCpu
     */
    @Overwrite
    public ByteBuffer allocateCpu(long size, long alignment, long minSize, long step) {
        XenoTransientBlockAllocatorAccess alloc = (XenoTransientBlockAllocatorAccess) this.cpuBlockAllocator;
        alloc.xeno$allocateRaw(size, alignment, minSize, step);
        TransientBlockAllocator.Allocator.CpuBlock block = (TransientBlockAllocator.Allocator.CpuBlock) alloc.xeno$lastBlock();
        return MemoryUtil.memByteBuffer(block.address() + alloc.xeno$lastOffset(), (int) alloc.xeno$lastSize());
    }

    /**
     * @author ExodusCoder9
     * @reason allocateStaging
     */
    @Overwrite
    public GpuBufferSlice.MappedView allocateStaging(long size, long alignment, int usage, long minSize, long step) {
        XenoTransientBlockAllocatorAccess alloc = (XenoTransientBlockAllocatorAccess) this.stagingBlockAllocator;
        alloc.xeno$allocateRaw(size, alignment, minSize, step);
        XenoVulkanAllocAccess block = (XenoVulkanAllocAccess) alloc.xeno$lastBlock();
        long offset = alloc.xeno$lastOffset();
        long actualSize = alloc.xeno$lastSize();
        GpuBuffer buffer = this.xeno$newTransientGpuBuffer(block.xeno$vkBuffer(), usage, (int) block.xeno$size());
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
        XenoVulkanAllocAccess block = (XenoVulkanAllocAccess) alloc.xeno$lastBlock();
        long offset = alloc.xeno$lastOffset();
        long actualSize = alloc.xeno$lastSize();
        GpuBuffer buffer = this.xeno$newTransientGpuBuffer(block.xeno$vkBuffer(), usage, (int) block.xeno$size());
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
        Object pair = alloc.xeno$lastBlock();
        XenoVulkanAllocAccess gpu;
        XenoVulkanAllocAccess cpu;
        try {
            gpu = (XenoVulkanAllocAccess) XENO$PAIR_GPU_GETTER.invoke(pair);
            cpu = (XenoVulkanAllocAccess) XENO$PAIR_CPU_GETTER.invoke(pair);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
        long offset = alloc.xeno$lastOffset();
        long actualSize = alloc.xeno$lastSize();
        GpuBuffer buffer = this.xeno$newTransientGpuBuffer(gpu.xeno$vkBuffer(), usage, (int) gpu.xeno$size());
        ByteBuffer data = MemoryUtil.memByteBuffer(cpu.xeno$hostPtr() + offset, (int) actualSize);
        return new GpuBufferSlice.MappedView(new GpuBufferSlice(buffer, offset, actualSize), data, XENO$NO_OP);
    }
}
