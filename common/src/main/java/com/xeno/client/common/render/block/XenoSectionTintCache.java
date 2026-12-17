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

import com.xeno.client.common.render.chunk.XenoSectionCopyExtension;
import com.xeno.client.mixin.chunk.RenderSectionRegionAccessor;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

public final class XenoSectionTintCache {
    private static final int SECTION_SIZE = 16;
    private static final int SECTION_VOLUME = SECTION_SIZE * SECTION_SIZE * SECTION_SIZE;
    private static final int MAX_BLEND_RADIUS = 7;
    private static final int MAX_SLICE_SIZE = SECTION_SIZE + 2 * MAX_BLEND_RADIUS;
    private static final int MAX_SLICE_AREA = MAX_SLICE_SIZE * MAX_SLICE_SIZE;
    private static final int RAW_CACHE_VOLUME = SECTION_SIZE * MAX_SLICE_AREA;
    private static final int MAX_SLOTS = 8;

    private final ResolverSlot[] slots = new ResolverSlot[MAX_SLOTS];
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    private final Biome[] rawBiomes = new Biome[RAW_CACHE_VOLUME];
    private final int[] rawBiomeEpoch = new int[RAW_CACHE_VOLUME];
    private int currentBiomeEpoch = 1;

    private int sectionX;
    private int sectionY;
    private int sectionZ;
    private int minX;
    private int minY;
    private int minZ;
    private int blendRadius;

    public void reset(SectionPos sectionPos, int blendRadius) {
        this.sectionX = sectionPos.x();
        this.sectionY = sectionPos.y();
        this.sectionZ = sectionPos.z();
        this.minX = sectionPos.minBlockX();
        this.minY = sectionPos.minBlockY();
        this.minZ = sectionPos.minBlockZ();
        this.blendRadius = Math.clamp(blendRadius, 0, MAX_BLEND_RADIUS);

        this.currentBiomeEpoch++;
        if (this.currentBiomeEpoch == 0) {
            Arrays.fill(this.rawBiomeEpoch, 0);
            this.currentBiomeEpoch = 1;
        }

        for (int i = 0; i < MAX_SLOTS; i++) {
            ResolverSlot slot = this.slots[i];
            if (slot != null) {
                slot.nextSection();
            }
        }
    }

    public int getBlockTint(ClientLevel level, @Nullable RenderSectionRegion region, BlockPos pos, ColorResolver resolver) {
        ResolverSlot slot = getOrCreateSlot(resolver);
        if (slot == null) {
            return level.getBlockTint(pos, resolver);
        }

        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();

        int relX = bx - this.minX;
        int relY = by - this.minY;
        int relZ = bz - this.minZ;

        if ((relX | relY | relZ) >= 0 && relX < SECTION_SIZE && relY < SECTION_SIZE && relZ < SECTION_SIZE) {
            if (this.blendRadius >= 2) {
                if (slot.sliceEpoch[relY] != slot.currentSectionEpoch) {
                    int r = this.blendRadius;
                    int rawDim = SECTION_SIZE + 2 * r;
                    int baseX = this.minX - r;
                    int baseZ = this.minZ - r;
                    int[] rawSlice = slot.rawSlice;
                    for (int rz = 0; rz < rawDim; rz++) {
                        int wz = baseZ + rz;
                        int rowOff = rz * rawDim;
                        for (int rx = 0; rx < rawDim; rx++) {
                            rawSlice[rowOff + rx] = getRawColor(level, region, slot, baseX + rx, by, wz);
                        }
                    }
                    blendTintSliceJava(
                            rawSlice,
                            slot.horizR,
                            slot.horizG,
                            slot.horizB,
                            slot.sectionColors,
                            relY << 8,
                            r
                    );
                    slot.sliceEpoch[relY] = slot.currentSectionEpoch;
                    return slot.sectionColors[(relY << 8) | (relZ << 4) | relX];
                } else {
                    return slot.sectionColors[(relY << 8) | (relZ << 4) | relX];
                }
            }
            int idx = (relY << 8) | (relZ << 4) | relX;
            if (slot.sectionEpoch[idx] == slot.currentSectionEpoch) {
                return slot.sectionColors[idx];
            }
            int color = computeBlendedColor(level, region, slot, bx, by, bz);
            slot.sectionColors[idx] = color;
            slot.sectionEpoch[idx] = slot.currentSectionEpoch;
            return color;
        }

        return computeBlendedColor(level, region, slot, bx, by, bz);
    }

