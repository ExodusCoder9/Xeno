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
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public final class XenoCompileBatch {
    private final List<SectionRenderDispatcher.RenderSection.SectionTask> tasks = new ArrayList<>();
    private final Semaphore completionPermits = new Semaphore(0);
    private int expectedCount;

    public void addTask(SectionRenderDispatcher.RenderSection.SectionTask task) {
        this.tasks.add(task);
        this.expectedCount++;
        ((XenoSectionTaskExtension) task).xeno$attachBatch(this);
    }

    public boolean isEmpty() {
        return this.expectedCount == 0;
    }

    public void onTaskFinished() {
        this.completionPermits.release(1);
    }

    public void awaitCompletion(SectionRenderDispatcher dispatcher) {
        if (this.expectedCount <= 0) {
            return;
        }

        XenoSectionDispatcherAccess access = (XenoSectionDispatcherAccess) dispatcher;
        boolean onRenderThread = RenderSystem.isOnRenderThread();

        int remaining = this.expectedCount;
        while (remaining > 0) {
            int drained = this.completionPermits.drainPermits();
            if (drained > 0) {
                remaining -= drained;
                continue;
            }

            boolean stoleAny = false;
            for (int i = 0; i < this.tasks.size(); i++) {
                SectionRenderDispatcher.RenderSection.SectionTask task = this.tasks.get(i);
                XenoSectionTaskExtension ext = (XenoSectionTaskExtension) task;
                if (ext.xeno$isUnclaimed()) {
                    if (access.xeno$tryStealTask(task)) {
                        stoleAny = true;
                    }
                }
            }
            if (stoleAny) {
                continue;
            }

            try {
                if (this.completionPermits.tryAcquire(1, 1, TimeUnit.MILLISECONDS)) {
                    remaining--;
                } else if (onRenderThread) {
                    access.xeno$flushStagingAndSignal();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        this.tasks.clear();
        this.expectedCount = 0;
    }

    public void clearWithoutWaiting() {
        this.tasks.clear();
        this.expectedCount = 0;
        this.completionPermits.drainPermits();
    }
}
