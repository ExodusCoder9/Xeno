/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.xeno.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xeno.client.common.render.chunk.XenoSectionCompiler;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.phys.Vec3;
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

    @ModifyExpressionValue(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/HintsAndWorkarounds;multiDrawIndirectHasKnownIssues()Z"
        )
    )
    private boolean xeno$ignoreKnownIssues(boolean original) {
        return false;
    }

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
}
