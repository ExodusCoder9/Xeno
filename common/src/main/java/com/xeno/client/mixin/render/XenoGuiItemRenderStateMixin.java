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

package com.xeno.client.mixin.render;

import com.xeno.client.common.render.gui.XenoGuiFramePool;
import com.xeno.client.common.render.gui.XenoGuiItemRenderStateExtension;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiItemRenderState.class)
public abstract class XenoGuiItemRenderStateMixin implements XenoGuiItemRenderStateExtension {
    @Shadow @Final @Mutable private Matrix3x2f pose;
    @Shadow @Final @Mutable private TrackingItemStackRenderState itemStackRenderState;
    @Shadow @Final @Mutable private int x;
    @Shadow @Final @Mutable private int y;
    @Shadow @Final @Mutable private @Nullable ScreenRectangle scissorArea;
    @Shadow @Final @Mutable private @Nullable ScreenRectangle oversizedItemBounds;
    @Shadow @Final @Mutable private @Nullable ScreenRectangle bounds;

    @Shadow
    protected abstract @Nullable ScreenRectangle calculateOversizedItemBounds();

    @Shadow
    protected abstract @Nullable ScreenRectangle calculateBounds(@Nullable ScreenRectangle itemBounds);

    @Override
    public void xeno$resetItemState(
            Matrix3x2f pose,
            TrackingItemStackRenderState itemStackRenderState,
            int x,
            int y,
            @Nullable ScreenRectangle scissorArea
    ) {
        this.pose = pose;
        this.itemStackRenderState = itemStackRenderState;
        this.x = x;
        this.y = y;
        this.scissorArea = scissorArea;
        this.oversizedItemBounds = itemStackRenderState.isOversizedInGui() ? this.calculateOversizedItemBounds() : null;
        ScreenRectangle itemBounds = this.oversizedItemBounds != null
                ? this.oversizedItemBounds
                : XenoGuiFramePool.get().acquireRect(x, y, 16, 16);
        this.bounds = this.calculateBounds(itemBounds);
    }

    @Override
    public void xeno$clearRefs() {
        if (this.itemStackRenderState != null) {
            this.itemStackRenderState.clear();
        }
        this.pose = null;
        this.itemStackRenderState = null;
        this.scissorArea = null;
        this.oversizedItemBounds = null;
        this.bounds = null;
    }
}