    private static void blendTintSliceJava(
            int[] rawSlice,
            int[] horizR,
            int[] horizG,
            int[] horizB,
            int[] sectionColors,
            int outOffset,
            int r
    ) {
        int span = 2 * r + 1;
        int rawDim = SECTION_SIZE + 2 * r;
        for (int rz = 0; rz < rawDim; rz++) {
            int rowOff = rz * rawDim;
            int outRowOff = rz * SECTION_SIZE;
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            for (int rx = 0; rx < span; rx++) {
                int c = rawSlice[rowOff + rx];
                sumR += (c >>> 16) & 0xFF;
                sumG += (c >>> 8) & 0xFF;
                sumB += c & 0xFF;
            }
            horizR[outRowOff] = sumR;
            horizG[outRowOff] = sumG;
            horizB[outRowOff] = sumB;
            for (int ox = 1; ox < SECTION_SIZE; ox++) {
                int addC = rawSlice[rowOff + ox + span - 1];
                int subC = rawSlice[rowOff + ox - 1];
                sumR += ((addC >>> 16) & 0xFF) - ((subC >>> 16) & 0xFF);
                sumG += ((addC >>> 8) & 0xFF) - ((subC >>> 8) & 0xFF);
                sumB += (addC & 0xFF) - (subC & 0xFF);
                horizR[outRowOff + ox] = sumR;
                horizG[outRowOff + ox] = sumG;
                horizB[outRowOff + ox] = sumB;
            }
        }

        int area = span * span;
        for (int ox = 0; ox < SECTION_SIZE; ox++) {
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            for (int rz = 0; rz < span; rz++) {
                int hIdx = rz * SECTION_SIZE + ox;
                sumR += horizR[hIdx];
                sumG += horizG[hIdx];
                sumB += horizB[hIdx];
            }
            sectionColors[outOffset + ox] = 0xFF000000 | ((sumR / area) << 16) | ((sumG / area) << 8) | (sumB / area);
            for (int oz = 1; oz < SECTION_SIZE; oz++) {
                int addIdx = (oz + span - 1) * SECTION_SIZE + ox;
                int subIdx = (oz - 1) * SECTION_SIZE + ox;
                sumR += horizR[addIdx] - horizR[subIdx];
                sumG += horizG[addIdx] - horizG[subIdx];
                sumB += horizB[addIdx] - horizB[subIdx];
                sectionColors[outOffset + (oz << 4) + ox] =
                        0xFF000000 | ((sumR / area) << 16) | ((sumG / area) << 8) | (sumB / area);
            }
        }
    }

