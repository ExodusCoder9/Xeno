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

package com.xeno.client.mixin.gui;

import com.xeno.client.common.render.gui.XenoScreenPositionExtension;
import com.xeno.client.common.render.gui.XenoScreenRectangleExtension;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ScreenRectangle.class)
public abstract class XenoScreenRectangleMixin implements XenoScreenRectangleExtension {
    @Shadow
    @Mutable
    @Final
    private ScreenPosition position;

    @Shadow
    @Mutable
    @Final
    private int width;

    @Shadow
    @Mutable
    @Final
    private int height;

    @Shadow
    public abstract int left();

    @Shadow
    public abstract int top();

    @Shadow
    public abstract int right();

    @Shadow
    public abstract int bottom();

    @Override
    public void xeno$setBounds(int x, int y, int width, int height) {
        ((XenoScreenPositionExtension) (Object) this.position).xeno$setPos(x, y);
        this.width = width;
        this.height = height;
    }

    /**
     * @author ExodusCoder9
     * @reason transformMaxBounds
     */
    @Overwrite
    public ScreenRectangle transformMaxBounds(Matrix3x2fc pose) {
        float x0 = this.left();
        float y0 = this.top();
        float x1 = this.right();
        float y1 = this.bottom();
        float m00 = pose.m00();
        float m01 = pose.m01();
        float m10 = pose.m10();
        float m11 = pose.m11();
        float m20 = pose.m20();
        float m21 = pose.m21();
        float ax = m00 * x0 + m10 * y0 + m20;
        float ay = m01 * x0 + m11 * y0 + m21;
        float bx = m00 * x1 + m10 * y0 + m20;
        float by = m01 * x1 + m11 * y0 + m21;
        float cx = m00 * x0 + m10 * y1 + m20;
        float cy = m01 * x0 + m11 * y1 + m21;
        float dx = m00 * x1 + m10 * y1 + m20;
        float dy = m01 * x1 + m11 * y1 + m21;
        float minX = Math.min(Math.min(ax, cx), Math.min(bx, dx));
        float maxX = Math.max(Math.max(ax, cx), Math.max(bx, dx));
        float minY = Math.min(Math.min(ay, cy), Math.min(by, dy));
        float maxY = Math.max(Math.max(ay, cy), Math.max(by, dy));
        return new ScreenRectangle(
                Mth.floor(minX),
                Mth.floor(minY),
                Mth.ceil(maxX - minX),
                Mth.ceil(maxY - minY)
        );
    }
}
