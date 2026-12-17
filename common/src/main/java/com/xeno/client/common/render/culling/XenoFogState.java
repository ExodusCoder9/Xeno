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

package com.xeno.client.common.render.culling;

public final class XenoFogState {
    private static volatile boolean fogEnabled = true;
    private static volatile float activeFogEnd = Float.POSITIVE_INFINITY;
    private static volatile boolean activeFogSpherical = false;

    private XenoFogState() {
    }

    public static void update(boolean enabled, float endDistance, boolean spherical) {
        fogEnabled = enabled;
        activeFogEnd = endDistance;
        activeFogSpherical = spherical;
    }

    public static boolean isFogEnabled() {
        return fogEnabled;
    }

    public static float getActiveFogEnd() {
        return activeFogEnd;
    }

    public static boolean isActiveFogSpherical() {
        return activeFogSpherical;
    }
}
