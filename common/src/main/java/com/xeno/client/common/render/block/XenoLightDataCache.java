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

import com.xeno.client.common.memory.MemoryAccess;
import java.util.Arrays;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.BitStorage;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.LightCoordsUtil.BrightnessGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.Palette;

public final class XenoLightDataCache {
    private static final int NEIGHBOR_BLOCK_RADIUS = 2;
    private static final int SECTION_BLOCK_LENGTH = 16 + 2 * NEIGHBOR_BLOCK_RADIUS;
    private static final int SINGLE_BLOCK_LENGTH = 1 + 2 * NEIGHBOR_BLOCK_RADIUS;
    private static final ThreadLocal<XenoLightDataCache> THREAD_LOCAL = ThreadLocal.withInitial(XenoLightDataCache::new);

    private static final int BLOCK_LIGHT_MASK = 0xF;
    private static final int SKY_LIGHT_SHIFT = 4;
    private static final int SKY_LIGHT_MASK = 0xF;
    private static final int SHADE_SHIFT = 8;
    private static final int SHADE_MASK = 0xFF;
    private static final float SHADE_UNPACK = 1.0F / 255.0F;
    private static final int POPULATED_BIT = 1 << 31;

    private final int blockLength;
    private final BlockState[] states;
    private final long lightDataAddr;
    private final long lightDataBytes;
    private int baseX;
    private int baseY;
    private int baseZ;

    public XenoLightDataCache() {
        this(SECTION_BLOCK_LENGTH);
    }

    private XenoLightDataCache(int blockLength) {
        this.blockLength = blockLength;
        int count = blockLength * blockLength * blockLength;
        this.states = new BlockState[count];
        this.lightDataBytes = (long) count << 2;
        this.lightDataAddr = MemoryAccess.allocateMemory(this.lightDataBytes);
        MemoryAccess.setMemory(this.lightDataAddr, this.lightDataBytes, (byte) 0);
    }

    public static XenoLightDataCache forSingleBlock() {
        return new XenoLightDataCache(SINGLE_BLOCK_LENGTH);
    }

    public static XenoLightDataCache get() {
        return THREAD_LOCAL.get();
    }

    public void reset(BlockPos pos) {
        this.baseX = pos.getX();
        this.baseY = pos.getY();
        this.baseZ = pos.getZ();
        Arrays.fill(this.states, null);
        MemoryAccess.setMemory(this.lightDataAddr, this.lightDataBytes, (byte) 0);
    }

    public void reset(SectionPos sectionPos) {
        this.baseX = sectionPos.minBlockX();
        this.baseY = sectionPos.minBlockY();
        this.baseZ = sectionPos.minBlockZ();
        Arrays.fill(this.states, null);
        MemoryAccess.setMemory(this.lightDataAddr, this.lightDataBytes, (byte) 0);
    }

    public void seedSectionStates(BlockState[] unpackedStates) {
        BlockState[] target = this.states;
        int len = this.blockLength;
        int len2 = len * len;
        int idx = 0;
        for (int relY = 0; relY < 16; relY++) {
            int yOff = (relY + NEIGHBOR_BLOCK_RADIUS) * len;
            for (int relZ = 0; relZ < 16; relZ++) {
                int zOff = relZ + NEIGHBOR_BLOCK_RADIUS + yOff;
                for (int relX = 0; relX < 16; relX++) {
                    target[(relX + NEIGHBOR_BLOCK_RADIUS) * len2 + zOff] = unpackedStates[idx++];
                }
            }
        }
    }

