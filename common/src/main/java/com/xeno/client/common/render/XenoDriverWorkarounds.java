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

package com.xeno.client.common.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.device.DeviceInfo;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class XenoDriverWorkarounds {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int MESA_MULTIDRAW_ID_BATCH_LIMIT = 450;
    private static final Pattern MESA_VERSION_PATTERN = Pattern.compile("mesa\\s+(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    public record HardwareInfo(
        String backendName,
        String deviceName,
        String vendorName,
        String driverInfo,
        boolean openGl,
        boolean mesa,
        boolean intel,
        boolean zink,
        int mesaMajor,
        int mesaMinor,
        int mesaPatch
    ) {
        /**
         * Mesa's u_threaded_context (used by both Iris and Zink) splits large multi draws across
         * TC_SLOTS_PER_BATCH (1536 slots) in tc_draw_multi / tc_draw_user_indices_multi without
         * keeping drawid_offset, and inline_vbs hardcodes drawid_offset = 0.
         * Confirmed on Mesa 26.3.2 (affecting both iris and zink on OpenGL).
         */
        public boolean hasMesaMultiDrawIdSplitBug() {
            if (!this.openGl || !this.mesa) {
                return false;
            }
            if (this.mesaMajor < 0) {
                return true;
            }
            return this.mesaMajor < 26 || (this.mesaMajor == 26 && this.mesaMinor <= 3);
        }
    }

    private static volatile @Nullable HardwareInfo cachedInfo;

    public static HardwareInfo getHardwareInfo() {
        HardwareInfo info = cachedInfo;
        if (info != null) {
            return info;
        }
        DeviceInfo deviceInfo = RenderSystem.getDevice().getDeviceInfo();
        HardwareInfo detected = detect(deviceInfo);
        if (detected.hasMesaMultiDrawIdSplitBug()) {
            LOGGER.info(
                "[Xeno] Detected {} on {} ({}). Applying Mesa u_threaded_context tc_draw_multi gl_DrawID split workaround (maxBatchDraws={}, glFlush before multi-draw batches).",
                detected.backendName(),
                detected.deviceName(),
                detected.driverInfo(),
                MESA_MULTIDRAW_ID_BATCH_LIMIT
            );
        }
        cachedInfo = detected;
        return detected;
    }

    public static int getGlMultiDrawBatchLimit() {
        return getHardwareInfo().hasMesaMultiDrawIdSplitBug()
            ? MESA_MULTIDRAW_ID_BATCH_LIMIT
            : Integer.MAX_VALUE;
    }

    private static HardwareInfo detect(DeviceInfo deviceInfo) {
        String backendName = safe(deviceInfo.backendName());
        String deviceName = safe(deviceInfo.name());
        String vendorName = safe(deviceInfo.vendorName());
        String driverInfo = safe(deviceInfo.driverInfo());

        String deviceLower = deviceName.toLowerCase(Locale.ROOT);
        String vendorLower = vendorName.toLowerCase(Locale.ROOT);
        String driverLower = driverInfo.toLowerCase(Locale.ROOT);

        boolean openGl = "opengl".equalsIgnoreCase(backendName);
        boolean mesa = driverLower.contains("mesa") || deviceLower.contains("mesa");
        boolean intel = vendorLower.contains("intel") || deviceLower.contains("intel");
        boolean zink = deviceLower.contains("zink");

        int mesaMajor = -1;
        int mesaMinor = -1;
        int mesaPatch = -1;
        if (mesa) {
            Matcher matcher = MESA_VERSION_PATTERN.matcher(driverLower);
            if (!matcher.find()) {
                matcher = MESA_VERSION_PATTERN.matcher(deviceLower);
                if (matcher.find()) {
                    mesaMajor = parseInt(matcher.group(1));
                    mesaMinor = parseInt(matcher.group(2));
                    mesaPatch = matcher.group(3) != null ? parseInt(matcher.group(3)) : 0;
                }
            } else {
                mesaMajor = parseInt(matcher.group(1));
                mesaMinor = parseInt(matcher.group(2));
                mesaPatch = matcher.group(3) != null ? parseInt(matcher.group(3)) : 0;
            }
        }

        return new HardwareInfo(
            backendName,
            deviceName,
            vendorName,
            driverInfo,
            openGl,
            mesa,
            intel,
            zink,
            mesaMajor,
            mesaMinor,
            mesaPatch
        );
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String safe(@Nullable String value) {
        return value != null ? value : "";
    }

    private XenoDriverWorkarounds() {
    }
}
