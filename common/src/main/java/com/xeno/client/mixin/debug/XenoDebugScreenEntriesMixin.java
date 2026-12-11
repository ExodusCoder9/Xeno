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

package com.xeno.client.mixin.debug;

import com.xeno.client.common.debug.XenoDebugEntry;
import com.xeno.client.common.debug.XenoFpsPercentilesEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugScreenEntries.class)
public abstract class XenoDebugScreenEntriesMixin {
    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void xeno$registerDebugEntries(WritableRegistry<DebugScreenEntry> registry, CallbackInfo ci) {
        Registry.register(registry, XenoDebugEntry.DEBUG_ENTRY_FULL_KEY, new XenoDebugEntry(true));
        Registry.register(registry, XenoDebugEntry.DEBUG_ENTRY_REDUCED_KEY, new XenoDebugEntry(false));
        Registry.register(registry, XenoDebugEntry.FPS_PERCENTILES_KEY, new XenoFpsPercentilesEntry());
    }
}
