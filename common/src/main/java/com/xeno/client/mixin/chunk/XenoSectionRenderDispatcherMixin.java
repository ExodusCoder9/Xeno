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

package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.chunk.XenoBuildTimeEstimator;
import com.xeno.client.common.render.chunk.XenoChunkExecutorService;
import com.xeno.client.common.render.chunk.XenoMeshingCoordinator;
import com.xeno.client.common.render.chunk.XenoPendingUpload;
import com.xeno.client.common.render.chunk.XenoRenderSectionAccess;
import com.xeno.client.common.render.chunk.XenoSectionDispatcherAccess;
import com.xeno.client.common.render.chunk.XenoSectionStagingCoordinator;
import com.xeno.client.common.render.chunk.XenoSectionTaskExtension;
import com.xeno.client.common.render.chunk.XenoSectionTaskQueue;
import com.xeno.client.common.render.chunk.XenoSectionUberBuffersExtension;
import com.xeno.client.common.render.chunk.XenoStagingAccess;
import com.xeno.client.common.render.chunk.XenoUploadBufferPool;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import net.minecraft.CrashReport;
import net.minecraft.TracingExecutor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.SectionBufferBuilderPool;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

@Mixin(SectionRenderDispatcher.class)
public abstract class XenoSectionRenderDispatcherMixin implements XenoStagingAccess, XenoSectionDispatcherAccess {
    @Shadow
    @Final
    private ReentrantLock copyLock;

    @Shadow
    @Final
    private SectionTaskDynamicQueue queue;

    @Shadow
    @Final
    private SectionBufferBuilderPack fixedBuffers;

    @Shadow
    @Final
    private SectionBufferBuilderPool bufferPool;

    @Shadow
    @Final
    private TracingExecutor executor;

    @Shadow
    @Final
    private AtomicReference<Vec3> cameraPosition;

    @Shadow
    @Final
    private Map<ChunkSectionLayer, ?> chunkUberBuffers;

    @Shadow
    private volatile boolean closed;

    @Shadow
    public abstract void lock();

    @Shadow
    public abstract void unlock();

    @Shadow
    public abstract void uploadTerrainBuffersToGpu();

    @Unique
    private static final int XENO_DEFERRED_UPLOAD_BYTE_BUDGET = 8 * 1024 * 1024;

    @Unique
    private final ConcurrentLinkedQueue<XenoPendingUpload> xeno$priorityUploads = new ConcurrentLinkedQueue<>();

    @Unique
    private final ConcurrentLinkedQueue<XenoPendingUpload> xeno$pendingUploads = new ConcurrentLinkedQueue<>();

    @Unique
    private Condition xeno$stagingNotFull;

    @Unique
    private long xeno$uploadStartNs;

    @Unique
    private boolean xeno$drainingUploads;

