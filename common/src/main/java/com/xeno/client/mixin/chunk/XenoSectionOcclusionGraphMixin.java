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

import com.xeno.client.common.render.chunk.XenoSectionCopyCache;
import com.xeno.client.common.render.culling.XenoBranchlessFrustum;
import com.xeno.client.common.render.culling.XenoFrustumProvider;
import com.xeno.client.common.render.culling.XenoOcclusionCuller;
import com.xeno.client.common.render.culling.XenoOcclusionGraphExtension;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

@Mixin(SectionOcclusionGraph.class)
public abstract class XenoSectionOcclusionGraphMixin implements XenoOcclusionGraphExtension {
    @Shadow
    private boolean needsFullUpdate;

    @Shadow
    private @Nullable ViewArea viewArea;

    @Shadow
    @Final
    private AtomicBoolean needsFrustumUpdate;

    @Unique
    private @Nullable XenoOcclusionCuller xeno$culler;

    @Unique
    private void xeno$ensureInit() {
        if (this.xeno$culler == null) {
            this.xeno$culler = new XenoOcclusionCuller(this.needsFrustumUpdate);
        }
    }

    @Inject(method = "waitAndReset", at = @At("TAIL"))
    private void xeno$onWaitAndReset(@Nullable ViewArea viewArea, CallbackInfo ci) {
        this.xeno$ensureInit();
        Objects.requireNonNull(this.xeno$culler).reset(viewArea);
    }

    @Inject(method = "schedulePropagationFrom", at = @At("HEAD"), cancellable = true)
    private void xeno$onSchedulePropagation(SectionRenderDispatcher.RenderSection section, CallbackInfo ci) {
        this.xeno$ensureInit();
        Objects.requireNonNull(this.xeno$culler).queuePropagation(section);
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null) {
            mc.levelRenderer.removeTransientBlocksInSection(
                    section.getSectionNode(),
                    section.getSectionMesh().getCompileTaskStartTime()
            );
        }
        ci.cancel();
    }

    @Inject(method = "updateLoadedChunks", at = @At("TAIL"))
    private void xeno$onUpdateLoadedChunks(LongOpenHashSet added, LongOpenHashSet removed, CallbackInfo ci) {
        this.xeno$ensureInit();
        Objects.requireNonNull(this.xeno$culler).recordChunkDeltas(added, removed);
        ViewArea va = this.viewArea;
        if (va != null) {
            XenoSectionCopyCache.invalidateChunks(added, removed, va.minSectionY(), va.maxSectionY());
        } else if ((added != null && !added.isEmpty()) || (removed != null && !removed.isEmpty())) {
            XenoSectionCopyCache.clear();
        }
    }

    @Inject(method = "updateEmptySections", at = @At("TAIL"))
    private void xeno$onUpdateEmptySections(LongOpenHashSet added, LongOpenHashSet removed, CallbackInfo ci) {
        this.xeno$ensureInit();
        Objects.requireNonNull(this.xeno$culler).recordEmptyDeltas(added, removed);
    }

    @Inject(method = "expectedChunks", at = @At("HEAD"), cancellable = true)
    private void xeno$expectedChunks(CallbackInfoReturnable<LongCollection> cir) {
        this.xeno$ensureInit();
        cir.setReturnValue(Objects.requireNonNull(this.xeno$culler).getExpectedChunks());
    }

    @Inject(method = "scheduleFullUpdate", at = @At("HEAD"), cancellable = true)
    private void xeno$scheduleFullUpdate(CameraRenderState camera, CallbackInfo ci) {
        this.xeno$ensureInit();
        ci.cancel();
        this.needsFullUpdate = false;
        ViewArea va = this.viewArea;
        if (va == null) {
            return;
        }
        Objects.requireNonNull(this.xeno$culler).scheduleFullUpdate(va, camera.pos, camera.smartCull);
    }

    @Inject(method = "runPartialUpdate", at = @At("HEAD"), cancellable = true)
    private void xeno$runPartialUpdate(CameraRenderState camera, LongSet loadedExpectedChunks, CallbackInfo ci) {
        this.xeno$ensureInit();
        ci.cancel();
        if (this.viewArea == null) {
            return;
        }
        Objects.requireNonNull(this.xeno$culler).schedulePartialUpdate(camera.pos, camera.smartCull, loadedExpectedChunks);
    }

    @Inject(method = "addSectionsInFrustum", at = @At("HEAD"), cancellable = true)
    private void xeno$addSectionsInFrustum(
            Frustum frustum,
            List<SectionRenderDispatcher.RenderSection> visibleSections,
            List<SectionRenderDispatcher.RenderSection> nearbyVisibleSection,
            CallbackInfo ci
    ) {
        this.xeno$ensureInit();
        ci.cancel();
        XenoBranchlessFrustum bf = ((XenoFrustumProvider) frustum).xeno$getBranchlessFrustum();
        Objects.requireNonNull(this.xeno$culler).frustumCullSections(bf, visibleSections, nearbyVisibleSection);
    }

    @Override
    public void xeno$awaitPendingUpdates() {
        if (this.xeno$culler != null) {
            this.xeno$culler.awaitPendingUpdates();
        }
    }
}
