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

package com.xeno.client.common.render.block;

import com.xeno.client.common.render.chunk.XenoSectionLayerBuffer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class XenoFluidRenderer {
    private static final float MAX_FLUID_HEIGHT = 0.8888889F;
    private static final Direction[] HORIZONTAL_DIRECTIONS = {
        Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private final FluidStateModelSet fluidModels;
    private final XenoLightDataCache lightCache;
    private final XenoOcclusionCache occlusionCache = new XenoOcclusionCache();

    private final MutableBlockPos scratchDown = new MutableBlockPos();
    private final MutableBlockPos scratchUp = new MutableBlockPos();
    private final MutableBlockPos scratchNorth = new MutableBlockPos();
    private final MutableBlockPos scratchSouth = new MutableBlockPos();
    private final MutableBlockPos scratchWest = new MutableBlockPos();
    private final MutableBlockPos scratchEast = new MutableBlockPos();
    private final MutableBlockPos scratchCorner = new MutableBlockPos();

    public XenoFluidRenderer(FluidStateModelSet fluidModels, XenoLightDataCache lightCache) {
        this.fluidModels = fluidModels;
        this.lightCache = lightCache;
    }

    private boolean isFaceVisibleByState(Direction direction, float height, BlockState state) {
        VoxelShape occluder = state.getFaceOcclusionShape(direction.getOpposite());
        if (XenoOcclusionCache.isEmpty(occluder)) {
            return true;
        }
        if (XenoOcclusionCache.isFullCube(occluder)) {
            return direction == Direction.UP && height != 1.0F;
        }
        VoxelShape shape = height >= 1.0F ? Shapes.block() : Shapes.box(0.0, 0.0, 0.0, 1.0, height, 1.0);
        return !this.occlusionCache.occludes(shape, occluder, direction);
    }

    private boolean isFaceVisibleBySelf(BlockState state, Direction direction) {
        return this.isFaceVisibleByState(direction.getOpposite(), 1.0F, state);
    }

    public void tesselate(
            BlockAndTintGetter level,
            BlockPos pos,
            Output output,
            BlockState blockState,
            FluidState fluidState
    ) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();

        this.scratchDown.set(x, y - 1, z);
        BlockState blockStateDown = this.getState(level, this.scratchDown);
        FluidState fluidStateDown = blockStateDown.getFluidState();

        this.scratchUp.set(x, y + 1, z);
        BlockState blockStateUp = this.getState(level, this.scratchUp);
        FluidState fluidStateUp = blockStateUp.getFluidState();

        this.scratchNorth.set(x, y, z - 1);
        BlockState blockStateNorth = this.getState(level, this.scratchNorth);
        FluidState fluidStateNorth = blockStateNorth.getFluidState();

        this.scratchSouth.set(x, y, z + 1);
        BlockState blockStateSouth = this.getState(level, this.scratchSouth);
        FluidState fluidStateSouth = blockStateSouth.getFluidState();

        this.scratchWest.set(x - 1, y, z);
        BlockState blockStateWest = this.getState(level, this.scratchWest);
        FluidState fluidStateWest = blockStateWest.getFluidState();

        this.scratchEast.set(x + 1, y, z);
        BlockState blockStateEast = this.getState(level, this.scratchEast);
        FluidState fluidStateEast = blockStateEast.getFluidState();

        Fluid type = fluidState.getType();
        boolean selfCanOcclude = blockState.canOcclude();

        boolean renderUp = !fluidStateUp.is(type);
        boolean renderDown = !fluidStateDown.is(type)
                && (!selfCanOcclude || this.isFaceVisibleBySelf(blockState, Direction.DOWN))
                && this.isFaceVisibleByState(Direction.DOWN, MAX_FLUID_HEIGHT, blockStateDown);
        boolean renderNorth = !fluidStateNorth.is(type)
                && (!selfCanOcclude || this.isFaceVisibleBySelf(blockState, Direction.NORTH));
        boolean renderSouth = !fluidStateSouth.is(type)
                && (!selfCanOcclude || this.isFaceVisibleBySelf(blockState, Direction.SOUTH));
        boolean renderWest = !fluidStateWest.is(type)
                && (!selfCanOcclude || this.isFaceVisibleBySelf(blockState, Direction.WEST));
        boolean renderEast = !fluidStateEast.is(type)
                && (!selfCanOcclude || this.isFaceVisibleBySelf(blockState, Direction.EAST));

        if (!renderUp && !renderDown && !renderEast && !renderWest && !renderNorth && !renderSouth) {
            return;
        }

        FluidModel model = this.fluidModels.get(fluidState);
        XenoSectionLayerBuffer builder = output.getBuffer(model.layer());
        builder.recordAnimatedSprite(model.stillMaterial().sprite());
        builder.recordAnimatedSprite(model.flowingMaterial().sprite());
        var resolver = XenoColorRegistry.getResolver(blockState);
        int tintColor = resolver != null
            ? level.getBlockTint(pos, resolver)
            : (model.tintSource() != null ? model.tintSource().colorInWorld(blockState, level, pos) : -1);
        CardinalLighting cardinalLighting = level.cardinalLighting();

        float heightSelf = !renderUp ? 1.0F : fluidState.getOwnHeight();
        float heightNorthEast, heightNorthWest, heightSouthEast, heightSouthWest;

        if (heightSelf >= 1.0F) {
            heightNorthEast = 1.0F;
            heightNorthWest = 1.0F;
            heightSouthEast = 1.0F;
            heightSouthWest = 1.0F;
        } else {
            float heightNorth = this.getHeight(level, type, this.scratchNorth, blockStateNorth, fluidStateNorth);
            float heightSouth = this.getHeight(level, type, this.scratchSouth, blockStateSouth, fluidStateSouth);
            float heightEast = this.getHeight(level, type, this.scratchEast, blockStateEast, fluidStateEast);
            float heightWest = this.getHeight(level, type, this.scratchWest, blockStateWest, fluidStateWest);

            heightNorthEast = this.calculateAverageHeight(level, type, heightSelf, heightNorth, heightEast, x + 1, y, z - 1);
            heightNorthWest = this.calculateAverageHeight(level, type, heightSelf, heightNorth, heightWest, x - 1, y, z - 1);
            heightSouthEast = this.calculateAverageHeight(level, type, heightSelf, heightSouth, heightEast, x + 1, y, z + 1);
            heightSouthWest = this.calculateAverageHeight(level, type, heightSelf, heightSouth, heightWest, x - 1, y, z + 1);
        }

        float localX = (float) (x & 15);
        float localY = (float) (y & 15);
        float localZ = (float) (z & 15);
        float bottomOffs = renderDown ? 0.001F : 0.0F;

        int lightSelf = this.getLightCoords(level, blockState, pos);
        int lightAbove = this.getLightCoords(level, blockStateUp, this.scratchUp);
        int topLight = LightCoordsUtil.max(lightSelf, lightAbove);

        if (renderUp && this.isFaceVisibleByState(
                Direction.UP, Math.min(Math.min(heightNorthWest, heightSouthWest), Math.min(heightSouthEast, heightNorthEast)), blockStateUp
        )) {
            heightNorthWest -= 0.001F;
            heightSouthWest -= 0.001F;
            heightSouthEast -= 0.001F;
            heightNorthEast -= 0.001F;

            double flowX = 0.0;
            double flowZ = 0.0;
            if (type instanceof net.minecraft.world.level.material.FlowingFluid) {
                float ownHeight = fluidState.getOwnHeight();
                flowZ -= this.computeFlowDir(level, type, ownHeight, x, y, z - 1, blockStateNorth, fluidStateNorth);
                flowZ += this.computeFlowDir(level, type, ownHeight, x, y, z + 1, blockStateSouth, fluidStateSouth);
                flowX -= this.computeFlowDir(level, type, ownHeight, x - 1, y, z, blockStateWest, fluidStateWest);
                flowX += this.computeFlowDir(level, type, ownHeight, x + 1, y, z, blockStateEast, fluidStateEast);
            } else {
                Vec3 flow = fluidState.getFlow(level, pos);
                flowX = flow.x;
                flowZ = flow.z;
            }
            float u00, u01, u10, u11, v00, v01, v10, v11;

            if (flowX == 0.0 && flowZ == 0.0) {
                TextureAtlasSprite stillSprite = model.stillMaterial().sprite();
                u00 = stillSprite.getU0();
                v00 = stillSprite.getV0();
                u01 = u00;
                v01 = stillSprite.getV1();
                u10 = stillSprite.getU1();
                v10 = v01;
                u11 = u10;
                v11 = v00;
            } else {
                float angle = (float) Mth.atan2(flowZ, flowX) - (float) (Math.PI / 2);
                float s = Mth.sin(angle) * 0.25F;
                float c = Mth.cos(angle) * 0.25F;
                TextureAtlasSprite flowingSprite = model.flowingMaterial().sprite();
                u00 = flowingSprite.getU(0.5F + (-c - s));
                v00 = flowingSprite.getV(0.5F + (-c + s));
                u01 = flowingSprite.getU(0.5F + (-c + s));
                v01 = flowingSprite.getV(0.5F + (c + s));
                u10 = flowingSprite.getU(0.5F + (c + s));
                v10 = flowingSprite.getV(0.5F + (c - s));
                u11 = flowingSprite.getU(0.5F + (c - s));
                v11 = flowingSprite.getV(0.5F + (-c - s));
            }

            int topBrightness = Math.round(cardinalLighting.up() * 255.0F) & 0xFF;
            boolean backwardFace = fluidState.shouldRenderBackwardUpFace(level, this.scratchUp);

            builder.writeQuad(
                    localX + 0.0F, localY + heightNorthWest, localZ + 0.0F, u00, v00,
                    localX + 0.0F, localY + heightSouthWest, localZ + 1.0F, u01, v01,
                    localX + 1.0F, localY + heightSouthEast, localZ + 1.0F, u10, v10,
                    localX + 1.0F, localY + heightNorthEast, localZ + 0.0F, u11, v11,
                    tintColor, topBrightness, topLight, backwardFace
            );
        }

        if (renderDown) {
            TextureAtlasSprite stillSprite = model.stillMaterial().sprite();
            float u0 = stillSprite.getU0();
            float u1 = stillSprite.getU1();
            float v0 = stillSprite.getV0();
            float v1 = stillSprite.getV1();

            int lightBelow = this.getLightCoords(level, blockStateDown, this.scratchDown);
            int belowLight = LightCoordsUtil.max(lightBelow, lightSelf);
            int belowBrightness = Math.round(cardinalLighting.down() * 255.0F) & 0xFF;

            builder.writeQuad(
                    localX, localY + bottomOffs, localZ, u0, v0,
                    localX + 1.0F, localY + bottomOffs, localZ, u1, v0,
                    localX + 1.0F, localY + bottomOffs, localZ + 1.0F, u1, v1,
                    localX, localY + bottomOffs, localZ + 1.0F, u0, v1,
                    tintColor, belowBrightness, belowLight, false
            );
        }

        int sideLight = topLight;

        for (int d = 0; d < HORIZONTAL_DIRECTIONS.length; d++) {
            Direction faceDir = HORIZONTAL_DIRECTIONS[d];
            float hh0, hh1, x0, z0, x1, z1;
            boolean renderCondition;
            BlockState faceState;

            switch (faceDir) {
                case NORTH -> {
                    hh0 = heightNorthWest;
                    hh1 = heightNorthEast;
                    x0 = localX;
                    x1 = localX + 1.0F;
                    z0 = localZ + 0.001F;
                    z1 = localZ + 0.001F;
                    renderCondition = renderNorth;
                    faceState = blockStateNorth;
                }
                case SOUTH -> {
                    hh0 = heightSouthEast;
                    hh1 = heightSouthWest;
                    x0 = localX + 1.0F;
                    x1 = localX;
                    z0 = localZ + 1.0F - 0.001F;
                    z1 = localZ + 1.0F - 0.001F;
                    renderCondition = renderSouth;
                    faceState = blockStateSouth;
                }
                case WEST -> {
                    hh0 = heightSouthWest;
                    hh1 = heightNorthWest;
                    x0 = localX + 0.001F;
                    x1 = localX + 0.001F;
                    z0 = localZ + 1.0F;
                    z1 = localZ;
                    renderCondition = renderWest;
                    faceState = blockStateWest;
                }
                case EAST -> {
                    hh0 = heightNorthEast;
                    hh1 = heightSouthEast;
                    x0 = localX + 1.0F - 0.001F;
                    x1 = localX + 1.0F - 0.001F;
                    z0 = localZ;
                    z1 = localZ + 1.0F;
                    renderCondition = renderEast;
                    faceState = blockStateEast;
                }
                default -> throw new UnsupportedOperationException();
            }

            if (renderCondition && this.isFaceVisibleByState(faceDir, Math.max(hh0, hh1), faceState)) {
                TextureAtlasSprite sprite = model.flowingMaterial().sprite();
                boolean isOverlay = false;
                if (model.overlayMaterial() != null) {
                    Block relativeBlock = faceState.getBlock();
                    if (relativeBlock instanceof HalfTransparentBlock || relativeBlock instanceof LeavesBlock) {
                        sprite = model.overlayMaterial().sprite();
                        isOverlay = true;
                    }
                }

                float u0 = sprite.getU(0.0F);
                float u1 = sprite.getU(0.5F);
                float v01 = sprite.getV((1.0F - hh0) * 0.5F);
                float v02 = sprite.getV((1.0F - hh1) * 0.5F);
                float v1 = sprite.getV(0.5F);

                float shadeSide = faceDir.getAxis() == Axis.Z ? cardinalLighting.north() : cardinalLighting.west();
                int faceBrightness = Math.round(cardinalLighting.up() * shadeSide * 255.0F) & 0xFF;

                builder.writeQuad(
                        x0, localY + hh0, z0, u0, v01,
                        x1, localY + hh1, z1, u1, v02,
                        x1, localY + bottomOffs, z1, u1, v1,
                        x0, localY + bottomOffs, z0, u0, v1,
                        tintColor, faceBrightness, sideLight, !isOverlay
                );
            }
        }
    }

    private float calculateAverageHeight(
            BlockAndTintGetter level, Fluid type, float heightSelf, float height2, float height1, int cornerX, int cornerY, int cornerZ
    ) {
        if (height1 >= 1.0F || height2 >= 1.0F) {
            return 1.0F;
        }

        float sum = 0.0F;
        float count = 0.0F;

        if (height1 > 0.0F || height2 > 0.0F) {
            this.scratchCorner.set(cornerX, cornerY, cornerZ);
            float heightCorner = this.getHeight(level, type, this.scratchCorner);
            if (heightCorner >= 1.0F) {
                return 1.0F;
            }

            if (heightCorner >= 0.8F) {
                sum += heightCorner * 10.0F;
                count += 10.0F;
            } else if (heightCorner >= 0.0F) {
                sum += heightCorner;
                count += 1.0F;
            }
        }

        if (heightSelf >= 0.8F) {
            sum += heightSelf * 10.0F;
            count += 10.0F;
        } else if (heightSelf >= 0.0F) {
            sum += heightSelf;
            count += 1.0F;
        }

        if (height1 >= 0.8F) {
            sum += height1 * 10.0F;
            count += 10.0F;
        } else if (height1 >= 0.0F) {
            sum += height1;
            count += 1.0F;
        }

        if (height2 >= 0.8F) {
            sum += height2 * 10.0F;
            count += 10.0F;
        } else if (height2 >= 0.0F) {
            sum += height2;
            count += 1.0F;
        }

        return count > 0.0F ? sum / count : 0.0F;
    }

    private float getHeight(BlockAndTintGetter level, Fluid fluidType, BlockPos pos) {
        BlockState state = this.getState(level, pos);
        return this.getHeight(level, fluidType, pos, state, state.getFluidState());
    }

    private float getHeight(BlockAndTintGetter level, Fluid fluidType, BlockPos pos, BlockState state, FluidState fluidState) {
        if (fluidState.is(fluidType)) {
            this.scratchUp.setWithOffset(pos, Direction.UP);
            BlockState aboveState = this.getState(level, this.scratchUp);
            return aboveState.getFluidState().is(fluidType) ? 1.0F : fluidState.getOwnHeight();
        }
        return !state.isSolid() ? 0.0F : -1.0F;
    }

    private int getLightCoords(BlockAndTintGetter level, BlockState state, BlockPos pos) {
        return this.lightCache != null ? this.lightCache.getLightCoords(state, level, pos) : LightCoordsUtil.getLightCoords(level, pos);
    }

    private BlockState getState(BlockAndTintGetter level, BlockPos pos) {
        return this.lightCache != null ? this.lightCache.getState(level, pos) : level.getBlockState(pos);
    }

    private float computeFlowDir(
        BlockAndTintGetter level,
        Fluid type,
        float selfHeight,
        int nx,
        int ny,
        int nz,
        BlockState neighborBlock,
        FluidState neighborFluid
    ) {
        if (!neighborFluid.isEmpty() && !neighborFluid.is(type)) {
            return 0.0F;
        }
        float h = neighborFluid.getOwnHeight();
        if (h == 0.0F) {
            if (!neighborBlock.is(net.minecraft.tags.BlockTags.BLOCKS_FLUID_FLOW)) {
                this.scratchCorner.set(nx, ny - 1, nz);
                FluidState belowFluid = this.getState(level, this.scratchCorner).getFluidState();
                if (belowFluid.isEmpty() || belowFluid.is(type)) {
                    h = belowFluid.getOwnHeight();
                    if (h > 0.0F) {
                        return selfHeight - (h - 0.8888889F);
                    }
                }
            }
            return 0.0F;
        }
        return h > 0.0F ? selfHeight - h : 0.0F;
    }

    @FunctionalInterface
    public interface Output {
        XenoSectionLayerBuffer getBuffer(ChunkSectionLayer layer);
    }
}
