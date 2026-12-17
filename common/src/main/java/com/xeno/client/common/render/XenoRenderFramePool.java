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

package com.xeno.client.common.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Function;

public final class XenoRenderFramePool {
    private static final ThreadLocal<XenoRenderFramePool> LOCAL =
            ThreadLocal.withInitial(XenoRenderFramePool::new);

    private final ArrayList<PreparedRenderType> preparedRenderTypes = new ArrayList<>(64);
    private int preparedRenderTypeCursor = 0;

    private final ArrayList<BitSet> frameGraphBitSets = new ArrayList<>(64);
    private int frameGraphBitSetCursor = 0;

    private final ArrayList<ArrayList<?>> frameGraphArrayLists = new ArrayList<>(64);
    private int frameGraphArrayListCursor = 0;

    private XenoRenderFramePool() {
    }

    public static XenoRenderFramePool get() {
        return LOCAL.get();
    }

    public @Nullable PreparedRenderType pollPreparedRenderType(
            String name,
            Function<OitStage, RenderPipeline> pipelineProvider,
            GpuBufferSlice dynamicTransforms,
            List<PreparedRenderType.Texture> textures
    ) {
        if (this.preparedRenderTypeCursor < this.preparedRenderTypes.size()) {
            PreparedRenderType rt = this.preparedRenderTypes.get(this.preparedRenderTypeCursor++);
            ((XenoPreparedRenderTypeExtension) (Object) rt).xeno$set(
                    name, pipelineProvider, dynamicTransforms, textures
            );
            return rt;
        }
        return null;
    }

    public void registerPreparedRenderType(PreparedRenderType rt) {
        this.preparedRenderTypes.add(rt);
        this.preparedRenderTypeCursor++;
    }

    public BitSet borrowBitSet() {
        if (this.frameGraphBitSetCursor < this.frameGraphBitSets.size()) {
            BitSet bs = this.frameGraphBitSets.get(this.frameGraphBitSetCursor++);
            bs.clear();
            return bs;
        }
        BitSet bs = new BitSet();
        this.frameGraphBitSets.add(bs);
        this.frameGraphBitSetCursor++;
        return bs;
    }

    @SuppressWarnings("unchecked")
    public <T> ArrayList<T> borrowArrayList() {
        if (this.frameGraphArrayListCursor < this.frameGraphArrayLists.size()) {
            ArrayList<T> list = (ArrayList<T>) this.frameGraphArrayLists.get(this.frameGraphArrayListCursor++);
            list.clear();
            return list;
        }
        ArrayList<T> list = new ArrayList<>(8);
        this.frameGraphArrayLists.add(list);
        this.frameGraphArrayListCursor++;
        return list;
    }

    public void reset() {
        int used = Math.min(this.preparedRenderTypeCursor, this.preparedRenderTypes.size());
        for (int i = 0; i < used; i++) {
            ((XenoPreparedRenderTypeExtension) (Object) this.preparedRenderTypes.get(i)).xeno$clearRefs();
        }
        this.preparedRenderTypeCursor = 0;

        this.frameGraphBitSetCursor = 0;

        int usedLists = Math.min(this.frameGraphArrayListCursor, this.frameGraphArrayLists.size());
        for (int i = 0; i < usedLists; i++) {
            this.frameGraphArrayLists.get(i).clear();
        }
        this.frameGraphArrayListCursor = 0;
    }
}
