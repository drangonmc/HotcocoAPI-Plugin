package cn.hotcoco.api.internal;

import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

/** 每种数据库拥有自己的资源和有界队列。队列满时绝不让提交任务的游戏线程代劳。 */
final class Backend<R extends AutoCloseable> {
    @FunctionalInterface
    interface Operation<R, T> {
        T run(R resource) throws Exception;
    }

    private final String name;
    private final LocalService local;
    private final Callable<R> factory;
    private final ThreadPoolExecutor workers;
    private final Set<CompletableFuture<?>> pending = ConcurrentHashMap.newKeySet();
    private final LongAdder failed = new LongAdder();
    private final LongAdder rejected = new LongAdder();
    private final CompletableFuture<Void> closed = new CompletableFuture<>();
    private R resource;
    private volatile boolean aborting;
    private final AtomicBoolean checking = new AtomicBoolean();
    private volatile Health health = new Health("尚未检查", false);

    Backend(String name, int threads, int capacity, Callable<R> factory) {
        this(name, threads, capacity, factory, null);
    }

    Backend(String name, int threads, int capacity, Callable<R> factory, LocalService local) {
        this.local = local;
        this.name = name;
        this.factory = factory;
        if (threads == 0) {
            workers = null;
            closed.complete(null);
            return;
        }
        var threadsFactory = Thread.ofPlatform().daemon().name("HotcocoAPI-" + name + "-", 1).factory();
        workers = new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(capacity), threadsFactory, new ThreadPoolExecutor.AbortPolicy());
        workers.allowCoreThreadTimeOut(true);
    }

    private synchronized R client() throws Exception {
        if (local != null) local.ensureRunning();
        if (resource == null) resource = factory.call();
        return resource;
    }

    <T> CompletableFuture<T> submit(Operation<R, T> operation) {
        if (workers == null) return CompletableFuture.failedFuture(new IllegalStateException(name + " 未启用"));
        var future = new CompletableFuture<T>();
        pending.add(future);
        try {
            workers.execute(() -> run(operation, future));
        } catch (RejectedExecutionException full) {
            pending.remove(future);
            rejected.increment();
            future.completeExceptionally(new RejectedExecutionException(name +
                    (workers.isShutdown() ? " 已关闭" : " 等待队列已满")));
        }
        return future;
    }

    private <T> void run(Operation<R, T> operation, CompletableFuture<T> future) {
        try {
            if (aborting) throw new RejectedExecutionException(name + " 正在停止");
            future.complete(operation.run(client()));
        } catch (Throwable failure) {
            failed.increment();
            future.completeExceptionally(failure);
            if (failure instanceof Error error) throw error;
        } finally {
            pending.remove(future);
        }
    }

    boolean enabled() { return workers != null; }

    void check(Operation<R, Boolean> probe, Logger logger) {
        if (!enabled() || workers.isShutdown() || !checking.compareAndSet(false, true)) return;
        submit(probe).whenComplete((ok, failure) -> {
            try {
                var next = Boolean.FALSE.equals(ok) ? new Health("服务未正确响应", false) : Health.result(failure);
                var previous = health;
                health = next;
                if (!next.equals(previous) && !workers.isShutdown()) {
                    if (next.ready()) logger.info(name + " 连接正常。");
                    else {
                        String detail = local == null ? "" : " " + local.status();
                        logger.warning(name + " " + next.label() + "。不会自动切换数据库。" + detail);
                    }
                }
            } finally {
                checking.set(false);
            }
        });
    }

    String status() {
        if (!enabled()) return name + " · 未启用";
        return name + " · 最近检查 " + health.label() + (checking.get() ? "（检查中）" : "")
                + " · 执行中 " + workers.getActiveCount() + " · 排队 " + workers.getQueue().size()
                + " · 累计失败 " + failed.sum() + " · 拒绝 " + rejected.sum();
    }

    /** 先停止接单，所有库并行排空。关闭资源时不会与仍在执行的 SQL 抢连接。 */
    CompletableFuture<Void> drain() {
        if (workers == null || workers.isShutdown()) return closed;
        workers.shutdown();
        Thread.ofVirtual().name("HotcocoAPI-close-" + name).start(() -> {
            try {
                while (!workers.awaitTermination(1, TimeUnit.DAYS)) {
                    // 即使用户回调忽略中断，也只能在它退出后安全关闭资源。
                }
                try {
                    if (resource != null) resource.close();
                } finally {
                    if (local != null) local.close();
                }
                closed.complete(null);
            } catch (Throwable failure) {
                closed.completeExceptionally(failure);
            }
        });
        return closed;
    }

    void abort() {
        if (workers == null || closed.isDone()) return;
        aborting = true;
        workers.shutdownNow();
        for (var future : pending) {
            future.completeExceptionally(new TimeoutException(name + " 停服超时，已执行的写入结果可能未知，请先核对"));
        }
        pending.clear();
    }
}
