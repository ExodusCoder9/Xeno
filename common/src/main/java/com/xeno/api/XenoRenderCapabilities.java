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

package com.xeno.api;

import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.render.chunk.XenoDrawBackend;
import org.jspecify.annotations.Nullable;

public final class XenoRenderCapabilities {
    public enum DrawBackend {
        VK_MULTIDRAW,
        GL_MULTIDRAW,
        VK_INDIRECT,
        VANILLA_FALLBACK
    }

    private XenoRenderCapabilities() {
    }

    public static DrawBackend getDrawBackend() {
        return switch (XenoDrawBackend.getActiveBackend()) {
            case VK_MULTIDRAW -> DrawBackend.VK_MULTIDRAW;
            case GL_MULTIDRAW -> DrawBackend.GL_MULTIDRAW;
            case VK_INDIRECT -> DrawBackend.VK_INDIRECT;
            case VANILLA_FALLBACK -> DrawBackend.VANILLA_FALLBACK;
        };
    }

    public static boolean isDrawIdMultiDrawActive() {
        return XenoDrawBackend.getActiveBackend() != XenoDrawBackend.VANILLA_FALLBACK;
    }

    public static @Nullable String getActiveBackendName() {
        return XenoDrawBackend.getActiveBackend().getDebugName();
    }

    public static boolean isAnimationCullingEnabled() {
        return XenoConfig.isAnimationCulling();
    }

    public static boolean isParticleCullingEnabled() {
        return XenoConfig.isParticleCulling();
    }

    public static boolean isParticleBatchingEnabled() {
        return XenoConfig.isParticleBatching();
    }
}
