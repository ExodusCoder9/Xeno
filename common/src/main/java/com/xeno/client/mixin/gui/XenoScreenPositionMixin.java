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
import net.minecraft.client.gui.navigation.ScreenPosition;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ScreenPosition.class)
public abstract class XenoScreenPositionMixin implements XenoScreenPositionExtension {
    @Shadow
    @Mutable
    @Final
    private int x;

    @Shadow
    @Mutable
    @Final
    private int y;

    @Override
    public void xeno$setPos(int x, int y) {
        this.x = x;
        this.y = y;
    }
}
