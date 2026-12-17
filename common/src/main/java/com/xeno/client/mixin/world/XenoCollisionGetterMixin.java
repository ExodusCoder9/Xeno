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

import com.xeno.client.common.world.XenoCollisionHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(CollisionGetter.class)
public interface XenoCollisionGetterMixin {
    @Shadow
    Iterable<VoxelShape> getBlockAndLiquidCollisions(@Nullable Entity source, AABB box);

    /**
     * @author ExodusCoder9
     * @reason noBlockCollision
     */
    @Overwrite
    default boolean noBlockCollision(@Nullable Entity entity, AABB box, boolean checkLiquid) {
        if (checkLiquid) {
            for (VoxelShape shape : this.getBlockAndLiquidCollisions(entity, box)) {
                if (!shape.isEmpty()) {
                    return false;
                }
            }
            return true;
        }
        return XenoCollisionHelper.noBlockCollision((CollisionGetter) this, entity, box);
    }
}
