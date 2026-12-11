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

package com.xeno.client.common.render.chunk;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceFeatures;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.DeviceLimits;
import org.jspecify.annotations.Nullable;

public enum XenoDrawBackend {
    VK_MULTIDRAW,
    GL_MULTIDRAW,
    VK_INDIRECT,
    VANILLA_FALLBACK;

    private static volatile @Nullable XenoDrawBackend activeBackend;
    public static XenoDrawBackend getActiveBackend() {
        XenoDrawBackend cached = activeBackend;
        if (cached != null) {
            return cached;
        }
        XenoDrawBackend selected = chooseBackend();
        activeBackend = selected;
        return selected;
    }

    private static XenoDrawBackend chooseBackend() {
        DeviceInfo info = RenderSystem.getDevice().getDeviceInfo();
        DeviceFeatures features = info.features();
        DeviceLimits limits = info.limits();

        if (!features.shaderDrawParameters()) {
            return VANILLA_FALLBACK;
        }
        if (features.multiDrawDirectInterleaved() && limits.maxMultiDrawDirectInterleavedDrawCount() > 0) {
            return VK_MULTIDRAW;
        }
        if (features.multiDrawDirectSeparate()) {
            return GL_MULTIDRAW;
        }
        if (features.multiDrawIndirect() && limits.maxDrawIndirectDrawCount() > 0) {
            return VK_INDIRECT;
        }
        return VANILLA_FALLBACK;
    }

    public @Nullable String getDebugName() {
        return switch (this) {
            case VK_MULTIDRAW -> "ext_multidraw (Xeno)";
            case GL_MULTIDRAW -> "gl_multidraw (Xeno)";
            case VK_INDIRECT -> "indirect (Xeno)";
            case VANILLA_FALLBACK -> null;
        };
    }
}
