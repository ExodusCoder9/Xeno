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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RendererManager.class, remap = false)
public abstract class XenoRendererManagerMixin {
    @Inject(method = "getRenderer", at = @At("HEAD"), cancellable = true)
    private static void xeno$getRenderer(CallbackInfoReturnable<Renderer> cir) {
        cir.setReturnValue(XenoRenderer.INSTANCE);
    }

    @Inject(method = "registerRenderer", at = @At("HEAD"), cancellable = true)
    private static void xeno$ignoreRegisterRenderer(Renderer renderer, CallbackInfo ci) {
        ci.cancel();
    }
}