    private int computeBlendedColor(ClientLevel level, @Nullable RenderSectionRegion region, ResolverSlot slot, int bx, int by, int bz) {
        int r = this.blendRadius;
        if (r <= 0) {
            return getRawColor(level, region, slot, bx, by, bz);
        }

        int totalR = 0;
        int totalG = 0;
        int totalB = 0;
        int count = 0;

        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                int c = getRawColor(level, region, slot, bx + dx, by, bz + dz);
                totalR += (c >>> 16) & 0xFF;
                totalG += (c >>> 8) & 0xFF;
                totalB += c & 0xFF;
                count++;
            }
        }

        return 0xFF000000 | ((totalR / count) << 16) | ((totalG / count) << 8) | (totalB / count);
    }

    private int getRawColor(ClientLevel level, @Nullable RenderSectionRegion region, ResolverSlot slot, int x, int y, int z) {
        int sx = x - this.minX + MAX_BLEND_RADIUS;
        int sy = y - this.minY;
        int sz = z - this.minZ + MAX_BLEND_RADIUS;
        if ((sx | sy | sz) >= 0 && sx < MAX_SLICE_SIZE && sy < SECTION_SIZE && sz < MAX_SLICE_SIZE) {
            int idx = sy * MAX_SLICE_AREA + sz * MAX_SLICE_SIZE + sx;
            if (slot.rawEpoch[idx] == slot.currentSectionEpoch) {
                return slot.rawColors[idx];
            }
            Biome biome;
            if (this.rawBiomeEpoch[idx] == this.currentBiomeEpoch) {
                biome = this.rawBiomes[idx];
            } else {
                biome = resolveBiome(level, region, x, y, z);
                this.rawBiomes[idx] = biome;
                this.rawBiomeEpoch[idx] = this.currentBiomeEpoch;
            }
            int color = slot.resolveColor(biome, x, z);
            slot.rawColors[idx] = color;
            slot.rawEpoch[idx] = slot.currentSectionEpoch;
            return color;
        }

        Biome biome = resolveBiome(level, region, x, y, z);
        return slot.resolveColor(biome, x, z);
    }

    private Biome resolveBiome(ClientLevel level, @Nullable RenderSectionRegion region, int x, int y, int z) {
        if (region != null) {
            int secX = x >> 4;
            int secY = y >> 4;
            int secZ = z >> 4;
            if (Math.abs(secX - this.sectionX) <= 1
                    && Math.abs(secY - this.sectionY) <= 1
                    && Math.abs(secZ - this.sectionZ) <= 1) {
                SectionCopy copy = ((RenderSectionRegionAccessor) region).xeno$getSection(secX, secY, secZ);
                if (copy != null) {
                    XenoSectionCopyExtension ext = (XenoSectionCopyExtension) copy;
                    Biome single = ext.xeno$getSingleBiome();
                    if (single != null) {
                        return single;
                    }
                    PalettedContainerRO<Holder<Biome>> biomes = ext.xeno$getBiomes();
                    if (biomes != null) {
                        return biomes.get(x & 15, y & 15, z & 15).value();
                    }
                }
            }
        }
        return level.getBiome(this.scratchPos.set(x, y, z)).value();
    }

    private @Nullable ResolverSlot getOrCreateSlot(ColorResolver resolver) {
        for (int i = 0; i < MAX_SLOTS; i++) {
            ResolverSlot slot = this.slots[i];
            if (slot == null) {
                slot = new ResolverSlot(resolver);
                this.slots[i] = slot;
                return slot;
            }
            if (slot.resolver == resolver) {
                return slot;
            }
        }
        return null;
    }

    private static final class ResolverSlot {
        final ColorResolver resolver;
        final @Nullable Reference2IntOpenHashMap<Biome> biomeColorCache;
        final int[] sectionColors = new int[SECTION_VOLUME];
        final int[] sectionEpoch = new int[SECTION_VOLUME];
        final int[] rawColors = new int[RAW_CACHE_VOLUME];
        final int[] rawEpoch = new int[RAW_CACHE_VOLUME];
        final int[] sliceEpoch = new int[SECTION_SIZE];
        final int[] rawSlice = new int[MAX_SLICE_AREA];
        final int[] horizR = new int[MAX_SLICE_SIZE * SECTION_SIZE];
        final int[] horizG = new int[MAX_SLICE_SIZE * SECTION_SIZE];
        final int[] horizB = new int[MAX_SLICE_SIZE * SECTION_SIZE];
        int currentSectionEpoch = 1;

        ResolverSlot(ColorResolver resolver) {
            this.resolver = resolver;
            boolean positionIndependent = resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER
                    || resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER
                    || resolver == BiomeColors.WATER_COLOR_RESOLVER;
            if (positionIndependent) {
                this.biomeColorCache = new Reference2IntOpenHashMap<>(32);
                this.biomeColorCache.defaultReturnValue(Integer.MIN_VALUE);
            } else {
                this.biomeColorCache = null;
            }
        }

        int resolveColor(Biome biome, int x, int z) {
            if (this.biomeColorCache != null) {
                int cached = this.biomeColorCache.getInt(biome);
                if (cached != Integer.MIN_VALUE) {
                    return cached;
                }
                int computed = 0xFF000000 | this.resolver.getColor(biome, x, z);
                this.biomeColorCache.put(biome, computed);
                return computed;
            }
            return 0xFF000000 | this.resolver.getColor(biome, x, z);
        }

        void nextSection() {
            this.currentSectionEpoch++;
            if (this.currentSectionEpoch == 0) {
                Arrays.fill(this.sectionEpoch, 0);
                Arrays.fill(this.rawEpoch, 0);
                Arrays.fill(this.sliceEpoch, 0);
                this.currentSectionEpoch = 1;
            }
        }
    }
}