    public void seedZeroBitFace(int faceOrdinal, BlockState state) {
        if (this.blockLength != SECTION_BLOCK_LENGTH) {
            return;
        }
        int len = SECTION_BLOCK_LENGTH;
        int len2 = len * len;
        BlockState[] target = this.states;
        switch (faceOrdinal) {
            case 0 -> {
                for (int rx = 0; rx < 16; rx++) {
                    int xBase = (rx + NEIGHBOR_BLOCK_RADIUS) * len2;
                    for (int ry = 0; ry < NEIGHBOR_BLOCK_RADIUS; ry++) {
                        int yBase = xBase + ry * len + NEIGHBOR_BLOCK_RADIUS;
                        Arrays.fill(target, yBase, yBase + 16, state);
                    }
                }
            }
            case 1 -> {
                for (int rx = 0; rx < 16; rx++) {
                    int xBase = (rx + NEIGHBOR_BLOCK_RADIUS) * len2;
                    for (int ry = 16 + NEIGHBOR_BLOCK_RADIUS; ry < len; ry++) {
                        int yBase = xBase + ry * len + NEIGHBOR_BLOCK_RADIUS;
                        Arrays.fill(target, yBase, yBase + 16, state);
                    }
                }
            }
            case 2 -> {
                for (int rx = 0; rx < 16; rx++) {
                    int xBase = (rx + NEIGHBOR_BLOCK_RADIUS) * len2;
                    for (int ry = 0; ry < 16; ry++) {
                        int yBase = xBase + (ry + NEIGHBOR_BLOCK_RADIUS) * len;
                        target[yBase] = state;
                        target[yBase + 1] = state;
                    }
                }
            }
            case 3 -> {
                for (int rx = 0; rx < 16; rx++) {
                    int xBase = (rx + NEIGHBOR_BLOCK_RADIUS) * len2;
                    for (int ry = 0; ry < 16; ry++) {
                        int yBase = xBase + (ry + NEIGHBOR_BLOCK_RADIUS) * len + 16 + NEIGHBOR_BLOCK_RADIUS;
                        target[yBase] = state;
                        target[yBase + 1] = state;
                    }
                }
            }
            case 4 -> {
                for (int rx = 0; rx < NEIGHBOR_BLOCK_RADIUS; rx++) {
                    int xBase = rx * len2;
                    for (int ry = 0; ry < 16; ry++) {
                        int yBase = xBase + (ry + NEIGHBOR_BLOCK_RADIUS) * len + NEIGHBOR_BLOCK_RADIUS;
                        Arrays.fill(target, yBase, yBase + 16, state);
                    }
                }
            }
            case 5 -> {
                for (int rx = 16 + NEIGHBOR_BLOCK_RADIUS; rx < len; rx++) {
                    int xBase = rx * len2;
                    for (int ry = 0; ry < 16; ry++) {
                        int yBase = xBase + (ry + NEIGHBOR_BLOCK_RADIUS) * len + NEIGHBOR_BLOCK_RADIUS;
                        Arrays.fill(target, yBase, yBase + 16, state);
                    }
                }
            }
        }
    }

