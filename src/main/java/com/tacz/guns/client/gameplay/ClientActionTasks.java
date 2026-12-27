package com.tacz.guns.client.gameplay;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Delayed;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/**
 * A timer only posts a wake-up; the supplied step and all game state it touches belong to
 * the client thread. Cancellation also invalidates a wake-up already in that thread's queue.
 */
final class ClientActionTasks {
    private final Set<Task> active = ConcurrentHashMap.newKeySet();

    ScheduledFuture<?> start(ScheduledExecutorService timer, Executor client, long delayMs,
                             long pollMs, BooleanSupplier step) {
        Objects.requireNonNull(timer, "timer");
        Task task = new Task(Objects.requireNonNull(client, "client"), Objects.requireNonNull(step, "step"));
        active.add(task);
        try {
            ScheduledFuture<?> future = timer.scheduleWithFixedDelay(task::wake,
                    Math.max(0, delayMs), Math.max(1, pollMs), TimeUnit.MILLISECONDS);
            task.attach(future);
            return task;
        } catch (RuntimeException | Error failure) {
            task.cancel(false);
            throw failure;
        }
    }

    boolean pending() {
        return !active.isEmpty();
    }

    void pollSingleShot() {
        // Leave overlapping bursts to their own timers.
        if (active.size() != 1) return;
        Task task = active.iterator().next();
        task.client.execute(task::runOnClient);
    }

    void cancelAll() {
        // The usual caller is the client thread, so a step cannot run concurrently with
        // lifecycle cancellation. The concurrent set also permits a rejected wake-up or an
        // exposed ScheduledFuture to cancel itself without racing this traversal.
        for (Task task : active) {
            task.cancel(false);
        }
    }

    private final class Task implements ScheduledFuture<Object> {
        private final Executor client;
        private final BooleanSupplier step;
        private final AtomicBoolean queued = new AtomicBoolean();
        private final AtomicBoolean finished = new AtomicBoolean();
        private final CompletableFuture<Object> result = new CompletableFuture<>();
        private volatile ScheduledFuture<?> future;
        private boolean running;

        Task(Executor client, BooleanSupplier step) {
            this.client = client;
            this.step = step;
        }

        void attach(ScheduledFuture<?> future) {
            this.future = future;
            // A zero-delay timer (or a direct test executor) can finish before attach.
            if (finished.get()) {
                future.cancel(false);
            }
        }

        void wake() {
            if (finished.get() || !queued.compareAndSet(false, true)) {
                return;
            }
            try {
                client.execute(this::runOnClient);
            } catch (RuntimeException | Error failure) {
                queued.set(false);
                finish(failure, false);
                throw failure;
            }
        }

        private void runOnClient() {
            // A fire event listener may process queued tasks before the shot finishes.
            if (running || finished.get()) return;
            running = true;
            try {
                if (!step.getAsBoolean()) {
                    finish(null, false);
                }
            } catch (RuntimeException | Error failure) {
                finish(failure, false);
                throw failure;
            } finally {
                running = false;
                queued.set(false);
            }
        }

        private boolean finish(Throwable failure, boolean cancelled) {
            if (!finished.compareAndSet(false, true)) {
                return false;
            }
            active.remove(this);
            ScheduledFuture<?> scheduled = future;
            if (scheduled != null) {
                // The timer only posts work; never interrupt the Minecraft thread.
                scheduled.cancel(false);
            }
            if (cancelled) {
                result.cancel(false);
            } else if (failure != null) {
                result.completeExceptionally(failure);
            } else {
                result.complete(null);
            }
            return true;
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            return finish(null, true);
        }

        @Override
        public boolean isCancelled() {
            return result.isCancelled();
        }

        @Override
        public boolean isDone() {
            return result.isDone();
        }

        private ScheduledFuture<?> delegate() {
            ScheduledFuture<?> scheduled = future;
            if (scheduled == null) {
                throw new IllegalStateException("Timer has not been attached yet");
            }
            return scheduled;
        }

        @Override
        public long getDelay(TimeUnit unit) {
            return delegate().getDelay(unit);
        }

        @Override
        public int compareTo(Delayed other) {
            return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS));
        }

        @Override
        public Object get() throws InterruptedException, ExecutionException {
            return result.get();
        }

        @Override
        public Object get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
            return result.get(timeout, unit);
        }
    }
}
