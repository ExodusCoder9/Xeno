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

package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.texture.XenoSectionResultsExtension;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionCompiler.Results.class)
public abstract class XenoSectionResultsMixin implements XenoSectionResultsExtension {
    @Unique
    private int @Nullable [] @Nullable [] xeno$facingRanges;

    @Unique
    private long @Nullable [] xeno$directionalMasks;

    @Unique
    private boolean xeno$hasTightBounds;

    @Unique
    private float xeno$minX, xeno$minY, xeno$minZ;

    @Unique
    private float xeno$maxX, xeno$maxY, xeno$maxZ;

    @Unique
    private TextureAtlasSprite @Nullable [] xeno$animatedSprites;

    @Unique
    private int xeno$extendedColorsMask;

    @Unique
    private static final int LAYER_COUNT = ChunkSectionLayer.values().length;

    @Unique
    private boolean xeno$needsTranslucentResort = true;

    @Override
    public int @Nullable [] xeno$getFacingRanges(ChunkSectionLayer layer) {
        return this.xeno$facingRanges != null ? this.xeno$facingRanges[layer.ordinal()] : null;
    }

    @Override
    public void xeno$setFacingRanges(ChunkSectionLayer layer, int @Nullable [] ranges) {
        if (ranges == null) {
            return;
        }
        if (this.xeno$facingRanges == null) {
            this.xeno$facingRanges = new int[LAYER_COUNT][];
        }
        this.xeno$facingRanges[layer.ordinal()] = ranges;
    }

    @Override
    public void xeno$clearFacingRanges(ChunkSectionLayer layer) {
        if (this.xeno$facingRanges != null) {
            this.xeno$facingRanges[layer.ordinal()] = null;
        }
    }

    @Override
    public long @Nullable [] xeno$getDirectionalMasks() {
        return this.xeno$directionalMasks;
    }

    @Override
    public void xeno$setDirectionalMasks(long @Nullable [] masks) {
        this.xeno$directionalMasks = masks;
    }

    @Override
    public boolean xeno$hasTightBounds() {
        return this.xeno$hasTightBounds;
    }

    @Override
    public void xeno$setTightBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        this.xeno$hasTightBounds = true;
        this.xeno$minX = minX;
        this.xeno$minY = minY;
        this.xeno$minZ = minZ;
        this.xeno$maxX = maxX;
        this.xeno$maxY = maxY;
        this.xeno$maxZ = maxZ;
    }

    @Override
    public float xeno$minX() {
        return this.xeno$minX;
    }

    @Override
    public float xeno$minY() {
        return this.xeno$minY;
    }

    @Override
    public float xeno$minZ() {
        return this.xeno$minZ;
    }

    @Override
    public float xeno$maxX() {
        return this.xeno$maxX;
    }

    @Override
    public float xeno$maxY() {
        return this.xeno$maxY;
    }

    @Override
    public float xeno$maxZ() {
        return this.xeno$maxZ;
    }

    @Override
    public TextureAtlasSprite @Nullable [] xeno$getAnimatedSprites() {
        return this.xeno$animatedSprites;
    }

    @Override
    public void xeno$setAnimatedSprites(TextureAtlasSprite @Nullable [] sprites) {
        this.xeno$animatedSprites = sprites;
    }

    @Override
    public int xeno$getExtendedColorsMask() {
        return this.xeno$extendedColorsMask;
    }

    @Override
    public void xeno$setExtendedColorsMask(int mask) {
        this.xeno$extendedColorsMask = mask;
    }

    @Override
    public boolean xeno$needsTranslucentResort() {
        return this.xeno$needsTranslucentResort;
    }

    @Override
    public void xeno$setNeedsTranslucentResort(boolean needsResort) {
        this.xeno$needsTranslucentResort = needsResort;
    }
}