    public void seedPalettedFace(int faceOrdinal, BitStorage storage, Palette<BlockState> palette, BlockState[] paletteCache) {
        if (this.blockLength != SECTION_BLOCK_LENGTH) {
            return;
        }
        int len = SECTION_BLOCK_LENGTH;
        int len2 = len * len;
        BlockState[] target = this.states;
        int paletteSize = palette.getSize();
        boolean useCache = paletteSize <= paletteCache.length;
        if (useCache) {
            for (int p = 0; p < paletteSize; p++) {
                paletteCache[p] = palette.valueFor(p);
            }
        }
        switch (faceOrdinal) {
            case 0 -> {
                for (int sy = 14; sy <= 15; sy++) {
                    int dstRy = sy - 14;
                    int srcY = sy << 8;
                    for (int rz = 0; rz < 16; rz++) {
                        int srcYZ = srcY | (rz << 4);
                        int dstZ = rz + NEIGHBOR_BLOCK_RADIUS;
                        int dstYOff = dstRy * len + dstZ;
                        for (int rx = 0; rx < 16; rx++) {
                            int id = storage.get(srcYZ | rx);
                            target[(rx + NEIGHBOR_BLOCK_RADIUS) * len2 + dstYOff] = useCache ? paletteCache[id] : palette.valueFor(id);
                        }
                    }
                }
            }
            case 1 -> {
                for (int sy = 0; sy <= 1; sy++) {
                    int dstRy = 16 + NEIGHBOR_BLOCK_RADIUS + sy;
                    int srcY = sy << 8;
                    for (int rz = 0; rz < 16; rz++) {
                        int srcYZ = srcY | (rz << 4);
                        int dstZ = rz + NEIGHBOR_BLOCK_RADIUS;
                        int dstYOff = dstRy * len + dstZ;
                        for (int rx = 0; rx < 16; rx++) {
                            int id = storage.get(srcYZ | rx);
                            target[(rx + NEIGHBOR_BLOCK_RADIUS) * len2 + dstYOff] = useCache ? paletteCache[id] : palette.valueFor(id);
                        }
                    }
                }
            }
            case 2 -> {
                for (int sz = 14; sz <= 15; sz++) {
                    int dstRz = sz - 14;
                    int srcZ = sz << 4;
                    for (int ry = 0; ry < 16; ry++) {
                        int srcYZ = (ry << 8) | srcZ;
                        int dstYOff = (ry + NEIGHBOR_BLOCK_RADIUS) * len + dstRz;
                        for (int rx = 0; rx < 16; rx++) {
                            int id = storage.get(srcYZ | rx);
                            target[(rx + NEIGHBOR_BLOCK_RADIUS) * len2 + dstYOff] = useCache ? paletteCache[id] : palette.valueFor(id);
                        }
                    }
                }
            }
            case 3 -> {
                for (int sz = 0; sz <= 1; sz++) {
                    int dstRz = 16 + NEIGHBOR_BLOCK_RADIUS + sz;
                    int srcZ = sz << 4;
                    for (int ry = 0; ry < 16; ry++) {
                        int srcYZ = (ry << 8) | srcZ;
                        int dstYOff = (ry + NEIGHBOR_BLOCK_RADIUS) * len + dstRz;
                        for (int rx = 0; rx < 16; rx++) {
                            int id = storage.get(srcYZ | rx);
                            target[(rx + NEIGHBOR_BLOCK_RADIUS) * len2 + dstYOff] = useCache ? paletteCache[id] : palette.valueFor(id);
                        }
                    }
                }
            }
            case 4 -> {
                for (int sx = 14; sx <= 15; sx++) {
                    int dstXBase = (sx - 14) * len2;
                    for (int ry = 0; ry < 16; ry++) {
                        int srcY = ry << 8;
                        int dstYOff = dstXBase + (ry + NEIGHBOR_BLOCK_RADIUS) * len + NEIGHBOR_BLOCK_RADIUS;
                        for (int rz = 0; rz < 16; rz++) {
                            int id = storage.get(srcY | (rz << 4) | sx);
                            target[dstYOff + rz] = useCache ? paletteCache[id] : palette.valueFor(id);
                        }
                    }
                }
            }
            case 5 -> {
                for (int sx = 0; sx <= 1; sx++) {
                    int dstXBase = (16 + NEIGHBOR_BLOCK_RADIUS + sx) * len2;
                    for (int ry = 0; ry < 16; ry++) {
                        int srcY = ry << 8;
                        int dstYOff = dstXBase + (ry + NEIGHBOR_BLOCK_RADIUS) * len + NEIGHBOR_BLOCK_RADIUS;
                        for (int rz = 0; rz < 16; rz++) {
                            int id = storage.get(srcY | (rz << 4) | sx);
                            target[dstYOff + rz] = useCache ? paletteCache[id] : palette.valueFor(id);
                        }
                    }
                }
            }
        }
    }

    public void bindSection(int sectionX, int sectionY, int sectionZ) {
        int minX = sectionX << 4;
        int minY = sectionY << 4;
        int minZ = sectionZ << 4;
        if (this.baseX == minX && this.baseY == minY && this.baseZ == minZ) {
            return;
        }
        this.baseX = minX;
        this.baseY = minY;
        this.baseZ = minZ;
        Arrays.fill(this.states, null);
        MemoryAccess.setMemory(this.lightDataAddr, this.lightDataBytes, (byte) 0);
    }

