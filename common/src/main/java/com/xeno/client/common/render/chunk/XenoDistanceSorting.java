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

package com.xeno.client.common.render.chunk;

import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.jspecify.annotations.NonNull;

public record XenoDistanceSorting(float camX, float camY, float camZ) implements VertexSorting {
    @Override
    public int @NonNull [] sort(@NonNull CompactVectorArray points) {
        final int count = points.size();
        if (count <= 1) {
            final int[] result = new int[count];
            if (count == 1) {
                result[0] = 0;
            }
            return result;
        }

        final int[] indices = new int[count];
        XenoTranslucentQuadSorter.sortDistanceIndices(points.contents, count, this.camX, this.camY, this.camZ, indices);
        return indices;
    }
}
