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
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Arrays;

@Mixin(QuadParticleGroup.class)
public abstract class XenoQuadParticleGroupMixin extends ParticleGroup<SingleQuadParticle> {
    @Unique
    private SingleQuadParticle[] xeno$particleScratch = new SingleQuadParticle[256];
    @Shadow
    @Final
    private ParticleRenderType particleType;

    @Shadow
    @Final
    private QuadParticleRenderState particleTypeRenderState;

    protected XenoQuadParticleGroupMixin(ParticleEngine engine) {
        super(engine);
    }

    /**
     * @author ExodusCoder9
     * @reason extractRenderState
     */
    @Overwrite
    public @NonNull ParticleGroupRenderState extractRenderState(
            @NonNull Frustum frustum,
            @NonNull Camera camera,
            float partialTickTime
    ) {
        int particleCount = this.particles.size();
        if (particleCount == 0) {
            return this.particleTypeRenderState;
        }

        SingleQuadParticle[] scratch = this.xeno$particleScratch;
        if (scratch.length < particleCount) {
            scratch = new SingleQuadParticle[Math.max(particleCount, scratch.length << 1)];
            this.xeno$particleScratch = scratch;
        }
        scratch = this.particles.toArray(scratch);

        if (!XenoConfig.isParticleCulling()) {
            for (int i = 0; i < particleCount; i++) {
                SingleQuadParticle particle = scratch[i];
                if (particle == null) {
                    continue;
                }
                XenoParticleAccessor acc = (XenoParticleAccessor) particle;
                if (frustum.pointInFrustum(acc.xeno$getX(), acc.xeno$getY(), acc.xeno$getZ())) {
                    particle.extract(this.particleTypeRenderState, camera, partialTickTime);
                }
            }
            Arrays.fill(scratch, 0, particleCount, null);
            return this.particleTypeRenderState;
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

        try {
            for (int i = 0; i < particleCount; i++) {
                SingleQuadParticle particle = scratch[i];
                if (particle == null) {
                    continue;
                }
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
        } finally {
            Arrays.fill(scratch, 0, particleCount, null);
        }

        return this.particleTypeRenderState;
    }
}
