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
import com.xeno.client.common.render.chunk.XenoSectionCompiler;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.SectionUpdateRenderState;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class XenoLevelRendererMixin {
    @Shadow
    @Final
    private GameRenderer gameRenderer;

    @Shadow
    @Final
    public ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

    @Shadow
    @Final
    private ObjectArrayList<SectionRenderDispatcher.RenderSection> nearbyVisibleSections;

    @Shadow
    @Final
    private OptionsRenderState optionsRenderState;

    @Shadow
    private @Nullable SectionRenderDispatcher sectionRenderDispatcher;

    @Unique
    private double xeno$lastResortCamX = Double.NaN;

    @Unique
    private double xeno$lastResortCamY;

    @Unique
    private double xeno$lastResortCamZ;

    @Unique
    private int xeno$lastResortVisCount = -1;

    @Unique
    private int xeno$lastResortNearCount = -1;

    @WrapOperation(
        method = "invalidateCompiledGeometry",
        at = @At(value = "NEW", target = "Lnet/minecraft/client/renderer/chunk/SectionCompiler;")
    )
    private static SectionCompiler xeno$useXenoCompiler(
        boolean ambientOcclusion, boolean cutoutLeaves,
        BlockStateModelSet blockModelSet, FluidStateModelSet fluidModelSet, BlockColors blockColors,
        Operation<SectionCompiler> original
    ) {
        return new XenoSectionCompiler(ambientOcclusion, cutoutLeaves, blockModelSet, fluidModelSet, blockColors);
    }

    @Inject(method = "clearVisibleSections", at = @At("TAIL"))
    private void xeno$resetResortCache(CallbackInfo ci) {
        this.xeno$lastResortCamX = Double.NaN;
        this.xeno$lastResortVisCount = -1;
        this.xeno$lastResortNearCount = -1;
    }

    @Inject(method = "scheduleTranslucentSectionResort", at = @At("HEAD"), cancellable = true)
    private void xeno$throttleTranslucentResort(Vec3 cameraPos, CallbackInfo ci) {
        if (this.gameRenderer.useImprovedTransparency() || this.visibleSections.isEmpty()) {
            ci.cancel();
            return;
        }
        int visCount = this.visibleSections.size();
        int nearCount = this.nearbyVisibleSections.size();
        if (!Double.isNaN(this.xeno$lastResortCamX)
                && visCount == this.xeno$lastResortVisCount
                && nearCount == this.xeno$lastResortNearCount) {
            double dx = cameraPos.x - this.xeno$lastResortCamX;
            double dy = cameraPos.y - this.xeno$lastResortCamY;
            double dz = cameraPos.z - this.xeno$lastResortCamZ;
            if (dx * dx + dy * dy + dz * dz < 0.0625) {
                ci.cancel();
                return;
            }
        }
        this.xeno$lastResortCamX = cameraPos.x;
        this.xeno$lastResortCamY = cameraPos.y;
        this.xeno$lastResortCamZ = cameraPos.z;
        this.xeno$lastResortVisCount = visCount;
        this.xeno$lastResortNearCount = nearCount;
    }

    @Inject(method = "scheduleResort", at = @At("HEAD"), cancellable = true)
    private void xeno$skipCoplanarTranslucentResort(
            SectionRenderDispatcher.RenderSection section,
            TranslucencyPointOfView pointOfView,
            Vec3 cameraPos,
            boolean blockPosChanged,
            boolean isNearby,
            CallbackInfo ci
    ) {
        SectionMesh mesh = section.getSectionMesh();
        if (mesh instanceof XenoCompiledSectionMeshExtension ext) {
            if (!ext.xeno$needsTranslucentResort()) {
                ci.cancel();
                return;
            }
            long sectionNode = section.getSectionNode();
            double cx = SectionPos.sectionToBlockCoord(SectionPos.x(sectionNode)) + 8.0;
            double cy = SectionPos.sectionToBlockCoord(SectionPos.y(sectionNode)) + 8.0;
            double cz = SectionPos.sectionToBlockCoord(SectionPos.z(sectionNode)) + 8.0;
            if (!ext.xeno$shouldScheduleResort(cameraPos, cx, cy, cz)) {
                ci.cancel();
                return;
            }
            ext.xeno$recordResortPosition(cameraPos);
        }
        if (isNearby && blockPosChanged) {
            XenoMeshingCoordinator.recordCurrentSortUpdate();
        }
    }

    @Inject(method = "scheduleResort", at = @At("RETURN"))
    private void xeno$clearCurrentSortUpdate(CallbackInfo ci) {
        XenoMeshingCoordinator.clearCurrentSortUpdate();
    }

    @Inject(method = "compileSections", at = @At("HEAD"))
    private void xeno$beginCompileSections(CameraRenderState camera, CallbackInfo ci) {
        XenoMeshingCoordinator.beginFrameCompile(
                this.sectionRenderDispatcher,
                camera.pos,
                this.optionsRenderState.prioritizeChunkUpdates
        );
    }

    @WrapOperation(
        method = "compileSections",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/state/level/SectionUpdateRenderState;region()Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;"
        )
    )
    private RenderSectionRegion xeno$captureSectionUpdate(
            SectionUpdateRenderState state,
            Operation<RenderSectionRegion> original
    ) {
        XenoMeshingCoordinator.recordCurrentSectionUpdate(state.sectionNode(), state.playerChanged());
        return original.call(state);
    }

    @Inject(method = "compileSections", at = @At("RETURN"))
    private void xeno$finishCompileSections(CameraRenderState camera, CallbackInfo ci) {
        XenoMeshingCoordinator.finishFrameCompile(this.sectionRenderDispatcher);
    }
}
