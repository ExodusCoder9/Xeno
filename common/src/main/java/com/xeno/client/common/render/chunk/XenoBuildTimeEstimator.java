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

public final class XenoBuildTimeEstimator {
    private static final long MIN_FRAME_NS = 1_000_000L;
    private static final long MAX_FRAME_NS = 50_000_000L;
    private static final long MIN_TASK_NS = 50_000L;
    private static final long MAX_TASK_NS = 20_000_000L;

    private static volatile long avgFrameNs = 16_666_667L;
    private static volatile long avgInitialBuildNs = 2_000_000L;
    private static volatile long avgRecompileNs = 1_000_000L;
    private static volatile long avgUploadNs = 200_000L;
    private static volatile long lastUploadNs = 0L;

    private XenoBuildTimeEstimator() {
    }

    public static void recordFrameDuration(long durationNs) {
        if (durationNs <= 0L) {
            return;
        }
        long clamped = Math.clamp(durationNs, MIN_FRAME_NS, MAX_FRAME_NS);
        long prev = avgFrameNs;
        avgFrameNs = (prev * 7L + clamped) >>> 3;
    }

    public static void recordTaskDuration(boolean recompile, long durationNs) {
        if (durationNs <= 0L) {
            return;
        }
        long clamped = Math.clamp(durationNs, MIN_TASK_NS, MAX_TASK_NS);
        if (recompile) {
            long prev = avgRecompileNs;
            avgRecompileNs = (prev * 15L + clamped) >>> 4;
        } else {
            long prev = avgInitialBuildNs;
            avgInitialBuildNs = (prev * 15L + clamped) >>> 4;
        }
    }

    public static void recordUploadDuration(long durationNs) {
        if (durationNs <= 0L) {
            return;
        }
        lastUploadNs = durationNs;
        long clamped = Math.clamp(durationNs, 10_000L, MAX_FRAME_NS);
        long prev = avgUploadNs;
        avgUploadNs = (prev * 7L + clamped) >>> 3;
    }

    public static long getUploadDurationBudgetNs() {
        return Math.max(500_000L, avgFrameNs >> 2);
    }

    public static boolean isUploadOverBudget() {
        long budget = getUploadDurationBudgetNs();
        return lastUploadNs > budget * 2L || avgUploadNs > budget;
    }

    public static long estimateTaskDuration(boolean recompile) {
        return recompile ? avgRecompileNs : avgInitialBuildNs;
    }

    public static long getMaxWorkerBacklogNs(int threadCount) {
        return Math.max(1, threadCount) * avgFrameNs * 2L;
    }
}