    @Redirect(
        method = "<init>",
        at = @At(value = "NEW", target = "()Lnet/minecraft/client/renderer/chunk/SectionTaskDynamicQueue;")
    )
    private static SectionTaskDynamicQueue xeno$useXenoTaskQueue() {
        return new XenoSectionTaskQueue();
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$onInit(CallbackInfo ci) {
        this.xeno$stagingNotFull = this.copyLock.newCondition();
        XenoSectionStagingCoordinator.setActiveDispatcher(this);
    }

    /**
     * @author ExodusCoder9
     * @reason runTask
     */
    @Overwrite
    private void runTask() {
        if (this.closed || this.bufferPool.isEmpty()) {
            return;
        }
        SectionRenderDispatcher.RenderSection.SectionTask task = this.queue.poll(this.cameraPosition.get());
        if (task == null || ((XenoSectionTaskExtension) task).xeno$isCompleted() || task.isCancelled) {
            return;
        }
        try {
            SectionBufferBuilderPack pack = Objects.requireNonNull(this.bufferPool.acquire());
            switch (task.runTask(pack)) {
                case SUCCESSFUL -> pack.clearAll();
                case CANCELLED -> pack.discardAll();
            }
            this.bufferPool.release(pack);
            this.executor.execute(this::runTask);
        } catch (NullPointerException ignored) {
            this.queue.add(task);
        } catch (Exception e) {
            Minecraft.getInstance().delayCrash(CrashReport.forThrowable(e, "Batching sections"));
        }
    }

    @Override
    public @Nullable XenoSectionUberBuffersExtension xeno$getUberBuffers(ChunkSectionLayer layer) {
        return (XenoSectionUberBuffersExtension) this.chunkUberBuffers.get(layer);
    }

    @Inject(method = "schedule", at = @At("HEAD"))
    private void xeno$onSchedule(SectionRenderDispatcher.RenderSection.SectionTask task, CallbackInfo ci) {
        XenoMeshingCoordinator.onTaskScheduled(task, (SectionRenderDispatcher) (Object) this);
    }

    @Redirect(
        method = "schedule",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/TracingExecutor;execute(Ljava/lang/Runnable;)V"),
        require = 0
    )
    private void xeno$throttleScheduleWakeup(
            TracingExecutor executor,
            Runnable command,
            SectionRenderDispatcher.RenderSection.SectionTask task
    ) {
        if (((XenoSectionTaskExtension) task).xeno$isImportant()
                || (XenoChunkExecutorService.getBusyThreadCount() + XenoChunkExecutorService.getScheduledJobCount())
                < XenoChunkExecutorService.getTotalThreadCount()) {
            executor.execute(command);
        }
    }

    @Inject(method = "dispose", at = @At("HEAD"))
    private void xeno$onDispose(CallbackInfo ci) {
        this.xeno$clearPendingUploads();
        XenoMeshingCoordinator.onDispatcherDisposed((SectionRenderDispatcher) (Object) this);
        XenoSectionStagingCoordinator.signalSpaceAvailable();
        XenoSectionStagingCoordinator.setActiveDispatcher(null);
    }

    @Inject(method = "clearCompileQueue", at = @At("RETURN"))
    private void xeno$onClearCompileQueue(CallbackInfo ci) {
        XenoMeshingCoordinator.onDispatcherCleared((SectionRenderDispatcher) (Object) this);
        XenoSectionStagingCoordinator.signalSpaceAvailable();
    }

    @Inject(method = "uploadTerrainBuffersToGpu", at = @At("HEAD"))
    private void xeno$onUploadTerrainBuffersHead(CallbackInfo ci) {
        if (this.xeno$drainingUploads) {
            return;
        }
        this.xeno$uploadStartNs = System.nanoTime();
        this.xeno$drainingUploads = true;
        try {
            XenoPendingUpload upload;
            while ((upload = this.xeno$priorityUploads.poll()) != null) {
                this.xeno$performPendingUpload(upload);
            }
            int uploadedBytes = 0;
            long deadlineNs = System.nanoTime() + XenoBuildTimeEstimator.getUploadDurationBudgetNs();
            CompiledSectionMesh activeMesh = null;
            while ((upload = this.xeno$pendingUploads.peek()) != null) {
                if (activeMesh != null && upload.mesh != activeMesh
                        && (uploadedBytes >= XENO_DEFERRED_UPLOAD_BYTE_BUDGET || System.nanoTime() >= deadlineNs)) {
                    break;
                }
                this.xeno$pendingUploads.poll();
                activeMesh = upload.mesh;
                uploadedBytes += this.xeno$performPendingUpload(upload);
            }
        } finally {
            this.xeno$drainingUploads = false;
        }
    }

    @Inject(method = "uploadTerrainBuffersToGpu", at = @At("RETURN"))
    private void xeno$onUploadTerrainBuffers(CallbackInfo ci) {
        if (!this.xeno$drainingUploads) {
            if (this.xeno$uploadStartNs != 0L) {
                XenoBuildTimeEstimator.recordUploadDuration(System.nanoTime() - this.xeno$uploadStartNs);
                this.xeno$uploadStartNs = 0L;
            }
            XenoSectionStagingCoordinator.signalSpaceAvailable();
        }
    }

    @Unique
    private int xeno$performPendingUpload(XenoPendingUpload upload) {
        try {
            if (this.closed || upload.section.getSectionNode() != upload.expectedSectionNode) {
                return 0;
            }
            XenoCompiledSectionMeshExtension meshExt = (XenoCompiledSectionMeshExtension) upload.mesh;
            if (meshExt.xeno$isClosed()) {
                return 0;
            }
            XenoRenderSectionAccess sectionAccess = (XenoRenderSectionAccess) upload.section;
            if (upload.fromCompile && sectionAccess.xeno$getNewestCompiledMesh() != upload.mesh) {
                return 0;
            }
            ByteBuffer vertexBuffer = upload.vertexSlice != null ? upload.vertexSlice.buffer() : null;
            ByteBuffer indexBuffer = upload.indexSlice != null ? upload.indexSlice.buffer() : null;
            boolean uploaded = sectionAccess.xeno$uploadDirectOnRenderThread(
                    upload.layer, upload.mesh, vertexBuffer, indexBuffer
            );
            if (!uploaded && !this.closed && !meshExt.xeno$isClosed()) {
                if (vertexBuffer != null) {
                    vertexBuffer.rewind();
                }
                if (indexBuffer != null) {
                    indexBuffer.rewind();
                }
                sectionAccess.xeno$uploadDirectOnRenderThread(
                        upload.layer, upload.mesh, vertexBuffer, indexBuffer
                );
            }
            return upload.byteSize;
        } finally {
            upload.releaseSlices();
        }
    }

    @Unique
    private void xeno$clearPendingUploads() {
        XenoPendingUpload upload;
        while ((upload = this.xeno$priorityUploads.poll()) != null) {
            upload.releaseSlices();
        }
        while ((upload = this.xeno$pendingUploads.poll()) != null) {
            upload.releaseSlices();
        }
    }

    @Override
    public boolean xeno$enqueuePendingUpload(
            SectionRenderDispatcher.RenderSection section,
            long expectedSectionNode,
            ChunkSectionLayer layer,
            CompiledSectionMesh mesh,
            @Nullable ByteBuffer vertexBuffer,
            @Nullable ByteBuffer indexBuffer,
            boolean priority
    ) {
        if (this.closed || (vertexBuffer == null && indexBuffer == null)) {
            return false;
        }
        XenoUploadBufferPool.Slice vertexSlice = vertexBuffer != null ? XenoUploadBufferPool.copyFrom(vertexBuffer) : null;
        XenoUploadBufferPool.Slice indexSlice = indexBuffer != null ? XenoUploadBufferPool.copyFrom(indexBuffer) : null;
        XenoPendingUpload upload = new XenoPendingUpload(section, expectedSectionNode, layer, mesh, vertexSlice, indexSlice);
        if (priority) {
            this.xeno$priorityUploads.offer(upload);
        } else {
            this.xeno$pendingUploads.offer(upload);
        }
        return true;
    }

    @Override
    public void xeno$signalSpaceAvailable() {
        if (this.xeno$stagingNotFull != null) {
            if (this.copyLock.isHeldByCurrentThread()) {
                this.xeno$stagingNotFull.signalAll();
            } else {
                this.copyLock.lock();
                try {
                    this.xeno$stagingNotFull.signalAll();
                } finally {
                    this.copyLock.unlock();
                }
            }
        }
    }

    @Override
    public void xeno$awaitSpace() {
        if (this.xeno$stagingNotFull == null) {
            Thread.onSpinWait();
            return;
        }
        this.copyLock.lock();
        try {
            boolean signaled = this.xeno$stagingNotFull.await(1, TimeUnit.MILLISECONDS);
            if (!signaled) {
                Thread.onSpinWait();
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } finally {
            this.copyLock.unlock();
        }
    }

    @Override
    public boolean xeno$tryStealTask(SectionRenderDispatcher.RenderSection.SectionTask task) {
        if (!(this.queue instanceof XenoSectionTaskQueue xenoQueue)) {
            return false;
        }
        if (!xenoQueue.steal(task)) {
            return false;
        }
        SectionRenderDispatcher.RenderSection.SectionTask.SectionTaskResult result = task.runTask(this.fixedBuffers);
        if (result == SectionRenderDispatcher.RenderSection.SectionTask.SectionTaskResult.SUCCESSFUL) {
            this.fixedBuffers.clearAll();
        } else {
            this.fixedBuffers.discardAll();
        }
        return true;
    }

    @Override
    public void xeno$flushStagingAndSignal() {
        this.lock();
        try {
            this.uploadTerrainBuffersToGpu();
        } finally {
            this.unlock();
        }
        XenoSectionStagingCoordinator.signalSpaceAvailable();
    }

    @Override
    public long xeno$getQueuedDurationNs() {
        return this.queue instanceof XenoSectionTaskQueue xenoQueue ? xenoQueue.getQueuedDurationNs() : 0L;
    }
}
