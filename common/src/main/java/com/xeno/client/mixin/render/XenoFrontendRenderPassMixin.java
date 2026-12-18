package com.xeno.client.mixin.render;

import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import com.xeno.client.common.render.XenoChunkRenderer;
import org.objectweb.asm.Opcodes;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;

@Mixin(targets = "com.mojang.renderpearl.frontend.FrontendRenderPass")
public abstract class XenoFrontendRenderPassMixin {
    @Redirect(
        method = "validateDraw",
        at = @At(
            value = "FIELD",
            target = "Lcom/mojang/renderpearl/frontend/FrontendGpuDevice;strictValidation:Z",
            opcode = Opcodes.GETFIELD
        ),
        remap = false,
        require = 0
    )
    private boolean xeno$bypassStrictValidationForTerrain(FrontendGpuDevice device) {
        return !XenoChunkRenderer.isRendering() && device.strictValidation;
    }

    @Unique
    private static final HashMap<String, Object> XENO$DUMMY_UNIFORMS = new HashMap<>(0);

    @Unique
    private static final int XENO$INITIAL_CAPACITY = 16;

    @Unique
    private static final int XENO$POOL_LIMIT = 16;

    @Unique
    private static final int XENO$TVS_CACHE_SIZE = 256;

    @Unique
    private static final int XENO$TVS_CACHE_MASK = XENO$TVS_CACHE_SIZE - 1;

    @Unique
    private static final ThreadLocal<TextureViewAndSampler[]> XENO$TVS_CACHE =
            ThreadLocal.withInitial(() -> new TextureViewAndSampler[XENO$TVS_CACHE_SIZE]);

    @Unique
    private static final ThreadLocal<Xeno$UniformPool> XENO$POOL = ThreadLocal.withInitial(Xeno$UniformPool::new);

    @Shadow
    @Final
    private RenderPassBackend backend;

    @Shadow
    private FrontendRenderPipeline boundPipeline;

    @Shadow
    private boolean constantsPushed;

    @Shadow
    public abstract RenderPassLayout.Subpass activeSubpass();

    @Shadow
    private void setUniform(String name, Object value) {}

    @Unique
    private String[] xeno$uniformKeys;

    @Unique
    private Object[] xeno$uniformValues;

    @Unique
    private int xeno$uniformCount;

    @Redirect(
            method = "<init>",
            at = @At(value = "NEW", target = "()Ljava/util/HashMap;")
    )
    private HashMap<String, Object> xeno$skipUniformHashMapAlloc() {
        xeno$borrowArrays();
        return XENO$DUMMY_UNIFORMS;
    }

    @Redirect(
            method = "setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;)V",
            at = @At(
                    value = "NEW",
                    target = "(Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;)Lcom/mojang/renderpearl/util/TextureViewAndSampler;"
            )
    )
    private TextureViewAndSampler xeno$cacheTextureViewAndSampler(GpuTextureView view, GpuSampler sampler) {
        TextureViewAndSampler[] cache = XENO$TVS_CACHE.get();
        int idx = ((System.identityHashCode(view) * 31) ^ System.identityHashCode(sampler)) & XENO$TVS_CACHE_MASK;
        TextureViewAndSampler cached = cache[idx];
        if (cached != null && cached.view() == view && cached.sampler() == sampler) {
            return cached;
        }
        TextureViewAndSampler created = new TextureViewAndSampler(view, sampler);
        cache[idx] = created;
        return created;
    }

    @Redirect(
            method = "setUniform(Ljava/lang/String;Ljava/lang/Object;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/HashMap;remove(Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private Object xeno$removeUniformFlat(HashMap<String, Object> map, Object key) {
        String name = (String) key;
        String[] keys = this.xeno$uniformKeys;
        if (keys == null) {
            return null;
        }
        int count = this.xeno$uniformCount;
        for (int i = 0; i < count; i++) {
            String k = keys[i];
            if (Objects.equals(k, name) || k.equals(name)) {
                Object prev = this.xeno$uniformValues[i];
                int last = count - 1;
                if (i != last) {
                    keys[i] = keys[last];
                    this.xeno$uniformValues[i] = this.xeno$uniformValues[last];
                }
                keys[last] = null;
                this.xeno$uniformValues[last] = null;
                this.xeno$uniformCount = last;
                return prev;
            }
        }
        return null;
    }

