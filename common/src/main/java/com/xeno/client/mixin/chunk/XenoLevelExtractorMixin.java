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

import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.render.chunk.XenoMeshingCoordinator;
import com.xeno.client.common.render.chunk.XenoSectionCopyCache;
import com.xeno.client.common.render.culling.XenoFogState;
import com.xeno.client.common.render.culling.XenoOcclusionGraphExtension;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import com.xeno.client.mixin.debug.XenoGameTestBlockHighlightAccessor;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.GameTestBlockHighlightRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.Camera;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(LevelExtractor.class)
public abstract class XenoLevelExtractorMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private LevelRenderer levelRenderer;

    @Unique
    private @Nullable Frustum xeno$particleFrustum;

    @Unique
    private @Nullable RenderRegionCache xeno$regionCache;

    @Unique
    private boolean xeno$hasFrustumState;

    @Unique
    private double xeno$lastCamX;

    @Unique
    private double xeno$lastCamY;

    @Unique
    private double xeno$lastCamZ;

    @Unique
    private float xeno$lastXRot;

    @Unique
    private float xeno$lastYRot;

    @Unique
    private float xeno$lastFogEnd = -1.0F;

    @Unique
    private boolean xeno$lastFogOcclusion;

    @Redirect(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;consumeFrustumUpdate()Z"
        )
    )
    private boolean xeno$syncAndRefreshFrustum(SectionOcclusionGraph graph) {
        ((XenoOcclusionGraphExtension) graph).xeno$awaitPendingUpdates();
        boolean dirty = graph.consumeFrustumUpdate();
        Camera camera = this.minecraft.gameRenderer.mainCamera();
        var fwd = camera.forwardVector();
        XenoMeshingCoordinator.setCameraForward(fwd.x(), fwd.y(), fwd.z());
        Vec3 pos = camera.position();
        float xRot = camera.xRot();
        float yRot = camera.yRot();
        float fogEnd = XenoFogState.isFogEnabled() ? XenoFogState.getActiveFogEnd() : Float.POSITIVE_INFINITY;
        boolean fogOcclusion = XenoConfig.isFogOcclusion();
        if (!dirty && this.xeno$hasFrustumState) {
            double dx = pos.x - this.xeno$lastCamX;
            double dy = pos.y - this.xeno$lastCamY;
            double dz = pos.z - this.xeno$lastCamZ;
            if (dx * dx + dy * dy + dz * dz >= 0.0625
                    || Math.abs(xRot - this.xeno$lastXRot) >= 0.1F
                    || Math.abs(yRot - this.xeno$lastYRot) >= 0.1F
                    || Math.abs(fogEnd - this.xeno$lastFogEnd) >= 4.0F
                    || fogOcclusion != this.xeno$lastFogOcclusion) {
                dirty = true;
            }
        } else {
            dirty = true;
        }
        if (dirty) {
            this.xeno$hasFrustumState = true;
            this.xeno$lastCamX = pos.x;
            this.xeno$lastCamY = pos.y;
            this.xeno$lastCamZ = pos.z;
            this.xeno$lastXRot = xRot;
            this.xeno$lastYRot = yRot;
            this.xeno$lastFogEnd = fogEnd;
            this.xeno$lastFogOcclusion = fogOcclusion;
        }
        return dirty;
    }

    @Inject(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"
        )
    )
    private void xeno$beginExtractBudget(DeltaTracker deltaTracker, Camera camera, float worldPartialTicks, CallbackInfo ci) {
        XenoMeshingCoordinator.beginExtractBudget(this.levelRenderer.sectionRenderDispatcher());
    }

    @Redirect(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/SectionUpdateTracker$SectionDirtyState;isDirty()Z"
        )
    )
    private boolean xeno$checkDeferredExtractBudget(SectionUpdateTracker.SectionDirtyState dirtyState) {
        if (!dirtyState.isDirty()) {
            return false;
        }
        return XenoMeshingCoordinator.checkExtractBudget(dirtyState.isDirtyFromPlayer());
    }

    @Inject(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/RenderRegionCache;createRegion(Lnet/minecraft/client/multiplayer/ClientLevel;J)Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;"
        )
    )
    private void xeno$consumeExtractBudget(DeltaTracker deltaTracker, Camera camera, float worldPartialTicks, CallbackInfo ci) {
        XenoMeshingCoordinator.consumeExtractBudget();
    }

    @Unique
    private static final ArrayList<SimpleGizmoCollector.GizmoInstance> XENO$FILTERED_GIZMOS = new ArrayList<>();

    /**
     * @author ExodusCoder9
     * @reason filterGizmos
     */
    @Overwrite
    private static List<SimpleGizmoCollector.GizmoInstance> filterGizmos(
            List<SimpleGizmoCollector.GizmoInstance> gizmos,
            boolean includeEntityHitboxes
    ) {
        if (includeEntityHitboxes || gizmos.isEmpty()) {
            return gizmos;
        }
        ArrayList<SimpleGizmoCollector.GizmoInstance> out = XENO$FILTERED_GIZMOS;
        out.clear();
        for (int i = 0, len = gizmos.size(); i < len; i++) {
            SimpleGizmoCollector.GizmoInstance gizmo = gizmos.get(i);
            if (!gizmo.isWithEntityHitboxes()) {
                out.add(gizmo);
            }
        }
        return out;
    }

    @Redirect(
        method = "extract",
        at = @At(
            value = "NEW",
            target = "(Lnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/culling/Frustum;"
        )
    )
    private Frustum xeno$reuseParticleFrustum(Frustum frustum) {
        if (this.xeno$particleFrustum == null) {
            this.xeno$particleFrustum = new Frustum(frustum);
        } else {
            this.xeno$particleFrustum.set(frustum);
        }
        return this.xeno$particleFrustum;
    }

    @Redirect(
        method = "extract",
        at = @At(
            value = "NEW",
            target = "()Lnet/minecraft/client/renderer/chunk/RenderRegionCache;"
        )
    )
    private RenderRegionCache xeno$reuseRegionCache() {
        RenderRegionCache cache = this.xeno$regionCache;
        if (cache == null) {
            cache = new RenderRegionCache();
            this.xeno$regionCache = cache;
        } else {
            ((XenoRenderRegionCacheAccessor) cache).xeno$getSectionCopyCache().clear();
        }
        return cache;
    }

    @Redirect(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/debug/GameTestBlockHighlightRenderer;emitGizmos()V"
        )
    )
    private void xeno$emitGameTestGizmosIfNonEmpty(GameTestBlockHighlightRenderer renderer) {
        if (!((XenoGameTestBlockHighlightAccessor) renderer).xeno$getMarkers().isEmpty()) {
            renderer.emitGizmos();
        }
    }

    @Inject(method = "extract", at = @At("TAIL"))
    private void xeno$clearRegionCacheTail(CallbackInfo ci) {
        if (this.xeno$regionCache != null) {
            ((XenoRenderRegionCacheAccessor) this.xeno$regionCache).xeno$getSectionCopyCache().clear();
        }
    }

    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"))
    private void xeno$invalidateSectionCopy(int sectionX, int sectionY, int sectionZ, boolean playerChanged, CallbackInfo ci) {
        XenoSectionCopyCache.invalidate(sectionX, sectionY, sectionZ);
    }

    @Inject(method = "allChanged", at = @At("HEAD"))
    private void xeno$clearSectionCopyOnAllChanged(CallbackInfo ci) {
        this.xeno$hasFrustumState = false;
        XenoSectionCopyCache.clear();
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void xeno$clearSectionCopyOnSetLevel(ClientLevel level, CallbackInfo ci) {
        this.xeno$hasFrustumState = false;
        XenoSectionCopyCache.clear();
    }
}
