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

import net.minecraft.TracingExecutor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class XenoChunkExecutorService extends AbstractExecutorService {
	private static final Logger LOGGER = LogManager.getLogger("XenoChunkExecutor");

	private static final XenoChunkExecutorService RAW_INSTANCE = new XenoChunkExecutorService();
	public static final TracingExecutor INSTANCE = new TracingExecutor(RAW_INSTANCE);
	private final ConcurrentLinkedDeque<Runnable> tasks = new ConcurrentLinkedDeque<>();
	private final Semaphore semaphore = new Semaphore(0);
	private final AtomicBoolean running = new AtomicBoolean(true);
	private final AtomicInteger terminatedThreads = new AtomicInteger();
	private final List<Thread> threads = new ArrayList<>();
	private final AtomicInteger queuedTasks = new AtomicInteger();
	private final AtomicInteger busyThreads = new AtomicInteger();

	private XenoChunkExecutorService() {
		int count = optimalThreadCount();
		for (int i = 0; i < count; i++) {
			Thread thread = new Thread(this::workerLoop, "Xeno Chunk Render Executor #" + i);
			thread.setPriority(Math.max(0, Thread.NORM_PRIORITY - 2));
			thread.setDaemon(true);
			thread.start();
			this.threads.add(thread);
		}
	}

	private void workerLoop() {
		while (this.running.get()) {
			Runnable task = this.waitForNextJob();
			if (task == null) {
				continue;
			}

			this.busyThreads.incrementAndGet();
			try {
				task.run();
			} catch (Throwable t) {
				LOGGER.error("Task on chunk builder executor threw an exception", t);
			} finally {
				this.busyThreads.decrementAndGet();
			}
		}

		this.terminatedThreads.incrementAndGet();
	}

	private Runnable waitForNextJob() {
		if (!this.running.get()) {
			return null;
		}

		try {
			this.semaphore.acquire();
		} catch (InterruptedException e) {
			return null;
		}

		Runnable task = this.tasks.poll();
		if (task != null) {
			this.queuedTasks.decrementAndGet();
		}

		return task;
	}

	@Override
	public void execute(@NonNull Runnable command) {
		if (command == null) {
			throw new NullPointerException("command");
		}
		if (!this.running.get()) {
			throw new RejectedExecutionException("Executor is shut down");
		}

		this.queuedTasks.incrementAndGet();
		this.tasks.addLast(command);
		this.semaphore.release(1);
	}

	@Override
	public void shutdown() {
		if (!this.running.compareAndSet(true, false)) {
			return;
		}

		this.semaphore.release(this.threads.size());
	}

	@Override
	public @NonNull List<Runnable> shutdownNow() {
		this.shutdown();

		List<Runnable> dropped = new ArrayList<>();
		Runnable task;
		while ((task = this.tasks.poll()) != null) {
			dropped.add(task);
		}
		return dropped;
	}

	@Override
	public boolean isShutdown() {
		return !this.running.get();
	}

	@Override
	public boolean isTerminated() {
		return this.terminatedThreads.get() >= this.threads.size();
	}

	@Override
	public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
		long deadline = System.nanoTime() + unit.toNanos(timeout);
		for (Thread thread : this.threads) {
			long remaining = deadline - System.nanoTime();
			if (remaining <= 0L) {
				return this.isTerminated();
			}

			thread.join(remaining / 1_000_000L, (int) (remaining % 1_000_000L));
			if (this.isTerminated()) {
				return true;
			}
		}
		return this.isTerminated();
	}

	public static int getScheduledJobCount() {
		return Math.max(0, RAW_INSTANCE.queuedTasks.get());
	}

	public static int getBusyThreadCount() {
		return Math.max(0, RAW_INSTANCE.busyThreads.get());
	}

	public static int getTotalThreadCount() {
		return RAW_INSTANCE.threads.size();
	}

	private static int optimalThreadCount() {
		int cores = Runtime.getRuntime().availableProcessors();
		return Math.clamp(Math.max(cores / 2, cores - 4), 1, 16);
	}
}
