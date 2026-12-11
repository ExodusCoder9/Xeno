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

import com.mojang.blaze3d.systems.RenderSystem;
import com.xeno.client.common.render.chunk.XenoRenderSectionAccess;
import com.xeno.client.common.render.chunk.XenoSectionDispatcherAccess;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.ByteBuffer;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class XenoRenderSectionUploadMixin implements XenoRenderSectionAccess {
    @Shadow
    @Final
    SectionRenderDispatcher this$0;

    @Shadow
    private volatile long sectionNode;

    @Shadow
    private boolean addSectionBuffersToUberBuffer(
            ChunkSectionLayer layer,
            CompiledSectionMesh key,
            @Nullable ByteBuffer vertexBuffer,
            @Nullable ByteBuffer indexBuffer
    ) {
        return false;
    }

    @Unique
    private volatile @Nullable CompiledSectionMesh xeno$newestCompiledMesh;

    @Inject(method = "addSectionBuffersToUberBuffer", at = @At("HEAD"), cancellable = true)
    private void xeno$deferOffThreadUpload(
            ChunkSectionLayer layer,
            CompiledSectionMesh key,
            @Nullable ByteBuffer vertexBuffer,
            @Nullable ByteBuffer indexBuffer,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (RenderSystem.isOnRenderThread()) {
            return;
        }
        boolean priority = ((XenoCompiledSectionMeshExtension) key).xeno$isImportant();
        XenoSectionDispatcherAccess access = (XenoSectionDispatcherAccess) this.this$0;
        if (access.xeno$enqueuePendingUpload(
                (SectionRenderDispatcher.RenderSection) (Object) this,
                this.sectionNode,
                layer,
                key,
                vertexBuffer,
                indexBuffer,
                priority
        )) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public @Nullable CompiledSectionMesh xeno$getNewestCompiledMesh() {
        return this.xeno$newestCompiledMesh;
    }

    @Override
    public void xeno$setNewestCompiledMesh(@Nullable CompiledSectionMesh mesh) {
        this.xeno$newestCompiledMesh = mesh;
    }

    @Override
    public boolean xeno$uploadDirectOnRenderThread(
            ChunkSectionLayer layer,
            CompiledSectionMesh mesh,
            @Nullable ByteBuffer vertexBuffer,
            @Nullable ByteBuffer indexBuffer
    ) {
        return this.addSectionBuffersToUberBuffer(layer, mesh, vertexBuffer, indexBuffer);
    }
}
