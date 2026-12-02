/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.xeno.client.common.render.block;

import com.mojang.blaze3d.vertex.QuadInstance;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class XenoModelRenderer {
    private static final Direction[] DIRECTIONS = Direction.values();

    private final XenoQuadLighter lighter;
    private final XenoLightDataCache lightDataCache;
    private final boolean ambientOcclusion;
    private final boolean cull;
    private final BlockColors blockColors;
    private final RandomSource random = RandomSource.createThreadLocalInstance(0L);
    private final List<BlockStateModelPart> parts = new ObjectArrayList<>();
    private final MutableBlockPos scratchPos = new MutableBlockPos();
    private final MutableBlockPos tintScratchPos = new MutableBlockPos();
    private final QuadInstance quadInstance = new QuadInstance();
    private int tintCacheIndex = -1;
    private int tintCacheValue;
    private boolean tintSourcesInitialized;
    private boolean flipDiagonal;
    private final List<BlockTintSource> tintSources = new ObjectArrayList<>();
    private final IntList computedTintValues = new IntArrayList();

    public XenoModelRenderer(boolean ambientOcclusion, boolean cull, BlockColors blockColors, XenoLightDataCache lightDataCache) {
        this.lighter = new XenoQuadLighter(lightDataCache);
        this.lightDataCache = lightDataCache;
        this.ambientOcclusion = ambientOcclusion;
        this.cull = cull;
        this.blockColors = blockColors;
    }

    public boolean ambientOcclusion() {
        return this.ambientOcclusion;
    }

    public BlockColors blockColors() {
        return this.blockColors;
    }

    public boolean shouldFlipDiagonal() {
        return this.flipDiagonal;
    }

    public void emit(
        BlockQuadOutput output,
        float x,
        float y,
        float z,
        BlockAndTintGetter level,
        BlockPos pos,
        BlockState blockState,
        BlockStateModel model,
        long seed
    ) {
        this.random.setSeed(seed);
        model.collectParts(this.random, this.parts);
        try {
            this.emitCollected(output, x, y, z, level, pos, blockState, this.parts);
        } finally {
            this.parts.clear();
        }
    }

    public void emitCollected(
        BlockQuadOutput output,
        float x,
        float y,
        float z,
        BlockAndTintGetter level,
        BlockPos pos,
        BlockState blockState,
        List<BlockStateModelPart> parts
    ) {
        if (parts.isEmpty()) {
            return;
        }

        try {
            Vec3 offset = blockState.getOffset(pos);
            boolean zeroOffset = offset == Vec3.ZERO || (offset.x == 0.0 && offset.y == 0.0 && offset.z == 0.0);
            float renderX = zeroOffset ? x : x + (float) offset.x;
            float renderY = zeroOffset ? y : y + (float) offset.y;
            float renderZ = zeroOffset ? z : z + (float) offset.z;
            this.lighter.resetForBlock(pos);
            if (this.ambientOcclusion && blockState.getLightEmission() == 0 && parts.getFirst().useAmbientOcclusion()) {
                this.emitAmbientOcclusion(output, renderX, renderY, renderZ, level, blockState, pos, parts);
            } else {
                this.emitFlat(output, renderX, renderY, renderZ, level, blockState, pos, parts);
            }
        } finally {
            this.resetTintCache();
        }
    }

    private void configureTintCache(BlockState blockState) {
        List<BlockTintSource> tintSources = this.blockColors.getTintSources(blockState);
        int tintSourceCount = tintSources.size();
        if (tintSourceCount > 0) {
            for (int i = 0; i < tintSourceCount; i++) {
                this.tintSources.add(tintSources.get(i));
                this.computedTintValues.add(-1);
            }
        }
    }

    private void resetTintCache() {
        this.tintCacheIndex = -1;
        if (this.tintSourcesInitialized) {
            this.tintSources.clear();
            this.computedTintValues.clear();
            this.tintSourcesInitialized = false;
        }
    }

    private void emitAmbientOcclusion(
        BlockQuadOutput output,
        float x,
        float y,
        float z,
        BlockAndTintGetter level,
        BlockState state,
        BlockPos pos,
        List<BlockStateModelPart> parts
    ) {
        int cacheValid = 0;
        int shouldRenderFaceCache = 0;
        int partCount = parts.size();

        for (int p = 0; p < partCount; p++) {
            BlockStateModelPart part = parts.get(p);
            for (int d = 0; d < DIRECTIONS.length; d++) {
                Direction direction = DIRECTIONS[d];
                int cacheMask = 1 << d;
                boolean validCacheForDirection = (cacheValid & cacheMask) != 0;
                boolean shouldRenderFace = (shouldRenderFaceCache & cacheMask) != 0;
                if (!validCacheForDirection || shouldRenderFace) {
                    List<BakedQuad> culledQuads = part.getQuads(direction);
                    int quadCount = culledQuads.size();
                    if (quadCount > 0) {
                        if (!validCacheForDirection) {
                            shouldRenderFace = this.shouldRenderFace(level, state, direction, this.scratchPos.setWithOffset(pos, direction));
                            cacheValid |= cacheMask;
                            if (shouldRenderFace) {
                                shouldRenderFaceCache |= cacheMask;
                            }
                        }
                        if (shouldRenderFace) {
                            for (int q = 0; q < quadCount; q++) {
                                BakedQuad quad = culledQuads.get(q);
                                this.flipDiagonal = this.lighter.prepareQuadAmbientOcclusion(level, state, pos, quad, this.quadInstance);
                                this.putQuadWithTint(output, x, y, z, level, state, pos, quad);
                            }
                        }
                    }
                }
            }

            List<BakedQuad> unculledQuads = part.getQuads(null);
            for (int q = 0, qCount = unculledQuads.size(); q < qCount; q++) {
                BakedQuad quad = unculledQuads.get(q);
                this.flipDiagonal = this.lighter.prepareQuadAmbientOcclusion(level, state, pos, quad, this.quadInstance);
                this.putQuadWithTint(output, x, y, z, level, state, pos, quad);
            }
        }
    }

    private void emitFlat(BlockQuadOutput output, float x, float y, float z, BlockAndTintGetter level, BlockState state, BlockPos pos, List<BlockStateModelPart> parts) {
        this.flipDiagonal = false;
        int cacheValid = 0;
        int shouldRenderFaceCache = 0;
        int partCount = parts.size();

        for (int p = 0; p < partCount; p++) {
            BlockStateModelPart part = parts.get(p);
            for (int d = 0; d < DIRECTIONS.length; d++) {
                Direction direction = DIRECTIONS[d];
                int cacheMask = 1 << d;
                boolean validCacheForDirection = (cacheValid & cacheMask) != 0;
                boolean shouldRenderFace = (shouldRenderFaceCache & cacheMask) != 0;
                if (!validCacheForDirection || shouldRenderFace) {
                    List<BakedQuad> culledQuads = part.getQuads(direction);
                    int quadCount = culledQuads.size();
                    if (quadCount > 0) {
                        BlockPos relativePos = this.scratchPos.setWithOffset(pos, direction);
                        if (!validCacheForDirection) {
                            shouldRenderFace = this.shouldRenderFace(level, state, direction, relativePos);
                            cacheValid |= cacheMask;
                            if (shouldRenderFace) {
                                shouldRenderFaceCache |= cacheMask;
                            }
                        }
                        if (shouldRenderFace) {
                            int lightCoords = this.lighter.getLightCoords(state, level, relativePos);
                            for (int q = 0; q < quadCount; q++) {
                                BakedQuad quad = culledQuads.get(q);
                                this.lighter.prepareQuadFlat(level, state, pos, lightCoords, quad, this.quadInstance);
                                this.putQuadWithTint(output, x, y, z, level, state, pos, quad);
                            }
                        }
                    }
                }
            }

            List<BakedQuad> unculledQuads = part.getQuads(null);
            for (int q = 0, qCount = unculledQuads.size(); q < qCount; q++) {
                BakedQuad quad = unculledQuads.get(q);
                this.lighter.prepareQuadFlat(level, state, pos, -1, quad, this.quadInstance);
                this.putQuadWithTint(output, x, y, z, level, state, pos, quad);
            }
        }
    }

    private boolean shouldRenderFace(BlockAndTintGetter level, BlockState state, Direction direction, BlockPos neighborPos) {
        if (!this.cull) {
            return true;
        }
        BlockState neighborState = this.lightDataCache.getState(level, neighborPos);
        return Block.shouldRenderFace(state, neighborState, direction);
    }

    private void putQuadWithTint(
        BlockQuadOutput output,
        float x,
        float y,
        float z,
        BlockAndTintGetter level,
        BlockState state,
        BlockPos pos,
        BakedQuad quad
    ) {
        int tintIndex = quad.materialInfo().tintIndex();
        if (tintIndex != -1) {
            ColorResolver resolver = XenoColorRegistry.getResolver(state);
            if (resolver != null) {
                var p0 = quad.position0();
                var p1 = quad.position1();
                var p2 = quad.position2();
                var p3 = quad.position3();
                this.quadInstance.setColor(0, ARGB.multiply(this.quadInstance.getColor(0),
                    XenoColorRegistry.sampleVertexColor(level, pos, this.tintScratchPos, resolver, p0.x(), p0.z())));
                this.quadInstance.setColor(1, ARGB.multiply(this.quadInstance.getColor(1),
                    XenoColorRegistry.sampleVertexColor(level, pos, this.tintScratchPos, resolver, p1.x(), p1.z())));
                this.quadInstance.setColor(2, ARGB.multiply(this.quadInstance.getColor(2),
                    XenoColorRegistry.sampleVertexColor(level, pos, this.tintScratchPos, resolver, p2.x(), p2.z())));
                this.quadInstance.setColor(3, ARGB.multiply(this.quadInstance.getColor(3),
                    XenoColorRegistry.sampleVertexColor(level, pos, this.tintScratchPos, resolver, p3.x(), p3.z())));
            } else {
                this.quadInstance.multiplyColor(this.getTintColor(level, state, pos, tintIndex));
            }
        }
        output.put(x, y, z, quad, this.quadInstance);
    }

    private int getTintColor(BlockAndTintGetter level, BlockState state, BlockPos pos, int tintIndex) {
        if (this.tintCacheIndex == tintIndex) {
            return this.tintCacheValue;
        }
        int tintColor = this.computeTintColor(level, state, pos, tintIndex);
        this.tintCacheIndex = tintIndex;
        this.tintCacheValue = tintColor;
        return tintColor;
    }

    private int computeTintColor(BlockAndTintGetter level, BlockState state, BlockPos pos, int tintIndex) {
        if (!this.tintSourcesInitialized) {
            this.configureTintCache(state);
            this.tintSourcesInitialized = true;
        }
        if (tintIndex >= this.tintSources.size()) {
            return -1;
        } else {
            BlockTintSource tintSource = this.tintSources.set(tintIndex, null);
            if (tintSource != null) {
                int computedTintValue = tintSource.colorInWorld(state, level, pos);
                this.computedTintValues.set(tintIndex, computedTintValue);
                return computedTintValue;
            } else {
                return this.computedTintValues.getInt(tintIndex);
            }
        }
    }
}
