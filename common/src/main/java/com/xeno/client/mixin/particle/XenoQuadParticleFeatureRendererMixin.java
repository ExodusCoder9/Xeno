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

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.feature.QuadParticleFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.IdentityHashMap;

@Mixin(QuadParticleFeatureRenderer.class)
public abstract class XenoQuadParticleFeatureRendererMixin {
    @Unique
    private final ArrayList<IdentityHashMap<SingleQuadParticle.Layer, StagedVertexBuffer.Draw>> xeno$drawsPool = new ArrayList<>(4);

    @Unique
    private final ArrayList<IdentityHashMap<SingleQuadParticle.Layer, VertexConsumer>> xeno$buildersPool = new ArrayList<>(4);

    @Unique
    private int xeno$poolCursor = 0;

    @Unique
    private int xeno$activePairIndex = 0;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$preallocatePools(CallbackInfo ci) {
        for (int i = 0; i < 2; i++) {
            this.xeno$drawsPool.add(new IdentityHashMap<>(16));
            this.xeno$buildersPool.add(new IdentityHashMap<>(16));
        }
    }

    @Redirect(
        method = "prepareGroup",
        at = @At(value = "NEW", target = "java/util/IdentityHashMap", ordinal = 0)
    )
    private IdentityHashMap<SingleQuadParticle.Layer, StagedVertexBuffer.Draw> xeno$reuseDrawsMap() {
        int idx = this.xeno$poolCursor++;
        this.xeno$activePairIndex = idx;
        if (idx < this.xeno$drawsPool.size()) {
            IdentityHashMap<SingleQuadParticle.Layer, StagedVertexBuffer.Draw> draws = this.xeno$drawsPool.get(idx);
            draws.clear();
            return draws;
        }
        IdentityHashMap<SingleQuadParticle.Layer, StagedVertexBuffer.Draw> draws = new IdentityHashMap<>(16);
        this.xeno$drawsPool.add(draws);
        this.xeno$buildersPool.add(new IdentityHashMap<>(16));
        return draws;
    }

    @Redirect(
        method = "prepareGroup",
        at = @At(value = "NEW", target = "java/util/IdentityHashMap", ordinal = 1)
    )
    private IdentityHashMap<SingleQuadParticle.Layer, VertexConsumer> xeno$reuseBuildersMap() {
        IdentityHashMap<SingleQuadParticle.Layer, VertexConsumer> builders = this.xeno$buildersPool.get(this.xeno$activePairIndex);
        builders.clear();
        return builders;
    }

    @Inject(method = "finishExecute", at = @At("RETURN"))
    private void xeno$resetPoolAfterExecute(CallbackInfo ci) {
        int used = Math.min(this.xeno$poolCursor, this.xeno$drawsPool.size());
        for (int i = 0; i < used; i++) {
            this.xeno$drawsPool.get(i).clear();
            this.xeno$buildersPool.get(i).clear();
        }
        this.xeno$poolCursor = 0;
    }
}
