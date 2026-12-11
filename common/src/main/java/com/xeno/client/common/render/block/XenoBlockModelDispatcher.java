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
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Function;

@FunctionalInterface
public interface XenoBlockModelDispatcher {
    XenoBlockModelDispatcher DEFAULT = (output, _, x, y, z, region, pos, blockState, model, seed, blockRenderer, _) ->
        blockRenderer.emit(output, x, y, z, region, pos, blockState, model, seed);

    void tesselate(
        BlockQuadOutput output,
        boolean forceOpaque,
        float x, float y, float z,
        BlockAndTintGetter region,
        BlockPos pos,
        BlockState blockState,
        BlockStateModel model,
        long seed,
        XenoModelRenderer blockRenderer,
        Function<ChunkSectionLayer, XenoSectionLayerBuffer> sinkProvider
    );
}
