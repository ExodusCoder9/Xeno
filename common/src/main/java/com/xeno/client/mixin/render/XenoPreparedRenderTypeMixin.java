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
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.xeno.client.common.render.XenoPreparedRenderTypeExtension;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

@Mixin(PreparedRenderType.class)
public abstract class XenoPreparedRenderTypeMixin implements XenoPreparedRenderTypeExtension {
    @Unique
    private static final ConcurrentHashMap<String, Supplier<String>> XENO_DEBUG_SUPPLIERS = new ConcurrentHashMap<>();

    @Shadow @Mutable @Final private String name;
    @Shadow @Mutable @Final private Function<OitStage, RenderPipeline> pipelineProvider;
    @Shadow @Mutable @Final private GpuBufferSlice dynamicTransforms;
    @Shadow @Mutable @Final private List<PreparedRenderType.Texture> textures;

    @Unique
    private Supplier<String> xeno$debugSupplier;

    @Override
    public void xeno$set(
            String name,
            Function<OitStage, RenderPipeline> pipelineProvider,
            GpuBufferSlice dynamicTransforms,
            List<PreparedRenderType.Texture> textures
    ) {
        this.name = name;
        this.pipelineProvider = pipelineProvider;
        this.dynamicTransforms = dynamicTransforms;
        this.textures = textures;
        this.xeno$debugSupplier = null;
    }

    @Override
    public void xeno$clearRefs() {
        this.name = null;
        this.pipelineProvider = null;
        this.dynamicTransforms = null;
        this.textures = null;
        this.xeno$debugSupplier = null;
    }

    @Unique
    private Supplier<String> xeno$getDebugSupplier() {
        Supplier<String> sup = this.xeno$debugSupplier;
        if (sup == null) {
            String n = this.name;
            sup = XENO_DEBUG_SUPPLIERS.get(n);
            if (sup == null) {
                sup = () -> n;
                XENO_DEBUG_SUPPLIERS.putIfAbsent(n, sup);
            }
            this.xeno$debugSupplier = sup;
        }
        return sup;
    }

    /**
     * @author ExodusCoder9
     * @reason draw
     */
    @Overwrite
    private void draw(
            StagedVertexBuffer.ExecuteInfo executeInfo,
            RenderPass renderPass,
            RenderPipeline pipeline
    ) {
        renderPass.pushDebugGroup(this.xeno$getDebugSupplier());
        var indexBuffer = executeInfo.indexBuffer();
        renderPass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, renderPass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(renderPass);
        renderPass.setUniform("DynamicTransforms", this.dynamicTransforms);
        renderPass.setVertexBuffer(0, executeInfo.vertexBuffer().slice());
        List<PreparedRenderType.Texture> texList = this.textures;
        for (int i = 0, len = texList.size(); i < len; i++) {
            PreparedRenderType.Texture tex = texList.get(i);
            renderPass.setUniform(tex.name(), tex.textureView(), tex.sampler());
        }
        renderPass.setIndexBuffer(indexBuffer, executeInfo.indexType());
        renderPass.drawIndexed(executeInfo.indexCount(), 1, executeInfo.firstIndex(), executeInfo.baseVertex(), 0);
        renderPass.popDebugGroup();
    }
}
