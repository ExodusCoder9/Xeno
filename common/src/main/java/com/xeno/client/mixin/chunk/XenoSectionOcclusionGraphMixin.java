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
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

@Mixin(SectionOcclusionGraph.class)
public abstract class XenoSectionOcclusionGraphMixin implements XenoOcclusionGraphExtension {
    @Shadow
    private @Nullable ViewArea viewArea;

    @Shadow
    @Final
    private AtomicBoolean needsFrustumUpdate;

    @Unique
    private static final CompletableFuture<Void> XENO$COMPLETED_FUTURE = CompletableFuture.completedFuture(null);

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

    /**
     * @author ExodusCoder9
     * @reason schedulePropagationFrom
     */
    @Overwrite
    public void schedulePropagationFrom(SectionRenderDispatcher.RenderSection section) {
        this.xeno$ensureInit();
        Objects.requireNonNull(this.xeno$culler).queuePropagation(section);
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null) {
            mc.levelRenderer.removeTransientBlocksInSection(
                    section.getSectionNode(),
                    section.getSectionMesh().getCompileTaskStartTime()
            );
        }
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

    /**
     * @author ExodusCoder9
     * @reason expectedChunks
     */
    @Overwrite
    public LongCollection expectedChunks() {
        this.xeno$ensureInit();
        return Objects.requireNonNull(this.xeno$culler).getExpectedChunks();
    }

    @Redirect(
        method = "scheduleFullUpdate",
        at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;clone()Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;")
    )
    private @Nullable LongOpenHashSet xeno$skipScheduleFullUpdateSetClone(LongOpenHashSet set) {
        return null;
    }

    @Redirect(
        method = "scheduleFullUpdate",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;runAsync(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"
        )
    )
    private CompletableFuture<Void> xeno$scheduleFullUpdate(
            Runnable runnable,
            Executor executor,
            CameraRenderState camera
    ) {
        this.xeno$ensureInit();
        ViewArea va = this.viewArea;
        if (va != null) {
            Objects.requireNonNull(this.xeno$culler).scheduleFullUpdate(va, camera.pos, camera.smartCull);
        }
        return XENO$COMPLETED_FUTURE;
    }

    /**
     * @author ExodusCoder9
     * @reason runPartialUpdate
     */
    @Overwrite
    private void runPartialUpdate(CameraRenderState camera, LongSet loadedExpectedChunks) {
        this.xeno$ensureInit();
        if (this.viewArea == null) {
            return;
        }
        Objects.requireNonNull(this.xeno$culler).schedulePartialUpdate(camera.pos, camera.smartCull, loadedExpectedChunks);
    }

    /**
     * @author ExodusCoder9
     * @reason addSectionsInFrustum
     */
    @Overwrite
    public void addSectionsInFrustum(
            Frustum frustum,
            List<SectionRenderDispatcher.RenderSection> visibleSections,
            List<SectionRenderDispatcher.RenderSection> nearbyVisibleSection
    ) {
        this.xeno$ensureInit();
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
