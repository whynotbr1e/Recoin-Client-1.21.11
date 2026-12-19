package ru.recoin.api.mods.zakoopt.particle;

import lombok.experimental.UtilityClass;
import ru.recoin.api.mods.zakoopt.cpu.CorePin;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntConsumer;

@UtilityClass
public class Workers {
	final int COUNT = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() - 2));
	private final AtomicInteger THREAD_ID = new AtomicInteger();
	private final ExecutorService POOL = Executors.newFixedThreadPool(COUNT, r -> {
		Thread t = new Thread(r, "zakoopt-worker-" + THREAD_ID.incrementAndGet());
		t.setDaemon(true);
		return t;
	});

	public Throwable run(int blocks, IntConsumer task) {
		Job job = new Job(blocks, task);
		for (int h = Math.min(COUNT, blocks - 1); h > 0; h--) {
			POOL.execute(job::run);
		}
		job.run();
		while (job.completed.get() < blocks) {
			Thread.onSpinWait();
		}
		return job.error.get();
	}

	public Stream stream(IntConsumer task) {
		Stream stream = new Stream(task);
		stream.start();
		return stream;
	}

	public Stream idleStream(IntConsumer task) {
		return new Stream(task);
	}

	public final class Stream {
		final IntConsumer task;
		final AtomicInteger next = new AtomicInteger();
		final AtomicInteger completed = new AtomicInteger();
		final AtomicReference<Throwable> error = new AtomicReference<>();
		volatile int ready;
		volatile int total = -1;
		private boolean started;

		Stream(IntConsumer task) {
			this.task = task;
		}

		public void start() {
			start(COUNT);
		}

		public void start(int maxWorkers) {
			if (started) {
				return;
			}
			started = true;
			for (int h = Math.min(COUNT, maxWorkers); h > 0; h--) {
				POOL.execute(this::work);
			}
		}

		public void publish(int count) {
			ready = count;
		}

		public Throwable finish(int count) {
			ready = count;
			total = count;
			work();
			while (completed.get() < count) {
				Thread.onSpinWait();
			}
			return error.get();
		}

		public Throwable await(int count) {
			ready = Math.max(ready, count);
			while (completed.get() < count) {
				int n = next.get();
				if (n < count && next.compareAndSet(n, n + 1)) {
					try {
						if (error.get() == null) {
							task.accept(n);
						}
					} catch (Throwable t) {
						error.compareAndSet(null, t);
					} finally {
						completed.incrementAndGet();
					}
				} else {
					Thread.onSpinWait();
				}
			}
			return error.get();
		}

		void work() {
			CorePin.check();
			while (true) {
				int n = next.get();
				if (n < ready) {
					if (next.compareAndSet(n, n + 1)) {
						try {
							if (error.get() == null) {
								task.accept(n);
							}
						} catch (Throwable t) {
							error.compareAndSet(null, t);
						} finally {
							completed.incrementAndGet();
						}
					}
					continue;
				}
				int t = total;
				if (t >= 0 && n >= t) {
					return;
				}
				Thread.onSpinWait();
			}
		}
	}

	private final class Job {
		final int blocks;
		final IntConsumer task;
		final AtomicInteger next = new AtomicInteger();
		final AtomicInteger completed = new AtomicInteger();
		final AtomicReference<Throwable> error = new AtomicReference<>();

		Job(int blocks, IntConsumer task) {
			this.blocks = blocks;
			this.task = task;
		}

		void run() {
			CorePin.check();
			int b;
			while ((b = next.getAndIncrement()) < blocks) {
				try {
					if (error.get() == null) {
						task.accept(b);
					}
				} catch (Throwable t) {
					error.compareAndSet(null, t);
				} finally {
					completed.incrementAndGet();
				}
			}
		}
	}
}
