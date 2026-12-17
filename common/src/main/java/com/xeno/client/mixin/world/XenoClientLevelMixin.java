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

package com.xeno.client.mixin.world;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

@Mixin(ClientLevel.class)
public abstract class XenoClientLevelMixin {
    @Unique
    private final BlockPos.MutableBlockPos xeno$dripPos = new BlockPos.MutableBlockPos();

    @Shadow
    private void trySpawnDripParticles(
            BlockPos pos,
            BlockState state,
            ParticleOptions dripParticle,
            boolean isTopSolid
    ) {
    }

    /**
     * @author ExodusCoder9
     * @reason doAnimateTick
     */
    @Overwrite
    public void doAnimateTick(
            int xOrigin,
            int yOrigin,
            int zOrigin,
            int radius,
            RandomSource particleRandom,
            @Nullable Block markerBlock,
            BlockPos.MutableBlockPos pos
    ) {
        ClientLevel self = (ClientLevel) (Object) this;
        RandomSource rng = self.getRandom();
        int x = xOrigin + rng.nextInt(radius) - rng.nextInt(radius);
        int y = yOrigin + rng.nextInt(radius) - rng.nextInt(radius);
        int z = zOrigin + rng.nextInt(radius) - rng.nextInt(radius);
        pos.set(x, y, z);
        BlockState state = self.getBlockState(pos);
        state.getBlock().animateTick(state, self, pos, particleRandom);
        FluidState fluidState = self.getFluidState(pos);
        if (!fluidState.isEmpty()) {
            fluidState.animateTick(self, pos, particleRandom);
            ParticleOptions drip = fluidState.getDripParticle();
            if (drip != null && rng.nextInt(10) == 0) {
                boolean sturdy = state.isFaceSturdy(self, pos, Direction.DOWN);
                BlockPos.MutableBlockPos below = this.xeno$dripPos.set(x, y - 1, z);
                this.trySpawnDripParticles(below, self.getBlockState(below), drip, sturdy);
            }
        }
        if (markerBlock == state.getBlock()) {
            self.addParticle(
                    new BlockParticleOption(ParticleTypes.BLOCK_MARKER, state),
                    x + 0.5,
                    y + 0.5,
                    z + 0.5,
                    0.0,
                    0.0,
                    0.0
            );
        }
        if (!state.isCollisionShapeFullBlock(self, pos)) {
            List<AmbientParticle> particles = self.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, pos);
            for (int i = 0, len = particles.size(); i < len; i++) {
                AmbientParticle particle = particles.get(i);
                if (particle.canSpawn(rng)) {
                    self.addParticle(
                            particle.particle(),
                            pos.getX() + rng.nextDouble(),
                            pos.getY() + rng.nextDouble(),
                            pos.getZ() + rng.nextDouble(),
                            0.0,
                            0.0,
                            0.0
                    );
                }
            }
        }
    }
}
