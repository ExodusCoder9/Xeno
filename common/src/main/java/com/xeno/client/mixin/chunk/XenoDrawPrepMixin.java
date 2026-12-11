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

package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.chunk.XenoDrawPrepState;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureManager;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
public abstract class XenoDrawPrepMixin {
    @Shadow
    @Final
    public ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

    @Shadow
    private @Nullable SectionRenderDispatcher sectionRenderDispatcher;

    @Shadow
    @Final
    private OptionsRenderState optionsRenderState;

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Shadow
    @Final
    private TextureManager textureManager;

    @Unique
    private final XenoDrawPrepState xeno$drawPrep = new XenoDrawPrepState();

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"), cancellable = true)
    private void xeno$prepareChunkRendersDirectFast(
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder,
        CallbackInfoReturnable<ChunkSectionsToRender> cir
    ) {
        this.xeno$prepareChunkRendersFast(modelViewMatrix, respectTranslucentOrder, cir);
    }

    @Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"), cancellable = true)
    private void xeno$prepareChunkRendersIndirectFast(
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder,
        CallbackInfoReturnable<ChunkSectionsToRender> cir
    ) {
        this.xeno$prepareChunkRendersFast(modelViewMatrix, respectTranslucentOrder, cir);
    }

    @Unique
    private void xeno$prepareChunkRendersFast(
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder,
        CallbackInfoReturnable<ChunkSectionsToRender> cir
    ) {
        ChunkSectionsToRender result = this.xeno$drawPrep.prepareChunkRenders(
            this.visibleSections,
            this.sectionRenderDispatcher,
            this.optionsRenderState,
            this.levelRenderState,
            this.textureManager,
            modelViewMatrix,
            respectTranslucentOrder
        );
        if (result != null) {
            cir.setReturnValue(result);
        }
    }

    @Inject(method = "endFrame", at = @At("TAIL"))
    private void xeno$endDrawPrepFrame(CallbackInfo ci) {
        this.xeno$drawPrep.endFrame();
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void xeno$closeDrawPrep(CallbackInfo ci) {
        this.xeno$drawPrep.close();
    }
}
