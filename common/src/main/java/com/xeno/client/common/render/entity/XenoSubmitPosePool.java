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

package com.xeno.client.common.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;

import java.util.ArrayList;

public final class XenoSubmitPosePool{
    private static final int MAX_POOLED = 8192;
    private static final ArrayList<PoseStack.Pose> POOL = new ArrayList<>(256);
    private static int cursor = 0;

    private XenoSubmitPosePool() {
    }

    public static  PoseStack.Pose obtain(PoseStack.Pose src) {
        int idx = cursor++;
        if (idx < POOL.size()) {
            PoseStack.Pose pose = POOL.get(idx);
            pose.set(src);
            return pose;
        }
        PoseStack.Pose pose = new PoseStack.Pose();
        pose.set(src);
        if (POOL.size() < MAX_POOLED) {
            POOL.add(pose);
        }
        return pose;
    }

    public static void reset() {
        cursor = 0;
    }
}
