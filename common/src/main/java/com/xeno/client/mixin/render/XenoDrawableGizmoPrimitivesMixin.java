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

import com.xeno.client.common.render.XenoDrawableGizmoPrimitivesExtension;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DrawableGizmoPrimitives.class)
public abstract class XenoDrawableGizmoPrimitivesMixin implements XenoDrawableGizmoPrimitivesExtension {
    @Shadow @Final private DrawableGizmoPrimitives.Group opaque;
    @Shadow @Final private DrawableGizmoPrimitives.Group translucent;
    @Shadow private boolean isEmpty;

    @Override
    public void xeno$reset() {
        if (this.isEmpty) {
            return;
        }
        xeno$clearGroup(this.opaque);
        xeno$clearGroup(this.translucent);
        this.isEmpty = true;
    }

    @Unique
    private static void xeno$clearGroup(DrawableGizmoPrimitives.Group group) {
        if (!group.lines().isEmpty()) {
            group.lines().clear();
        }
        if (!group.quads().isEmpty()) {
            group.quads().clear();
        }
        if (!group.triangleFans().isEmpty()) {
            group.triangleFans().clear();
        }
        if (!group.texts().isEmpty()) {
            group.texts().clear();
        }
        if (!group.points().isEmpty()) {
            group.points().clear();
        }
    }
}
