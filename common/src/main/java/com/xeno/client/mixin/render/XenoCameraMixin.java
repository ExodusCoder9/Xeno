package com.xeno.client.mixin.render;

import com.xeno.client.common.render.culling.XenoFrustumProvider;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class XenoCameraMixin {
    @Shadow
    private boolean captureFrustum;

    @Shadow
    public abstract FogType getFogType();

    @Unique
    private final Matrix4f xeno$scratchProjMatrix = new Matrix4f();

    @Unique
    private Frustum xeno$reusableFrustum;

    @Redirect(
            method = "createCullFrustum",
            at = @At(value = "NEW", target = "()Lorg/joml/Matrix4f;")
    )
    private Matrix4f xeno$reuseProjectionMatrix() {
        return this.xeno$scratchProjMatrix.identity();
    }

    @Redirect(
            method = "createCullFrustum",
            at = @At(value = "NEW", target = "(Lorg/joml/Matrix4fc;Lorg/joml/Matrix4f;)Lnet/minecraft/client/renderer/culling/Frustum;")
    )
    private Frustum xeno$reuseCullFrustum(Matrix4fc modelView, Matrix4f projection) {
        if (!this.captureFrustum && this.xeno$reusableFrustum != null) {
            ((XenoFrustumProvider) this.xeno$reusableFrustum).xeno$recalculate(modelView, projection);
            return this.xeno$reusableFrustum;
        }
        Frustum frustum = new Frustum(modelView, projection);
        if (!this.captureFrustum) {
            this.xeno$reusableFrustum = frustum;
        }
        return frustum;
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void xeno$hideSkyWhenSubmerged(CameraRenderState cameraState, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (this.getFogType() != FogType.NONE && cameraState.entityRenderState != null) {
            cameraState.entityRenderState.doesMobEffectBlockSky = true;
        }
    }
}
