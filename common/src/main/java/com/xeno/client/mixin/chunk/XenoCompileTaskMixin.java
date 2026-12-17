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

import com.xeno.client.common.render.chunk.XenoRenderSectionAccess;
import com.xeno.client.common.render.chunk.XenoRenderSectionRegionLifecycle;
import com.xeno.client.common.render.chunk.XenoSectionStagingCoordinator;
import com.xeno.client.common.render.chunk.XenoSectionTaskExtension;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask")
public abstract class XenoCompileTaskMixin {
    @Shadow
    @Final
    private RenderSectionRegion region;

    @Shadow
    @Final
    SectionRenderDispatcher.RenderSection this$1;

    @Redirect(
        method = "doTask",
        at = @At(value = "INVOKE", target = "Ljava/lang/Thread;onSpinWait()V")
    )
    private void xeno$onSpinWait() {
        XenoSectionStagingCoordinator.awaitSpace();
    }

    @Redirect(
        method = "doTask",
        at = @At(
            value = "NEW",
            target = "(Lnet/minecraft/client/renderer/chunk/TranslucencyPointOfView;Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;J)Lnet/minecraft/client/renderer/chunk/CompiledSectionMesh;"
        )
    )
    private CompiledSectionMesh xeno$tagCompiledMesh(
            TranslucencyPointOfView translucencyPointOfView,
            SectionCompiler.Results results,
            long compileTaskStartTimeNs
    ) {
        CompiledSectionMesh mesh = new CompiledSectionMesh(translucencyPointOfView, results, compileTaskStartTimeNs);
        ((XenoCompiledSectionMeshExtension) mesh).xeno$setImportant(((XenoSectionTaskExtension) this).xeno$isImportant());
        ((XenoRenderSectionAccess) this.this$1).xeno$setNewestCompiledMesh(mesh);
        return mesh;
    }

    @Inject(method = "complete", at = @At("HEAD"))
    private void xeno$releaseRegionOnComplete(CallbackInfo ci) {
        if (this.region != null) {
            ((XenoRenderSectionRegionLifecycle) this.region).xeno$releaseSections();
        }
    }
}
