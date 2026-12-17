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

package com.xeno.client.common.world;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public final class XenoCollisionHelper {
    private static final ThreadLocal<BlockPos.MutableBlockPos> SCRATCH_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private XenoCollisionHelper() {
    }

    public static boolean noBlockCollision(CollisionGetter getter, @Nullable Entity entity, AABB box) {
        CollisionContext context = entity == null ? CollisionContext.empty() : CollisionContext.of(entity);
        return collectOrTest(getter, context, box, null);
    }

    public static void collectBlockCollisions(
            CollisionGetter getter,
            CollisionContext context,
            AABB box,
            ImmutableList.Builder<VoxelShape> out
    ) {
        collectOrTest(getter, context, box, out);
    }

    private static boolean collectOrTest(
            CollisionGetter getter,
            CollisionContext context,
            AABB box,
            ImmutableList.@Nullable Builder<VoxelShape> out
    ) {
        int minX = Mth.floor(box.minX - 1.0E-7D) - 1;
        int maxX = Mth.floor(box.maxX + 1.0E-7D) + 1;
        int minY = Mth.floor(box.minY - 1.0E-7D) - 1;
        int maxY = Mth.floor(box.maxY + 1.0E-7D) + 1;
        int minZ = Mth.floor(box.minZ - 1.0E-7D) - 1;
        int maxZ = Mth.floor(box.maxZ + 1.0E-7D) + 1;

        BlockPos.MutableBlockPos pos = SCRATCH_POS.get();
        VoxelShape entityShape = null;
        BlockGetter cachedChunk = null;
        long cachedChunkPos = ChunkPos.INVALID_CHUNK_POS;

        for (int y = minY; y <= maxY; y++) {
            int yEdge = (y == minY || y == maxY) ? 1 : 0;
            for (int z = minZ; z <= maxZ; z++) {
                int yzEdge = yEdge + ((z == minZ || z == maxZ) ? 1 : 0);
                int chunkZ = SectionPos.blockToSectionCoord(z);
                for (int x = minX; x <= maxX; x++) {
                    int type = yzEdge + ((x == minX || x == maxX) ? 1 : 0);
                    if (type == 3) {
                        continue;
                    }

                    int chunkX = SectionPos.blockToSectionCoord(x);
                    long chunkKey = ChunkPos.pack(chunkX, chunkZ);
                    if (chunkKey != cachedChunkPos) {
                        cachedChunkPos = chunkKey;
                        cachedChunk = getter.getChunkForCollisions(chunkX, chunkZ);
                    }
                    if (cachedChunk == null) {
                        continue;
                    }

                    pos.set(x, y, z);
                    BlockState state = cachedChunk.getBlockState(pos);
                    if ((type == 1 && !state.hasLargeCollisionShape())
                            || (type == 2 && !state.is(Blocks.MOVING_PISTON))) {
                        continue;
                    }

                    VoxelShape shape = context.getCollisionShape(state, getter, pos);
                    if (shape == Shapes.block()) {
                        if (box.intersects(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D)) {
                            if (out == null) {
                                return false;
                            }
                            out.add(shape.move(pos));
                        }
                    } else if (!shape.isEmpty()) {
                        if (!box.intersects(
                                shape.min(Direction.Axis.X) + x,
                                shape.min(Direction.Axis.Y) + y,
                                shape.min(Direction.Axis.Z) + z,
                                shape.max(Direction.Axis.X) + x,
                                shape.max(Direction.Axis.Y) + y,
                                shape.max(Direction.Axis.Z) + z
                        )) {
                            continue;
                        }
                        VoxelShape moved = shape.move(pos);
                        if (!moved.isEmpty()) {
                            if (entityShape == null) {
                                entityShape = Shapes.create(box);
                            }
                            if (Shapes.joinIsNotEmpty(moved, entityShape, BooleanOp.AND)) {
                                if (out == null) {
                                    return false;
                                }
                                out.add(moved);
                            }
                        }
                    }
                }
            }
        }
        return true;
    }
}
