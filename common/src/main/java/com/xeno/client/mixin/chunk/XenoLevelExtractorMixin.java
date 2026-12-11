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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xeno.client.common.render.chunk.XenoMeshingCoordinator;
import com.xeno.client.common.render.chunk.XenoSectionCopyCache;
import com.xeno.client.common.render.culling.XenoOcclusionGraphExtension;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class XenoLevelExtractorMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private LevelRenderer levelRenderer;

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

    @WrapOperation(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;consumeFrustumUpdate()Z"
        )
    )
    private boolean xeno$syncAndRefreshFrustum(
            SectionOcclusionGraph graph,
            Operation<Boolean> original
    ) {
        ((XenoOcclusionGraphExtension) graph).xeno$awaitPendingUpdates();
        boolean dirty = original.call(graph);
        Camera camera = this.minecraft.gameRenderer.mainCamera();
        Vec3 pos = camera.position();
        float xRot = camera.xRot();
        float yRot = camera.yRot();
        if (!dirty && this.xeno$hasFrustumState) {
            double dx = pos.x - this.xeno$lastCamX;
            double dy = pos.y - this.xeno$lastCamY;
            double dz = pos.z - this.xeno$lastCamZ;
            if (dx * dx + dy * dy + dz * dz >= 2.25
                    || Math.abs(xRot - this.xeno$lastXRot) >= 0.5F
                    || Math.abs(yRot - this.xeno$lastYRot) >= 0.5F) {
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

    @WrapOperation(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/SectionUpdateTracker$SectionDirtyState;isDirty()Z"
        )
    )
    private boolean xeno$checkDeferredExtractBudget(
            SectionUpdateTracker.SectionDirtyState dirtyState,
            Operation<Boolean> original
    ) {
        if (!original.call(dirtyState)) {
            return false;
        }
        return XenoMeshingCoordinator.checkExtractBudget(dirtyState.isDirtyFromPlayer());
    }

    @WrapOperation(
        method = "extract",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/RenderRegionCache;createRegion(Lnet/minecraft/client/multiplayer/ClientLevel;J)Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;"
        )
    )
    private RenderSectionRegion xeno$consumeExtractBudget(
            RenderRegionCache cache,
            ClientLevel level,
            long sectionNode,
            Operation<RenderSectionRegion> original
    ) {
        XenoMeshingCoordinator.consumeExtractBudget();
        return original.call(cache, level, sectionNode);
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
