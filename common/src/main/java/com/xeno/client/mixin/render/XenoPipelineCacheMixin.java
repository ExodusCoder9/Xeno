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

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PipelineCache.class)
public abstract class XenoPipelineCacheMixin {
    @Unique
    private final Reference2ObjectOpenHashMap<RenderPipeline, Object2ObjectOpenHashMap<RenderPassLayout.Subpass, CompiledRenderPipeline>> xeno$fastCache =
            new Reference2ObjectOpenHashMap<>(64);

    @Shadow
    public abstract CompiledRenderPipeline get(PipelineCache.Key key);

    /**
     * @author ExodusCoder9
     * @reason get
     */
    @Overwrite
    public CompiledRenderPipeline get(RenderPipeline pipeline, RenderPassLayout.Subpass subpass) {
        Object2ObjectOpenHashMap<RenderPassLayout.Subpass, CompiledRenderPipeline> subMap = this.xeno$fastCache.get(pipeline);
        if (subMap != null) {
            CompiledRenderPipeline hit = subMap.get(subpass);
            if (hit != null) {
                return hit;
            }
        }
        CompiledRenderPipeline compiled = this.get(new PipelineCache.Key(pipeline, subpass));
        if (compiled != null) {
            if (subMap == null) {
                subMap = new Object2ObjectOpenHashMap<>(4);
                this.xeno$fastCache.put(pipeline, subMap);
            }
            subMap.put(subpass, compiled);
        }
        return compiled;
    }

    @Inject(method = "insert", at = @At("TAIL"))
    private void xeno$onInsert(PipelineCache.Key pipeline, CompiledRenderPipeline compiled, CallbackInfo ci) {
        if (compiled == null) {
            return;
        }
        Object2ObjectOpenHashMap<RenderPassLayout.Subpass, CompiledRenderPipeline> subMap = this.xeno$fastCache.get(pipeline.pipeline());
        if (subMap == null) {
            subMap = new Object2ObjectOpenHashMap<>(4);
            this.xeno$fastCache.put(pipeline.pipeline(), subMap);
        }
        subMap.put(pipeline.subpass(), compiled);
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void xeno$onClear(CallbackInfo ci) {
        this.xeno$fastCache.clear();
    }
}
