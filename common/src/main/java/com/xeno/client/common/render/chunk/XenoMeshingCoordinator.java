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

import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class XenoMeshingCoordinator {
    private static final double NEARBY_REBUILD_DISTANCE_SQR = 256.0;

    private static boolean frameActive;
    private static long lastFrameNanos;
    private static @Nullable SectionRenderDispatcher activeDispatcher;
    private static Vec3 activeCameraPos = Vec3.ZERO;
    private static boolean deferOneFrame = true;
    private static PrioritizeChunkUpdates activePrioritizeMode = PrioritizeChunkUpdates.PLAYER_AFFECTED;

    private static boolean hasCurrentSection;
    private static long currentSectionNode;
    private static boolean currentPlayerChanged;
    private static boolean hasCurrentSort;

    private static @Nullable XenoCompileBatch activeDeadlineBatch;
    private static @Nullable XenoCompileBatch nextFrameBatch;
    private static @Nullable XenoCompileBatch pendingLastFrameBatch;

    private static long extractBudgetNs;
    private static int extractFloorRemaining;
    private static boolean lastDirtyFromPlayer;
    private static volatile float camFwdX;
    private static volatile float camFwdY;
    private static volatile float camFwdZ = 1.0F;

    private XenoMeshingCoordinator() {
    }

    public static void beginFrameCompile(
            @Nullable SectionRenderDispatcher dispatcher,
            Vec3 cameraPos,
            PrioritizeChunkUpdates prioritizeMode
    ) {
        long now = System.nanoTime();
        if (lastFrameNanos != 0L) {
            XenoBuildTimeEstimator.recordFrameDuration(now - lastFrameNanos);
        }
        lastFrameNanos = now;

        if (dispatcher != activeDispatcher) {
            clearPendingBatches();
            activeDispatcher = dispatcher;
        }

        frameActive = true;
        activeCameraPos = cameraPos != null ? cameraPos : Vec3.ZERO;
        activePrioritizeMode = prioritizeMode != null ? prioritizeMode : PrioritizeChunkUpdates.PLAYER_AFFECTED;
        deferOneFrame = activePrioritizeMode != PrioritizeChunkUpdates.NONE;

        hasCurrentSection = false;
        currentPlayerChanged = false;
        hasCurrentSort = false;

        activeDeadlineBatch = pendingLastFrameBatch;
        pendingLastFrameBatch = null;
        if (activeDeadlineBatch == null) {
            activeDeadlineBatch = new XenoCompileBatch();
        }
        nextFrameBatch = new XenoCompileBatch();
    }

    public static void recordCurrentSectionUpdate(long sectionNode, boolean playerChanged) {
        hasCurrentSection = true;
        currentSectionNode = sectionNode;
        currentPlayerChanged = playerChanged;
    }

    public static void recordCurrentSortUpdate() {
        hasCurrentSort = true;
    }

    public static void clearCurrentSortUpdate() {
        hasCurrentSort = false;
    }

    public static void onTaskScheduled(
            SectionRenderDispatcher.RenderSection.SectionTask task,
            SectionRenderDispatcher dispatcher
    ) {
        XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
        ext.xeno$setEstimatedDurationNs(XenoBuildTimeEstimator.estimateTaskDuration(task.isRecompile()));

        if (!frameActive || dispatcher != activeDispatcher) {
            return;
        }

        if (hasCurrentSort) {
            hasCurrentSort = false;
            ext.xeno$setImportant(true);
            if (deferOneFrame) {
                if (nextFrameBatch == null) {
                    nextFrameBatch = new XenoCompileBatch();
                }
                nextFrameBatch.addTask(task);
            }
            return;
        }

        if (!hasCurrentSection) {
            return;
        }

        boolean playerChanged = currentPlayerChanged;
        long sectionNode = currentSectionNode;
        hasCurrentSection = false;
        currentPlayerChanged = false;

        if (!playerChanged || activePrioritizeMode == PrioritizeChunkUpdates.NONE) {
            return;
        }

        if (!isSectionNearby(sectionNode, activeCameraPos)) {
            return;
        }

        ext.xeno$setImportant(true);

        if (deferOneFrame) {
            if (nextFrameBatch == null) {
                nextFrameBatch = new XenoCompileBatch();
            }
            nextFrameBatch.addTask(task);
        }
    }

    public static void finishFrameCompile(@Nullable SectionRenderDispatcher dispatcher) {
        frameActive = false;
        hasCurrentSection = false;
        currentPlayerChanged = false;
        hasCurrentSort = false;

        if (dispatcher != null && activeDeadlineBatch != null && !activeDeadlineBatch.isEmpty()) {
            activeDeadlineBatch.awaitCompletion(dispatcher);
        }
        if (activeDeadlineBatch != null) {
            activeDeadlineBatch.clearWithoutWaiting();
        }

        if (nextFrameBatch != null && !nextFrameBatch.isEmpty()) {
            pendingLastFrameBatch = nextFrameBatch;
        } else {
            pendingLastFrameBatch = null;
        }
        nextFrameBatch = null;
    }

    public static void onDispatcherCleared(@Nullable SectionRenderDispatcher dispatcher) {
        if (dispatcher == null || dispatcher == activeDispatcher) {
            clearPendingBatches();
        }
    }

    public static void onDispatcherDisposed(@Nullable SectionRenderDispatcher dispatcher) {
        if (dispatcher == null || dispatcher == activeDispatcher) {
            clearPendingBatches();
            activeDispatcher = null;
            frameActive = false;
            hasCurrentSection = false;
            currentPlayerChanged = false;
            hasCurrentSort = false;
            extractBudgetNs = 0L;
            lastDirtyFromPlayer = false;
        }
    }

    public static void setCameraForward(float x, float y, float z) {
        camFwdX = x;
        camFwdY = y;
        camFwdZ = z;
    }

    public static float getCameraForwardX() {
        return camFwdX;
    }

    public static float getCameraForwardY() {
        return camFwdY;
    }

    public static float getCameraForwardZ() {
        return camFwdZ;
    }

    public static void beginExtractBudget(@Nullable SectionRenderDispatcher dispatcher) {
        extractFloorRemaining = 4;
        if (dispatcher == null) {
            extractBudgetNs = Long.MAX_VALUE;
            return;
        }
        if (XenoSectionStagingCoordinator.isStagingPressured()) {
            extractBudgetNs = 0L;
            lastDirtyFromPlayer = false;
            return;
        }
        long queuedNs = dispatcher instanceof XenoSectionDispatcherAccess access ? access.xeno$getQueuedDurationNs() : 0L;
        long maxBacklogNs = XenoBuildTimeEstimator.getMaxWorkerBacklogNs(XenoChunkExecutorService.getTotalThreadCount());
        if (XenoBuildTimeEstimator.isUploadOverBudget()) {
            maxBacklogNs = Math.max(2_000_000L, maxBacklogNs >>> 2);
        }
        long remaining = Math.max(0L, maxBacklogNs - queuedNs);
        if (queuedNs == 0L && remaining < 4_000_000L && !XenoBuildTimeEstimator.isUploadOverBudget()) {
            remaining = 4_000_000L;
        }
        extractBudgetNs = remaining;
        lastDirtyFromPlayer = false;
    }

    public static boolean checkExtractBudget(boolean playerChanged) {
        lastDirtyFromPlayer = playerChanged;
        return playerChanged || extractBudgetNs > 0L || extractFloorRemaining > 0;
    }

    public static void consumeExtractBudget() {
        if (lastDirtyFromPlayer) {
            lastDirtyFromPlayer = false;
            return;
        }
        if (extractFloorRemaining > 0) {
            extractFloorRemaining--;
        }
        extractBudgetNs = Math.max(0L, extractBudgetNs - XenoBuildTimeEstimator.estimateTaskDuration(false));
    }

    private static void clearPendingBatches() {
        if (activeDeadlineBatch != null) {
            activeDeadlineBatch.clearWithoutWaiting();
            activeDeadlineBatch = null;
        }
        if (nextFrameBatch != null) {
            nextFrameBatch.clearWithoutWaiting();
            nextFrameBatch = null;
        }
        if (pendingLastFrameBatch != null) {
            pendingLastFrameBatch.clearWithoutWaiting();
            pendingLastFrameBatch = null;
        }
    }

    private static boolean isSectionNearby(long sectionNode, Vec3 cameraPos) {
        int minX = SectionPos.sectionToBlockCoord(SectionPos.x(sectionNode));
        int minY = SectionPos.sectionToBlockCoord(SectionPos.y(sectionNode));
        int minZ = SectionPos.sectionToBlockCoord(SectionPos.z(sectionNode));
        double maxX = minX + 16.0;
        double maxY = minY + 16.0;
        double maxZ = minZ + 16.0;

        double dx = Math.max(0.0, Math.max(minX - cameraPos.x, cameraPos.x - maxX));
        double dy = Math.max(0.0, Math.max(minY - cameraPos.y, cameraPos.y - maxY));
        double dz = Math.max(0.0, Math.max(minZ - cameraPos.z, cameraPos.z - maxZ));
        return dx * dx + dy * dy + dz * dz < NEARBY_REBUILD_DISTANCE_SQR;
    }
}