    public BlockState getState(BlockAndTintGetter level, BlockPos pos) {
        int relX = pos.getX() - this.baseX + NEIGHBOR_BLOCK_RADIUS;
        int relY = pos.getY() - this.baseY + NEIGHBOR_BLOCK_RADIUS;
        int relZ = pos.getZ() - this.baseZ + NEIGHBOR_BLOCK_RADIUS;
        int len = this.blockLength;
        if (isOutOfBounds(relX, relY, relZ, len)) {
            return level.getBlockState(pos);
        }
        int index = (relX * len + relY) * len + relZ;
        BlockState state = this.states[index];
        if (state == null) {
            state = level.getBlockState(pos);
            this.states[index] = state;
        }
        return state;
    }

    public int getLightCoords(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        if (state.emissiveRendering()) {
            return LightCoordsUtil.FULL_BRIGHT;
        }
        int packed = getRawLightCoords(level, pos);
        int blockLight = LightCoordsUtil.block(packed);
        int emission = state.getLightEmission();
        if (blockLight < emission) {
            return LightCoordsUtil.withBlock(packed, emission);
        }
        return packed;
    }

    public int getRawLightCoords(BlockAndTintGetter level, BlockPos pos) {
        int relX = pos.getX() - this.baseX + NEIGHBOR_BLOCK_RADIUS;
        int relY = pos.getY() - this.baseY + NEIGHBOR_BLOCK_RADIUS;
        int relZ = pos.getZ() - this.baseZ + NEIGHBOR_BLOCK_RADIUS;
        int len = this.blockLength;
        if (isOutOfBounds(relX, relY, relZ, len)) {
            return BrightnessGetter.DEFAULT.packedBrightness(level, pos);
        }
        int index = (relX * len + relY) * len + relZ;
        int word = MemoryAccess.getInt(this.lightDataAddr + ((long) index << 2));
        if ((word & POPULATED_BIT) == 0) {
            word = populateLight(level, pos, index);
        }
        int block = word & BLOCK_LIGHT_MASK;
        int sky = (word >>> SKY_LIGHT_SHIFT) & SKY_LIGHT_MASK;
        return LightCoordsUtil.pack(block, sky);
    }

    public float getShadeBrightness(BlockAndTintGetter level, BlockPos pos) {
        int relX = pos.getX() - this.baseX + NEIGHBOR_BLOCK_RADIUS;
        int relY = pos.getY() - this.baseY + NEIGHBOR_BLOCK_RADIUS;
        int relZ = pos.getZ() - this.baseZ + NEIGHBOR_BLOCK_RADIUS;
        int len = this.blockLength;
        if (isOutOfBounds(relX, relY, relZ, len)) {
            return level.getBlockState(pos).getShadeBrightness(level, pos);
        }
        int index = (relX * len + relY) * len + relZ;
        int word = MemoryAccess.getInt(this.lightDataAddr + ((long) index << 2));
        if ((word & POPULATED_BIT) == 0) {
            word = populateLight(level, pos, index);
        }
        return ((word >>> SHADE_SHIFT) & SHADE_MASK) * SHADE_UNPACK;
    }

    private int populateLight(BlockAndTintGetter level, BlockPos pos, int index) {
        BlockState state = this.states[index];
        if (state == null) {
            state = level.getBlockState(pos);
            this.states[index] = state;
        }
        int packed = BrightnessGetter.DEFAULT.packedBrightness(level, pos);
        int block = LightCoordsUtil.block(packed) & BLOCK_LIGHT_MASK;
        int sky = LightCoordsUtil.sky(packed) & SKY_LIGHT_MASK;
        int shade = Math.round(Math.clamp(state.getShadeBrightness(level, pos), 0.0F, 1.0F) * 255.0F) & SHADE_MASK;
        int word = POPULATED_BIT | (shade << SHADE_SHIFT) | (sky << SKY_LIGHT_SHIFT) | block;
        MemoryAccess.putInt(this.lightDataAddr + ((long) index << 2), word);
        return word;
    }

    private static boolean isOutOfBounds(int relX, int relY, int relZ, int len) {
        return (relX | relY | relZ) < 0 || relX >= len || relY >= len || relZ >= len;
    }
}
