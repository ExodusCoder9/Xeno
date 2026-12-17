package com.xeno.client.mixin.render;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Struct;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.LongBuffer;

@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanRenderPass")
public abstract class XenoVulkanRenderPassMixin {

    @Unique
    private static final int XENO$MAX_CACHED_UNIFORMS = 16;

    @Unique
    private static final ThreadLocal<Xeno$PushDescriptorScratch> XENO$SCRATCH =
            ThreadLocal.withInitial(Xeno$PushDescriptorScratch::new);

    @Redirect(
            method = "pushDescriptors",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryStack;longs(J)Ljava/nio/LongBuffer;")
    )
    private LongBuffer xeno$reuseDescriptorSetLongBuffer(MemoryStack stack, long descriptorSet) {
        LongBuffer buf = XENO$SCRATCH.get().bindSetLong;
        buf.put(0, descriptorSet);
        return buf;
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryStack;callocLong(I)Ljava/nio/LongBuffer;")
    )
    private LongBuffer xeno$reuseTexelViewLongBuffer(MemoryStack stack, int size) {
        if (size == 1) {
            return XENO$SCRATCH.get().nextTexelViewLong();
        }
        return stack.callocLong(size);
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/lwjgl/vulkan/VkWriteDescriptorSet;calloc(ILorg/lwjgl/system/MemoryStack;)Lorg/lwjgl/vulkan/VkWriteDescriptorSet$Buffer;"
            )
    )
    private VkWriteDescriptorSet.Buffer xeno$reuseWriteDescriptorBuffer(int capacity, MemoryStack stack) {
        if (capacity > 0 && capacity <= XENO$MAX_CACHED_UNIFORMS) {
            return XENO$SCRATCH.get().borrowWriteBuffer(capacity);
        }
        return VkWriteDescriptorSet.calloc(capacity, stack);
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/lwjgl/vulkan/VkWriteDescriptorSet$Buffer;get()Lorg/lwjgl/system/Struct;"
            )
    )
    private Struct xeno$reuseWriteDescriptorElement(VkWriteDescriptorSet.Buffer buffer) {
        Xeno$PushDescriptorScratch scratch = XENO$SCRATCH.get();
        int cap = buffer.capacity();
        if (cap > 0 && cap <= XENO$MAX_CACHED_UNIFORMS && scratch.writeBuffers[cap] == buffer) {
            int pos = buffer.position();
            buffer.position(pos + 1);
            return scratch.writeElements[cap][pos];
        }
        return buffer.get();
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/lwjgl/vulkan/VkDescriptorBufferInfo;calloc(ILorg/lwjgl/system/MemoryStack;)Lorg/lwjgl/vulkan/VkDescriptorBufferInfo$Buffer;"
            )
    )
    private VkDescriptorBufferInfo.Buffer xeno$reuseBufferInfo(int capacity, MemoryStack stack) {
        if (capacity == 1) {
            return XENO$SCRATCH.get().nextBufferInfo();
        }
        return VkDescriptorBufferInfo.calloc(capacity, stack);
    }

    @Redirect(
            method = "pushDescriptors",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/lwjgl/vulkan/VkDescriptorImageInfo;calloc(ILorg/lwjgl/system/MemoryStack;)Lorg/lwjgl/vulkan/VkDescriptorImageInfo$Buffer;"
            )
    )
    private VkDescriptorImageInfo.Buffer xeno$reuseImageInfo(int capacity, MemoryStack stack) {
        if (capacity == 1) {
            return XENO$SCRATCH.get().nextImageInfo();
        }
        return VkDescriptorImageInfo.calloc(capacity, stack);
    }

    @Unique
    private static final class Xeno$PushDescriptorScratch {
        final LongBuffer bindSetLong = MemoryUtil.memAllocLong(1);
        final LongBuffer[] texelViewLongs = new LongBuffer[XENO$MAX_CACHED_UNIFORMS];
        final VkWriteDescriptorSet.Buffer[] writeBuffers = new VkWriteDescriptorSet.Buffer[XENO$MAX_CACHED_UNIFORMS + 1];
        final VkWriteDescriptorSet[][] writeElements = new VkWriteDescriptorSet[XENO$MAX_CACHED_UNIFORMS + 1][];
        final VkDescriptorBufferInfo.Buffer[] bufferInfos = new VkDescriptorBufferInfo.Buffer[XENO$MAX_CACHED_UNIFORMS];
        final VkDescriptorImageInfo.Buffer[] imageInfos = new VkDescriptorImageInfo.Buffer[XENO$MAX_CACHED_UNIFORMS];
        int texelViewCursor;
        int bufferInfoCursor;
        int imageInfoCursor;

        VkWriteDescriptorSet.Buffer borrowWriteBuffer(int capacity) {
            this.texelViewCursor = 0;
            this.bufferInfoCursor = 0;
            this.imageInfoCursor = 0;
            VkWriteDescriptorSet.Buffer buf = this.writeBuffers[capacity];
            if (buf == null) {
                buf = VkWriteDescriptorSet.calloc(capacity);
                this.writeBuffers[capacity] = buf;
                VkWriteDescriptorSet[] elems = new VkWriteDescriptorSet[capacity];
                long base = buf.address();
                for (int i = 0; i < capacity; i++) {
                    elems[i] = VkWriteDescriptorSet.create(base + (long) i * VkWriteDescriptorSet.SIZEOF);
                }
                this.writeElements[capacity] = elems;
            } else {
                MemoryUtil.memSet(buf.address(), 0, (long) capacity * VkWriteDescriptorSet.SIZEOF);
                buf.clear();
            }
            return buf;
        }

        LongBuffer nextTexelViewLong() {
            int idx = this.texelViewCursor++;
            if (idx >= this.texelViewLongs.length) {
                LongBuffer fallback = MemoryUtil.memAllocLong(1);
                fallback.put(0, 0L);
                return fallback;
            }
            LongBuffer buf = this.texelViewLongs[idx];
            if (buf == null) {
                buf = MemoryUtil.memAllocLong(1);
                this.texelViewLongs[idx] = buf;
            }
            buf.put(0, 0L);
            return buf;
        }

        VkDescriptorBufferInfo.Buffer nextBufferInfo() {
            int idx = this.bufferInfoCursor++;
            if (idx >= this.bufferInfos.length) {
                return VkDescriptorBufferInfo.calloc(1);
            }
            VkDescriptorBufferInfo.Buffer info = this.bufferInfos[idx];
            if (info == null) {
                info = VkDescriptorBufferInfo.calloc(1);
                this.bufferInfos[idx] = info;
            } else {
                MemoryUtil.memSet(info.address(), 0, VkDescriptorBufferInfo.SIZEOF);
                info.clear();
            }
            return info;
        }

        VkDescriptorImageInfo.Buffer nextImageInfo() {
            int idx = this.imageInfoCursor++;
            if (idx >= this.imageInfos.length) {
                return VkDescriptorImageInfo.calloc(1);
            }
            VkDescriptorImageInfo.Buffer info = this.imageInfos[idx];
            if (info == null) {
                info = VkDescriptorImageInfo.calloc(1);
                this.imageInfos[idx] = info;
            } else {
                MemoryUtil.memSet(info.address(), 0, VkDescriptorImageInfo.SIZEOF);
                info.clear();
            }
            return info;
        }
    }
}
