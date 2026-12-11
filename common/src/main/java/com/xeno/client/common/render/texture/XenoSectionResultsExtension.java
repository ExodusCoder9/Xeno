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

package com.xeno.client.common.render.texture;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;

public interface XenoSectionResultsExtension {
    int @Nullable [] xeno$getFacingRanges(ChunkSectionLayer layer);

    void xeno$setFacingRanges(ChunkSectionLayer layer, int @Nullable [] ranges);

    void xeno$clearFacingRanges(ChunkSectionLayer layer);

    long @Nullable [] xeno$getDirectionalMasks();

    void xeno$setDirectionalMasks(long @Nullable [] masks);

    boolean xeno$hasTightBounds();

    void xeno$setTightBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ);

    float xeno$minX();

    float xeno$minY();

    float xeno$minZ();

    float xeno$maxX();

    float xeno$maxY();

    float xeno$maxZ();

    TextureAtlasSprite @Nullable [] xeno$getAnimatedSprites();

    void xeno$setAnimatedSprites(TextureAtlasSprite @Nullable [] sprites);

    int xeno$getExtendedColorsMask();

    void xeno$setExtendedColorsMask(int mask);

    boolean xeno$needsTranslucentResort();

    void xeno$setNeedsTranslucentResort(boolean needsResort);
}
