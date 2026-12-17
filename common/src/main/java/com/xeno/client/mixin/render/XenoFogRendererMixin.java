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

import com.xeno.client.common.render.culling.XenoFogState;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class XenoFogRendererMixin {
    @Shadow
    private static boolean fogEnabled;

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void xeno$captureFogState(CallbackInfoReturnable<FogData> cir) {
        FogData data = cir.getReturnValue();
        if (data != null && fogEnabled) {
            boolean envTighter = data.environmentalEnd < data.renderDistanceEnd;
            float end = envTighter ? data.environmentalEnd : data.renderDistanceEnd;
            XenoFogState.update(true, end, envTighter);
        } else {
            XenoFogState.update(false, Float.POSITIVE_INFINITY, false);
        }
    }
}
