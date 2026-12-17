package com.xeno.client.mixin.particle;

import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SingleQuadParticle.class)
public abstract class XenoSingleQuadParticleMixin {
    @Unique
    private static final ThreadLocal<Quaternionf> XENO_SCRATCH_QUAT = ThreadLocal.withInitial(Quaternionf::new);

    @Shadow protected float roll;
    @Shadow protected float oRoll;

    @Shadow public abstract SingleQuadParticle.FacingCameraMode getFacingCameraMode();
    @Shadow protected abstract void extractRotatedQuad(QuadParticleRenderState particleTypeRenderState, Camera camera, Quaternionf rotation, float partialTickTime);

    /**
     * @author ExodusCoder9
     * @reason extract
     */
    @Overwrite
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        Quaternionf rotation = XENO_SCRATCH_QUAT.get();
        rotation.identity();
        this.getFacingCameraMode().setRotation(rotation, camera, partialTick);
        if (this.roll != 0.0F) {
            rotation.rotateZ(Mth.lerp(partialTick, this.oRoll, this.roll));
        }
        this.extractRotatedQuad(state, camera, rotation, partialTick);
    }
}