    @Redirect(
            method = "setUniform(Ljava/lang/String;Ljava/lang/Object;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/HashMap;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private Object xeno$putUniformFlat(HashMap<String, Object> map, Object key, Object value) {
        String name = (String) key;
        if (this.xeno$uniformKeys == null) {
            xeno$borrowArrays();
        }
        String[] keys = this.xeno$uniformKeys;
        Object[] values = this.xeno$uniformValues;
        int count = this.xeno$uniformCount;
        for (int i = 0; i < count; i++) {
            String k = keys[i];
            if (Objects.equals(k, name) || k.equals(name)) {
                Object prev = values[i];
                values[i] = value;
                return prev;
            }
        }
        if (count == keys.length) {
            int newCap = keys.length << 1;
            keys = Arrays.copyOf(keys, newCap);
            values = Arrays.copyOf(values, newCap);
            this.xeno$uniformKeys = keys;
            this.xeno$uniformValues = values;
        }
        keys[count] = name;
        values[count] = value;
        this.xeno$uniformCount = count + 1;
        return null;
    }

    @Redirect(
            method = "validateDraw",
            at = @At(value = "INVOKE", target = "Ljava/util/HashMap;get(Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private Object xeno$getUniformFlat(HashMap<String, Object> map, Object key) {
        String name = (String) key;
        String[] keys = this.xeno$uniformKeys;
        if (keys == null) {
            return null;
        }
        int count = this.xeno$uniformCount;
        for (int i = 0; i < count; i++) {
            String k = keys[i];
            if (Objects.equals(k, name) || k.equals(name)) {
                return this.xeno$uniformValues[i];
            }
        }
        return null;
    }

    /**
     * @author Xeno
     * @reason setPipeline
     */
    @Overwrite
    public void setPipeline(CompiledRenderPipeline pipeline) {
        if (!(pipeline instanceof FrontendRenderPipeline frontendPipeline)) {
            throw new IllegalArgumentException("Pipeline must be instance of FrontendCompiledRenderPipeline");
        }
        RenderPassLayout.Subpass pipelineSubpass = frontendPipeline.subpass();
        RenderPassLayout.Subpass active = this.activeSubpass();
        if (!pipelineSubpass.equals(active)) {
            if (pipelineSubpass.index() != active.index()) {
                throw new IllegalStateException(
                        "Pipeline was compiled for Subpass index " + pipelineSubpass.index() + " but active Subpass index is " + active.index()
                );
            }
            throw new IllegalArgumentException(
                    String.format(
                            Locale.ROOT,
                            "Pipeline was compiled for Subpass '%s' from RenderPassLayout '%s' which is not compatible with active Subpass '%s' from RenderPassLayout %s'",
                            pipelineSubpass.name(),
                            pipelineSubpass.renderPassLayout().name(),
                            active.name(),
                            active.renderPassLayout().name()
                    )
            );
        }
        this.boundPipeline = frontendPipeline;
        this.backend.setPipeline(frontendPipeline.backendRenderPipeline());
        String[] keys = this.xeno$uniformKeys;
        if (keys != null) {
            Object[] values = this.xeno$uniformValues;
            int count = this.xeno$uniformCount;
            for (int i = 0; i < count; i++) {
                this.setUniform(keys[i], values[i]);
            }
        }
        this.constantsPushed = false;
    }

    @Redirect(
            method = "close",
            at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V")
    )
    private void xeno$onFinishAndRecycleUniformArrays(Runnable onFinish) {
        onFinish.run();
        if (this.xeno$uniformKeys != null) {
            int count = this.xeno$uniformCount;
            if (count > 0) {
                Arrays.fill(this.xeno$uniformKeys, 0, count, null);
                Arrays.fill(this.xeno$uniformValues, 0, count, null);
                this.xeno$uniformCount = 0;
            }
            XENO$POOL.get().release(this.xeno$uniformKeys, this.xeno$uniformValues);
            this.xeno$uniformKeys = null;
            this.xeno$uniformValues = null;
        }
    }

    @Unique
    private void xeno$borrowArrays() {
        Xeno$UniformPool pool = XENO$POOL.get();
        if (pool.size > 0) {
            int idx = --pool.size;
            this.xeno$uniformKeys = pool.keys[idx];
            this.xeno$uniformValues = pool.values[idx];
            pool.keys[idx] = null;
            pool.values[idx] = null;
        } else {
            this.xeno$uniformKeys = new String[XENO$INITIAL_CAPACITY];
            this.xeno$uniformValues = new Object[XENO$INITIAL_CAPACITY];
        }
        this.xeno$uniformCount = 0;
    }

    @Unique
    private static final class Xeno$UniformPool {
        final String[][] keys = new String[XENO$POOL_LIMIT][];
        final Object[][] values = new Object[XENO$POOL_LIMIT][];
        int size;

        void release(String[] k, Object[] v) {
            if (this.size < XENO$POOL_LIMIT) {
                this.keys[this.size] = k;
                this.values[this.size] = v;
                this.size++;
            }
        }
    }
}
