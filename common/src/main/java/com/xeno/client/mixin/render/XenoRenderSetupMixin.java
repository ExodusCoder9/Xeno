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

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.SamplerCache;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.render.XenoRenderSetupAccess;
import com.xeno.client.common.render.XenoTextureBindingAccess;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;

@Mixin(RenderSetup.class)
public abstract class XenoRenderSetupMixin implements XenoRenderSetupAccess {
    @Shadow @Final Function<OitStage, RenderPipeline> pipelineProvider;
    @Shadow @Final Map<String, ?> textures;
    @Shadow @Final boolean useLightmap;
    @Shadow @Final boolean useOverlay;

    @Unique private boolean xeno$initialized;
    @Unique private boolean xeno$empty;
    @Unique private int xeno$overlaySlot = -1;
    @Unique private int xeno$lightmapSlot = -1;
    @Unique private int xeno$customStartSlot;
    @Unique private String @Nullable [] xeno$customNames;
    @Unique private Identifier @Nullable [] xeno$customLocations;
    @Unique private Supplier<GpuSampler> @Nullable [] xeno$customSamplers;
    @Unique private PreparedRenderType.Texture @Nullable [] xeno$slots;
    @Unique private @Nullable GpuTextureView @Nullable [] xeno$lastViews;
    @Unique private @Nullable GpuSampler @Nullable [] xeno$lastSamplers;
    @Unique private @Nullable List<PreparedRenderType.Texture> xeno$cachedList;

    @Override
    public Function<OitStage, RenderPipeline> xeno$getPipelineProvider() {
        return this.pipelineProvider;
    }

    @SuppressWarnings("unchecked")
    @Unique
    private void xeno$initCache() {
        this.xeno$initialized = true;
        int customCount = this.textures.size();
        if (customCount == 0 && !this.useOverlay && !this.useLightmap) {
            this.xeno$empty = true;
            this.xeno$cachedList = List.of();
            return;
        }
        int idx = 0;
        if (this.useOverlay) {
            this.xeno$overlaySlot = idx++;
        }
        if (this.useLightmap) {
            this.xeno$lightmapSlot = idx++;
        }
        this.xeno$customStartSlot = idx;
        int total = idx + customCount;
        this.xeno$slots = new PreparedRenderType.Texture[total];
        this.xeno$lastViews = new GpuTextureView[total];
        this.xeno$lastSamplers = new GpuSampler[total];
        if (customCount > 0) {
            String[] names = new String[customCount];
            Identifier[] locs = new Identifier[customCount];
            Supplier<GpuSampler>[] suppliers = (Supplier<GpuSampler>[]) new Supplier<?>[customCount];
            int c = 0;
            for (Map.Entry<String, ?> entry : this.textures.entrySet()) {
                XenoTextureBindingAccess binding = (XenoTextureBindingAccess) entry.getValue();
                names[c] = entry.getKey();
                locs[c] = binding.xeno$location();
                suppliers[c] = binding.xeno$sampler();
                c++;
            }
            this.xeno$customNames = names;
            this.xeno$customLocations = locs;
            this.xeno$customSamplers = suppliers;
        }
        this.xeno$cachedList = Collections.unmodifiableList(Arrays.asList(this.xeno$slots));
    }

    /**
     * @author ExodusCoder9
     * @reason prepareTextures
     */
    @Overwrite
    public List<PreparedRenderType.Texture> prepareTextures(
            TextureManager textureManager,
            SamplerCache samplerCache,
            GpuTextureView overlayView,
            GpuTextureView lightmapView
    ) {
        if (!this.xeno$initialized) {
            this.xeno$initCache();
        }
        if (this.xeno$empty) {
            return List.of();
        }
        PreparedRenderType.Texture[] slots = this.xeno$slots;
        GpuTextureView[] lastViews = this.xeno$lastViews;
        GpuSampler[] lastSamplers = this.xeno$lastSamplers;
        GpuSampler linearClamp = (this.useOverlay || this.useLightmap)
                ? samplerCache.getClampToEdge(FilterMode.LINEAR)
                : null;

        if (this.useOverlay) {
            int s = this.xeno$overlaySlot;
            if (Objects.requireNonNull(lastViews)[s] != overlayView || Objects.requireNonNull(lastSamplers)[s] != linearClamp) {
                lastViews[s] = overlayView;
                Objects.requireNonNull(lastSamplers)[s] = linearClamp;
                Objects.requireNonNull(slots)[s] = new PreparedRenderType.Texture("Sampler1", overlayView, linearClamp);
            }
        }
        if (this.useLightmap) {
            int s = this.xeno$lightmapSlot;
            if (Objects.requireNonNull(lastViews)[s] != lightmapView || Objects.requireNonNull(lastSamplers)[s] != linearClamp) {
                lastViews[s] = lightmapView;
                Objects.requireNonNull(lastSamplers)[s] = linearClamp;
                Objects.requireNonNull(slots)[s] = new PreparedRenderType.Texture("Sampler2", lightmapView, linearClamp);
            }
        }
        String[] names = this.xeno$customNames;
        if (names != null) {
            Identifier[] locs = this.xeno$customLocations;
            Supplier<GpuSampler>[] suppliers = this.xeno$customSamplers;
            int base = this.xeno$customStartSlot;
            for (int i = 0, len = names.length; i < len; i++) {
                TextureHandle handle = textureManager.getTexture(Objects.requireNonNull(locs)[i]);
                GpuTextureView tv = handle.textureView();
                GpuSampler sampler = Objects.requireNonNull(suppliers)[i].get();
                if (sampler == null) {
                    sampler = handle.sampler();
                }
                int slot = base + i;
                if (Objects.requireNonNull(lastViews)[slot] != tv || (lastSamplers != null ? lastSamplers[slot] : null) != sampler) {
                    lastViews[slot] = tv;
                    Objects.requireNonNull(lastSamplers)[slot] = sampler;
                    Objects.requireNonNull(slots)[slot] = new PreparedRenderType.Texture(names[i], tv, sampler);
                }
            }
        }
        return this.xeno$cachedList;
    }
}
