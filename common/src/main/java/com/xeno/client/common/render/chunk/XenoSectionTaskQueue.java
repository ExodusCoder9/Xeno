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

import com.google.common.collect.Lists;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue;
import org.jspecify.annotations.NonNull;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

public final class XenoSectionTaskQueue extends SectionTaskDynamicQueue {
	private static final double NEARBY_RECOMPILE_DISTANCE = 625.0;
	private static final int INDEX_BITS = 20;
	private static final long INDEX_MASK = (1L << INDEX_BITS) - 1L;
	private static final long MAX_DIST_KEY = (1L << 40) - 1L;
	private static final SectionRenderDispatcher.RenderSection.SectionTask[] EMPTY_TASKS = new SectionRenderDispatcher.RenderSection.SectionTask[0];

	private final ArrayDeque<SectionRenderDispatcher.RenderSection.SectionTask> importantQueue = new ArrayDeque<>();
	private final List<SectionRenderDispatcher.RenderSection.SectionTask> pending = Lists.newArrayList();
	private final List<SectionRenderDispatcher.RenderSection.SectionTask> staging = Lists.newArrayList();
	private long[] sortKeys = new long[0];
	private SectionRenderDispatcher.RenderSection.SectionTask[] order = EMPTY_TASKS;
	private int cursor;
	private long cachedCameraSection = Long.MIN_VALUE;
	private boolean hasPendingImportant;
	private int pendingBatchCount;
	private long queuedDurationNs;

	public XenoSectionTaskQueue() {
	}

	@Override
	public synchronized SectionRenderDispatcher.RenderSection.SectionTask poll(@NonNull Vec3 cameraPos) {
		while (!this.importantQueue.isEmpty()) {
			SectionRenderDispatcher.RenderSection.SectionTask importantTask = this.importantQueue.pollFirst();
			XenoSectionTaskExtension ext = (XenoSectionTaskExtension) importantTask;
			if (!ext.xeno$isMarkedCancelled() && ext.xeno$tryClaim()) {
				this.queuedDurationNs = Math.max(0L, this.queuedDurationNs - ext.xeno$getEstimatedDurationNs());
				return importantTask;
			}
		}

		long cameraSection = cameraSectionKey(cameraPos);
		boolean cameraMoved = cameraSection != this.cachedCameraSection;

		if (cameraMoved || this.hasPendingImportant || this.cursor >= this.order.length) {
			if (cameraMoved || this.hasPendingImportant || !this.pending.isEmpty()) {
				this.rebuild(cameraPos, cameraSection);
			}
		}

		while (this.cursor < this.order.length) {
			SectionRenderDispatcher.RenderSection.SectionTask task = this.order[this.cursor++];
			XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
			if (!ext.xeno$isMarkedCancelled() && ext.xeno$tryClaim()) {
				this.queuedDurationNs = Math.max(0L, this.queuedDurationNs - ext.xeno$getEstimatedDurationNs());
				return task;
			}
		}

		if (!this.pending.isEmpty()) {
			this.rebuild(cameraPos, cameraSection);
			while (this.cursor < this.order.length) {
				SectionRenderDispatcher.RenderSection.SectionTask task = this.order[this.cursor++];
				XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
				if (!ext.xeno$isMarkedCancelled() && ext.xeno$tryClaim()) {
					this.queuedDurationNs = Math.max(0L, this.queuedDurationNs - ext.xeno$getEstimatedDurationNs());
					return task;
				}
			}
		}

		return null;
	}

	@Override
	public synchronized void add(SectionRenderDispatcher.RenderSection.@NonNull SectionTask task) {
		XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
		ext.xeno$resetQueued();
		this.queuedDurationNs += ext.xeno$getEstimatedDurationNs();
		if (ext.xeno$isImportant()) {
			this.importantQueue.addLast(task);
			return;
		}
		this.pending.add(task);
		if (!task.isRecompile() && (++this.pendingBatchCount >= 16 || this.cursor >= this.order.length)) {
			this.hasPendingImportant = true;
		}
	}

	public synchronized boolean steal(SectionRenderDispatcher.RenderSection.SectionTask target) {
		XenoSectionTaskExtension ext = (XenoSectionTaskExtension) target;
		if (ext.xeno$isMarkedCancelled() || !ext.xeno$tryClaim()) {
			return false;
		}
		this.queuedDurationNs = Math.max(0L, this.queuedDurationNs - ext.xeno$getEstimatedDurationNs());
		if (!this.importantQueue.remove(target)) {
			this.pending.remove(target);
		}
		return true;
	}

