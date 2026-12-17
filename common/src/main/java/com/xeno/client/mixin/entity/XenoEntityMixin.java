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

package com.xeno.client.mixin.entity;

import com.google.common.collect.ImmutableList;
import com.xeno.client.common.entity.XenoEntityMovementAccess;
import com.xeno.client.common.world.XenoCollisionHelper;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(Entity.class)
public abstract class XenoEntityMixin {
    @Shadow
    @Final
    private LongSet visitedBlocks;

    @Shadow
    protected abstract boolean isAffectedByBlocks();

    @Shadow
    private int checkInsideBlocks(
            Vec3 from,
            Vec3 _to,
            InsideBlockEffectApplier.StepBasedCollector effectCollector,
            LongSet visitedBlocks,
            int maxMovementIterations
    ) {
        return 0;
    }

    /**
     * @author ExodusCoder9
     * @reason checkInsideBlocks
     */
    @Overwrite
    private void checkInsideBlocks(
            List<?> movements,
            InsideBlockEffectApplier.StepBasedCollector collector
    ) {
        if (!this.isAffectedByBlocks() || movements.isEmpty()) {
            return;
        }
        LongSet visited = this.visitedBlocks;
        for (int i = 0, len = movements.size(); i < len; i++) {
            XenoEntityMovementAccess movement = (XenoEntityMovementAccess) movements.get(i);
            Vec3 from = movement.xeno$from();
            Vec3 to = movement.xeno$to();
            Vec3 pos = from;
            double dx = to.x - from.x;
            double dy = to.y - from.y;
            double dz = to.z - from.z;
            double deltaLenSqr = dx * dx + dy * dy + dz * dz;
            int remaining = 16;
            if (movement.xeno$axisDependentOriginalMovement().isPresent() && deltaLenSqr > 0.0) {
                ImmutableList<Direction.Axis> order = Direction.axisStepOrder(movement.xeno$axisDependentOriginalMovement().get());
                for (int j = 0, olen = order.size(); j < olen; j++) {
                    Direction.Axis axis = order.get(j);
                    double value = axis == Direction.Axis.X ? dx : (axis == Direction.Axis.Y ? dy : dz);
                    if (value != 0.0) {
                        Vec3 nextPos = pos.relative(axis.getPositive(), value);
                        remaining -= this.checkInsideBlocks(pos, nextPos, collector, visited, remaining);
                        pos = nextPos;
                    }
                }
            } else {
                remaining -= this.checkInsideBlocks(from, to, collector, visited, 16);
            }
            if (remaining <= 0) {
                this.checkInsideBlocks(to, to, collector, visited, 1);
            }
        }
        visited.clear();
    }

    /**
     * @author ExodusCoder9
     * @reason collectCollidersIgnoringWorldBorder
     */
    @Overwrite
    private static List<VoxelShape> collectCollidersIgnoringWorldBorder(
            @Nullable Entity entity,
            Level level,
            List<VoxelShape> entityCollisions,
            AABB box
    ) {
        ImmutableList.Builder<VoxelShape> builder = ImmutableList.builderWithExpectedSize(entityCollisions.size() + 1);
        if (!entityCollisions.isEmpty()) {
            builder.addAll(entityCollisions);
        }
        WorldBorder worldBorder = level.getWorldBorder();
        if (entity != null && worldBorder.isInsideCloseToBorder(entity, box)) {
            builder.add(worldBorder.getCollisionShape());
        }
        CollisionContext context = entity == null ? CollisionContext.empty() : CollisionContext.of(entity);
        XenoCollisionHelper.collectBlockCollisions(level, context, box, builder);
        return builder.build();
    }

    /**
     * @author ExodusCoder9
     * @reason collectCollidersIgnoringWorldBorder
     */
    @Overwrite
    private static List<VoxelShape> collectCollidersIgnoringWorldBorder(
            CollisionContext context,
            Level level,
            List<VoxelShape> entityCollisions,
            AABB box
    ) {
        ImmutableList.Builder<VoxelShape> builder = ImmutableList.builderWithExpectedSize(entityCollisions.size() + 1);
        if (!entityCollisions.isEmpty()) {
            builder.addAll(entityCollisions);
        }
        XenoCollisionHelper.collectBlockCollisions(level, context, box, builder);
        return builder.build();
    }
}
