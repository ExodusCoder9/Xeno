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

package com.xeno.client.common.render.texture;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;

public interface XenoSectionResultsExtension {
    int @Nullable [] xeno$getFacingRanges(ChunkSectionLayer layer);

    void xeno$setFacingRanges(ChunkSectionLayer layer, int @Nullable [] ranges);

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
}
