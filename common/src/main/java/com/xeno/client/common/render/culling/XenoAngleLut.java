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

public final class XenoAngleLut {
    static final int ANGLE_BITS = 10;
    static final int ANGLE_MASK = (1 << ANGLE_BITS) - 1;
    static final long ANGLES_MIN_MASK =
            (long) ANGLE_MASK * (1L | (1L << (ANGLE_BITS * 2)) | (1L << (ANGLE_BITS * 4)));
    static final long ANGLES_MAX_MASK =
            (long) ANGLE_MASK * ((1L << ANGLE_BITS) | (1L << (ANGLE_BITS * 3)) | (1L << (ANGLE_BITS * 5)));
    private static final long LANE_MSB = 1L << (ANGLE_BITS - 1);
    static final long LANE_MSB_MASK = (LANE_MSB)
            | (LANE_MSB << ANGLE_BITS)
            | (LANE_MSB << (ANGLE_BITS * 2))
            | (LANE_MSB << (ANGLE_BITS * 3))
            | (LANE_MSB << (ANGLE_BITS * 4))
            | (LANE_MSB << (ANGLE_BITS * 5));
    static final long LANE_NON_MSB_MASK = ((1L << (ANGLE_BITS * 6)) - 1L) ^ LANE_MSB_MASK;
    static final int LUT_DIM = 64;
    static final int LUT_SHIFT = 6;
    static final int[] ANGLE_LUT = new int[LUT_DIM * LUT_DIM];

    static {
        for (int run = 0; run < LUT_DIM; run++) {
            for (int rise = 0; rise < LUT_DIM; rise++) {
                double minAngle = Math.atan2(rise - 1, run + 1);
                double maxAngle = Math.atan2(rise + 1, run - 1);
                int minQuant = (int) Math.floor(Math.max(0.0, minAngle) * (ANGLE_MASK / (Math.PI / 2.0)));
                int maxQuant = Math.min(ANGLE_MASK, (int) Math.ceil(Math.min(Math.PI / 2.0, maxAngle) * (ANGLE_MASK / (Math.PI / 2.0))));
                ANGLE_LUT[rise + (run << LUT_SHIFT)] = (minQuant & ANGLE_MASK) | ((maxQuant & ANGLE_MASK) << ANGLE_BITS);
            }
        }
    }

    private XenoAngleLut() {
    }
}
