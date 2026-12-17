package com.xeno.client.mixin.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.xeno.client.common.memory.MemoryAccess;
import net.minecraft.client.renderer.DynamicGpuData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

@Mixin(DynamicGpuData.class)
public abstract class XenoDynamicGpuDataMixin {
    @Shadow @Final private static Vector4fc WHITE;
    @Shadow @Final private static Vector3fc NO_OFFSET;
    @Shadow @Final private static Matrix4fc IDENTITY_TEXTURE_TRANSFORM;
    @Shadow @Final public static int TRANSFORM_UBO_SIZE;
    @Shadow @Final public static int TERRAIN_TRANSFORM_UBO_SIZE;

    @Unique
    private @Nullable GpuBufferSlice xeno$lastTransformSlice;
    @Unique
    private final Matrix4f xeno$lastModelView = new Matrix4f();
    @Unique
    private final Matrix4f xeno$lastTexMatrix = new Matrix4f();
    @Unique
    private final Vector4f xeno$lastColor = new Vector4f();
    @Unique
    private final Vector3f xeno$lastOffset = new Vector3f();

    @Unique
    private @Nullable GpuBufferSlice xeno$lastTerrainSlice;
    @Unique
    private final Matrix4f xeno$lastTerrainMat = new Matrix4f();
    @Unique
    private int xeno$lastAtlasW;
    @Unique
    private int xeno$lastAtlasH;

    @Inject(method = "reset", at = @At("HEAD"))
    private void xeno$resetLastSlices(CallbackInfo ci) {
        this.xeno$lastTransformSlice = null;
        this.xeno$lastTerrainSlice = null;
    }

    @Unique
    private GpuBufferSlice xeno$writeTransformDirect(
            Matrix4fc modelView,
            Vector4fc color,
            Vector3fc offset,
            Matrix4fc texMat
    ) {
        if (this.xeno$lastTransformSlice != null
                && this.xeno$lastModelView.equals(modelView)
                && this.xeno$lastColor.equals(color)
                && this.xeno$lastOffset.equals(offset)
                && this.xeno$lastTexMatrix.equals(texMat)) {
            return this.xeno$lastTransformSlice;
        }
        int align = Math.max(16, RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment());
        GpuBufferSlice.MappedView view = RenderSystem.getDevice().createCommandEncoder().transientMemory()
                .allocateGpuMapped(TRANSFORM_UBO_SIZE, align, GpuBuffer.USAGE_UNIFORM);
        ByteBuffer buf = view.data();
        long addr = MemoryAccess.getAddress(buf) + buf.position();
        MemoryAccess.writeMat4f(addr, modelView);
        MemoryAccess.writeMat4f(addr + 64L, texMat);
        MemoryAccess.putLong(addr + 128L, MemoryAccess.packFloats(color.x(), color.y()));
        MemoryAccess.putLong(addr + 136L, MemoryAccess.packFloats(color.z(), color.w()));
        MemoryAccess.putLong(addr + 144L, MemoryAccess.packFloats(offset.x(), offset.y()));
        MemoryAccess.putInt(addr + 152L, Float.floatToRawIntBits(offset.z()));
        GpuBufferSlice slice = view.slice();
        this.xeno$lastModelView.set(modelView);
        this.xeno$lastTexMatrix.set(texMat);
        this.xeno$lastColor.set(color);
        this.xeno$lastOffset.set(offset);
        this.xeno$lastTransformSlice = slice;
        return slice;
    }

    /**
     * @author ExodusCoder9
     * @reason writeTransform
     */
    @Overwrite
    public GpuBufferSlice writeTransform(Matrix4f modelView) {
        return this.xeno$writeTransformDirect(modelView, WHITE, NO_OFFSET, IDENTITY_TEXTURE_TRANSFORM);
    }

    /**
     * @author ExodusCoder9
     * @reason writeTransform
     */
    @Overwrite
    public GpuBufferSlice writeTransform(Matrix4f modelView, Vector4f color) {
        return this.xeno$writeTransformDirect(modelView, color, NO_OFFSET, IDENTITY_TEXTURE_TRANSFORM);
    }

    /**
     * @author ExodusCoder9
     * @reason writeTransform
     */
    @Overwrite
    public GpuBufferSlice writeTransform(Matrix4f modelView, Matrix4f texMat) {
        return this.xeno$writeTransformDirect(modelView, WHITE, NO_OFFSET, texMat);
    }

    /**
     * @author ExodusCoder9
     * @reason writeTransform
     */
    @Overwrite
    public GpuBufferSlice writeTransform(Matrix4f modelView, Vector4f color, Vector3f offset, Matrix4f texMat) {
        return this.xeno$writeTransformDirect(modelView, color, offset, texMat);
    }

    /**
     * @author ExodusCoder9
     * @reason writeTerrainTransform
     */
    @Overwrite
    public GpuBufferSlice writeTerrainTransform(Matrix4fc modelView, int atlasW, int atlasH) {
        if (this.xeno$lastTerrainSlice != null
                && this.xeno$lastAtlasW == atlasW
                && this.xeno$lastAtlasH == atlasH
                && this.xeno$lastTerrainMat.equals(modelView)) {
            return this.xeno$lastTerrainSlice;
        }
        int align = Math.max(16, RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment());
        GpuBufferSlice.MappedView view = RenderSystem.getDevice().createCommandEncoder().transientMemory()
                .allocateGpuMapped(TERRAIN_TRANSFORM_UBO_SIZE, align, GpuBuffer.USAGE_UNIFORM);
        ByteBuffer buf = view.data();
        long addr = MemoryAccess.getAddress(buf) + buf.position();
        MemoryAccess.writeMat4f(addr, modelView);
        MemoryAccess.putLong(addr + 64L, MemoryAccess.packInts(atlasW, atlasH));
        GpuBufferSlice slice = view.slice();
        this.xeno$lastTerrainMat.set(modelView);
        this.xeno$lastAtlasW = atlasW;
        this.xeno$lastAtlasH = atlasH;
        this.xeno$lastTerrainSlice = slice;
        return slice;
    }
}
