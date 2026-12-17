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

import net.minecraft.client.gui.components.debugchart.TpsDebugChart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TpsDebugChart.class)
public abstract class XenoTpsDebugChartMixin {
    @Unique
    private static final String[] XENO_MS_CACHE = xeno$buildMsCache();

    @Unique
    private static final ThreadLocal<StringBuilder> XENO_SB =
            ThreadLocal.withInitial(() -> new StringBuilder(16));

    @Shadow
    private static double toMilliseconds(double nanos) {
        return 0.0;
    }

    @Unique
    private static String[] xeno$buildMsCache() {
        String[] cache = new String[201];
        for (int i = 0; i < cache.length; i++) {
            cache[i] = i + " ms";
        }
        return cache;
    }

    /**
     * @author ExodusCoder9
     * @reason toDisplayString
     */
    @Overwrite
    protected String toDisplayString(double sample) {
        int ms = (int) Math.round(toMilliseconds(sample));
        if (ms >= 0 && ms < XENO_MS_CACHE.length) {
            return XENO_MS_CACHE[ms];
        }
        StringBuilder sb = XENO_SB.get();
        sb.setLength(0);
        sb.append(ms).append(" ms");
        return sb.toString();
    }
}
