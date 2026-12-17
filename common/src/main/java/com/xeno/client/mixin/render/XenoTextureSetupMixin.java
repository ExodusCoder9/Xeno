package com.xeno.client.mixin.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TextureSetup.class)
public abstract class XenoTextureSetupMixin {
    @Unique
    private static final int XENO_CACHE_SIZE = 64;
    @Unique
    private static final TextureSetup[] XENO_CACHE = new TextureSetup[XENO_CACHE_SIZE];

    @Unique
    private static TextureSetup xeno$cachedOrCreate(
            @Nullable GpuTextureView t0,
            @Nullable GpuTextureView t1,
            @Nullable GpuTextureView t2,
            @Nullable GpuSampler s0,
            @Nullable GpuSampler s1,
            @Nullable GpuSampler s2
    ) {
        int h = System.identityHashCode(t0) * 31 + System.identityHashCode(s0);
        h = h * 31 + System.identityHashCode(t1);
        h = h * 31 + System.identityHashCode(t2);
        h = h * 31 + System.identityHashCode(s2);
        int idx = (h ^ (h >>> 16)) & (XENO_CACHE_SIZE - 1);
        TextureSetup cached = XENO_CACHE[idx];
        if (cached != null
                && cached.texure0() == t0
                && cached.texure1() == t1
                && cached.texure2() == t2
                && cached.sampler0() == s0
                && cached.sampler1() == s1
                && cached.sampler2() == s2) {
            return cached;
        }
        TextureSetup created = new TextureSetup(t0, t1, t2, s0, s1, s2);
        XENO_CACHE[idx] = created;
        return created;
    }

    /**
     * @author ExodusCoder9
     * @reason singleTexture
     */
    @Overwrite
    public static TextureSetup singleTexture(GpuTextureView texture, GpuSampler sampler) {
        return xeno$cachedOrCreate(texture, null, null, sampler, null, null);
    }

    /**
     * @author ExodusCoder9
     * @reason singleTextureWithLightmap
     */
    @Overwrite
    public static TextureSetup singleTextureWithLightmap(GpuTextureView texture, GpuSampler sampler) {
        GpuTextureView lightmap = Minecraft.getInstance().gameRenderer.lightmap();
        GpuSampler lightmapSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        return xeno$cachedOrCreate(texture, null, lightmap, sampler, null, lightmapSampler);
    }

    /**
     * @author ExodusCoder9
     * @reason doubleTexture
     */
    @Overwrite
    public static TextureSetup doubleTexture(
            GpuTextureView texture0,
            GpuSampler sampler0,
            GpuTextureView texture1,
            GpuSampler sampler1
    ) {
        return xeno$cachedOrCreate(texture0, texture1, null, sampler0, sampler1, null);
    }
}
