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

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.xeno.client.common.render.XenoRenderFramePool;
import com.xeno.client.common.render.XenoRenderSetupAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

@Mixin(RenderType.class)
public abstract class XenoRenderTypeMixin {
    @Shadow @Final private RenderSetup state;
    @Shadow @Final protected String name;

    @Shadow
    protected abstract GpuBufferSlice writeDynamicTransforms(Matrix4f modelView);

    @Unique
    private final Matrix4f xeno$scratchModelView = new Matrix4f();

    /**
     * @author ExodusCoder9
     * @reason prepare
     */
    @Overwrite
    public PreparedRenderType prepare() {
        Minecraft mc = Minecraft.getInstance();
        List<PreparedRenderType.Texture> textures = this.state.prepareTextures(
                mc.getTextureManager(),
                RenderSystem.getSamplerCache(),
                mc.gameRenderer.overlayTexture().getTextureView(),
                mc.gameRenderer.lightmap()
        );
        this.xeno$scratchModelView.set(RenderSystem.getModelViewStack());
        GpuBufferSlice dynamicTransforms = this.writeDynamicTransforms(this.xeno$scratchModelView);
        var pipelineProvider = ((XenoRenderSetupAccess) (Object) this.state).xeno$getPipelineProvider();
        XenoRenderFramePool pool = XenoRenderFramePool.get();
        PreparedRenderType pooled = pool.pollPreparedRenderType(
                this.name,
                pipelineProvider,
                dynamicTransforms,
                textures
        );
        if (pooled != null) {
            return pooled;
        }
        PreparedRenderType created = XenoPreparedRenderTypeAccessor.xeno$create(
                this.name,
                pipelineProvider,
                dynamicTransforms,
                textures
        );
        pool.registerPreparedRenderType(created);
        return created;
    }
}