	public synchronized long getQueuedDurationNs() {
		return this.queuedDurationNs;
	}

	@Override
	public synchronized int size() {
		return this.importantQueue.size() + Math.max(0, this.order.length - this.cursor) + this.pending.size();
	}

	@Override
	public synchronized void clear() {
		for (SectionRenderDispatcher.RenderSection.SectionTask task : this.importantQueue) {
			task.cancel();
		}
		this.importantQueue.clear();
		for (int i = this.cursor; i < this.order.length; i++) {
			this.order[i].cancel();
		}
		for (SectionRenderDispatcher.RenderSection.SectionTask task : this.pending) {
			task.cancel();
		}
		this.pending.clear();
		this.staging.clear();
		this.order = EMPTY_TASKS;
		this.cursor = 0;
		this.cachedCameraSection = Long.MIN_VALUE;
		this.hasPendingImportant = false;
		this.pendingBatchCount = 0;
		this.queuedDurationNs = 0L;
	}

	private void rebuild(Vec3 cameraPos, long cameraSection) {
		this.staging.clear();

		for (int i = this.cursor; i < this.order.length; i++) {
			SectionRenderDispatcher.RenderSection.SectionTask task = this.order[i];
			XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
			if (!ext.xeno$isMarkedCancelled() && ext.xeno$isUnclaimed()) {
				this.staging.add(task);
			}
		}

		for (SectionRenderDispatcher.RenderSection.SectionTask task : this.pending) {
			XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
			if (!ext.xeno$isMarkedCancelled() && ext.xeno$isUnclaimed()) {
				this.staging.add(task);
			}
		}
		this.pending.clear();

		if (this.staging.isEmpty()) {
			this.order = EMPTY_TASKS;
			this.cursor = 0;
			this.cachedCameraSection = cameraSection;
			this.hasPendingImportant = false;
			this.pendingBatchCount = 0;
			this.queuedDurationNs = 0L;
			return;
		}

		int count = this.staging.size();
		if (this.sortKeys.length < count) {
			this.sortKeys = new long[count];
		}

		double camX = cameraPos.x;
		double camY = cameraPos.y;
		double camZ = cameraPos.z;
		double fwdX = XenoMeshingCoordinator.getCameraForwardX();
		double fwdY = XenoMeshingCoordinator.getCameraForwardY();
		double fwdZ = XenoMeshingCoordinator.getCameraForwardZ();
		long durationSum = 0L;
		for (SectionRenderDispatcher.RenderSection.SectionTask task : this.importantQueue) {
			durationSum += ((XenoSectionTaskExtension) task).xeno$getEstimatedDurationNs();
		}
		for (int i = 0; i < count; i++) {
			SectionRenderDispatcher.RenderSection.SectionTask task = this.staging.get(i);
			XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
			durationSum += ext.xeno$getEstimatedDurationNs();
			BlockPos origin = task.getRenderOrigin();
			double dx = (origin.getX() + 8.0) - camX;
			double dy = (origin.getY() + 8.0) - camY;
			double dz = (origin.getZ() + 8.0) - camZ;
			double distSq = dx * dx + dy * dy + dz * dz;
			double weightedDistSq = (dx * fwdX + dy * fwdY + dz * fwdZ) >= 0.0 ? distSq * 0.25 : distSq;
			long tier = (ext.xeno$isImportant() ? 0L : (!task.isRecompile() || distSq < NEARBY_RECOMPILE_DISTANCE ? 1L : 2L));
			long distKey = Math.min(MAX_DIST_KEY, (long) weightedDistSq);
			this.sortKeys[i] = (tier << 60) | (distKey << INDEX_BITS) | (i & INDEX_MASK);
		}
		this.queuedDurationNs = durationSum;

		Arrays.sort(this.sortKeys, 0, count);

		SectionRenderDispatcher.RenderSection.SectionTask[] nextOrder = new SectionRenderDispatcher.RenderSection.SectionTask[count];
		for (int i = 0; i < count; i++) {
			nextOrder[i] = this.staging.get((int) (this.sortKeys[i] & INDEX_MASK));
		}

		this.order = nextOrder;
		this.cursor = 0;
		this.cachedCameraSection = cameraSection;
		this.hasPendingImportant = false;
		this.pendingBatchCount = 0;
		this.staging.clear();
	}

	private static long cameraSectionKey(Vec3 cameraPos) {
		return SectionPos.asLong(
				SectionPos.blockToSectionCoord(cameraPos.x),
				SectionPos.blockToSectionCoord(cameraPos.y),
				SectionPos.blockToSectionCoord(cameraPos.z)
		);
	}
}
