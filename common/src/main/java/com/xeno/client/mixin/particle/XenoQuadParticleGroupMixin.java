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

package com.xeno.client.mixin.particle;

import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.render.culling.XenoBranchlessFrustum;
import com.xeno.client.common.render.culling.XenoFrustumProvider;
import com.xeno.client.common.render.culling.XenoOcclusionCuller;
import com.xeno.client.common.render.culling.XenoOcclusionSnapshot;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(QuadParticleGroup.class)
public abstract class XenoQuadParticleGroupMixin extends ParticleGroup<SingleQuadParticle> {
    @Shadow
    @Final
    private ParticleRenderType particleType;

    @Shadow
    @Final
    private QuadParticleRenderState particleTypeRenderState;

    protected XenoQuadParticleGroupMixin(ParticleEngine engine) {
        super(engine);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void xeno$extractWithSectionCulling(
        Frustum frustum,
        Camera camera,
        float partialTickTime,
        CallbackInfoReturnable<ParticleGroupRenderState> cir
    ) {
        if (!XenoConfig.isParticleCulling()) {
            return;
        }

        XenoBranchlessFrustum branchless = frustum instanceof XenoFrustumProvider provider
            ? provider.xeno$getBranchlessFrustum()
            : null;
        XenoOcclusionSnapshot snap = XenoOcclusionCuller.getActiveSnapshot();
        boolean checkOcclusion = snap != null && snap.gridXZ > 0 && snap.gridY > 0;
        int lastSX = Integer.MIN_VALUE;
        int lastSY = 0;
        int lastSZ = 0;
        boolean lastSecVisible = true;

        for (SingleQuadParticle particle : this.particles) {
            XenoParticleAccessor pos = (XenoParticleAccessor) particle;
            double px = pos.xeno$getX();
            double py = pos.xeno$getY();
            double pz = pos.xeno$getZ();

            boolean inFrustum = branchless != null
                ? branchless.pointInFrustum(px, py, pz)
                : frustum.pointInFrustum(px, py, pz);
            if (!inFrustum) {
                continue;
            }
            if (checkOcclusion) {
                int sx = SectionPos.posToSectionCoord(px);
                int sy = SectionPos.posToSectionCoord(py);
                int sz = SectionPos.posToSectionCoord(pz);
                if (sx != lastSX || sy != lastSY || sz != lastSZ) {
                    lastSX = sx;
                    lastSY = sy;
                    lastSZ = sz;
                    lastSecVisible = XenoOcclusionCuller.isSectionVisibleInSnapshot(snap, sx, sy, sz);
                }
                if (!lastSecVisible) {
                    continue;
                }
            }

            try {
                particle.extract(this.particleTypeRenderState, camera, partialTickTime);
            } catch (Throwable throwable) {
                CrashReport report = CrashReport.forThrowable(throwable, "Rendering Particle");
                CrashReportCategory category = report.addCategory("Particle being rendered");
                category.setDetail("Particle", particle::toString);
                category.setDetail("Particle Type", this.particleType::toString);
                throw new ReportedException(report);
            }
        }

        cir.setReturnValue(this.particleTypeRenderState);
    }
}
