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

package com.xeno.client.mixin;

import com.xeno.fabric.client.render.frapi.XenoRenderer;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.impl.client.renderer.RendererManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(value = RendererManager.class, remap = false)
public abstract class XenoRendererManagerMixin {
    /**
     * @author ExodusCoder9
     * @reason getRenderer
     */
    @Overwrite
    public static Renderer getRenderer() {
        return XenoRenderer.INSTANCE;
    }

    /**
     * @author ExodusCoder9
     * @reason registerRenderer
     */
    @Overwrite
    public static void registerRenderer(Renderer renderer) {
    }
}
