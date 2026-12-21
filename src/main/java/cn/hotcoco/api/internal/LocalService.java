package cn.hotcoco.api.internal;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** 每个本地服务只管理自己创建的子进程。不会读取 PID 后去结束别的进程。 */
abstract class LocalService {
    static final String HOST = "127.0.0.1";
    final Path work;
    final Path data;
    final int port;
    final Settings.Embedded options;
    private final String name;
    private FileChannel channel;
    private FileLock lock;
    private volatile Process process;
    private Path runtime;
    private String password;
    private long retryAfter;
    private volatile String status = "等待启动";
    private volatile boolean ready;
    private volatile boolean closed;
    private final Thread shutdownHook;

    LocalService(Path directory, Settings.Embedded options, String name, int port) {
        this.options = options;
        this.name = name;
        this.port = port;
        work = directory.toAbsolutePath().normalize().resolve("embedded").resolve(name);
        data = work.resolve("data");
        shutdownHook = Thread.ofPlatform().name("HotcocoAPI-stop-" + name).unstarted(this::stopProcess);
    }

    static boolean supported() {
        String arch = System.getProperty("os.arch");
        return "Linux".equals(System.getProperty("os.name")) && ("amd64".equals(arch) || "x86_64".equals(arch));
    }

    /** 由数据库工作线程调用，同一服务的并发请求共用一次启动。 */
    synchronized String ensureRunning() throws Exception {
        if (closed) throw new IllegalStateException("服务已停止");
        if (ready && process != null && process.isAlive()) return password;
        ready = false;
        if (System.nanoTime() - retryAfter < 0 && retryAfter != 0) throw new IOException(status);
        try {
            status = "启动中";
            if (!supported()) throw new IOException("内置服务只支持 Linux x86_64");
            if (runningAsRoot()) {
                throw new IOException("请用普通用户开服，内置服务拒绝使用 root");
            }
            claim();
            checkPort();
            if (runtime == null) runtime = NativeRuntime.install(work, name);
            String secret = loadPassword();
            if (password != null && !password.equals(secret)) throw new IOException("access.key 发生变化，请核对备份");
            password = secret;
            start(runtime, password);
            waitForStartup();
            status = "运行中";
            ready = true;
            return password;
        } catch (Exception error) {
            stopProcess();
            retryAfter = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            status = error instanceof IOException && error.getMessage() != null
                    ? error.getMessage() : "启动失败，请检查 embedded/" + name + "/server.log";
            throw error;
        }
    }

    abstract void start(Path home, String secret) throws Exception;

    private static boolean runningAsRoot() throws IOException {
        try (var lines = Files.lines(Path.of("/proc/self/status"))) {
            String uid = lines.filter(line -> line.startsWith("Uid:")).findFirst()
                    .orElseThrow(() -> new IOException("无法确认运行账号"));
            return "0".equals(uid.split("\\s+")[2]);
        }
    }

    private void claim() throws IOException {
        if (lock != null) return;
        NativeRuntime.privateDirectory(work.getParent());
        NativeRuntime.privateDirectory(work);
        channel = FileChannel.open(work.resolve("owner.lock"), CREATE, WRITE, NOFOLLOW_LINKS);
        try {
            lock = channel.tryLock();
            if (lock == null) throw new IOException("数据目录已被其他实例使用");
            Runtime.getRuntime().addShutdownHook(shutdownHook);
        } catch (IOException | RuntimeException failure) {
            channel.close();
            lock = null;
            throw failure;
        }
    }

    private void checkPort() throws IOException {
        try (var socket = new ServerSocket()) {
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(HOST, port));
        } catch (IOException busy) {
            throw new IOException("端口 " + port + " 被占用或不可用，未接管其他服务", busy);
        }
    }

    private String loadPassword() throws IOException {
        Path file = work.resolve("access.key");
        if (!Files.exists(file, NOFOLLOW_LINKS)) {
            if (Files.exists(data, NOFOLLOW_LINKS)) throw new IOException("缺少原有 access.key，请从备份恢复");
            writePrivate(file, randomSecret());
        } else if (!Files.isDirectory(data, NOFOLLOW_LINKS)) {
            throw new IOException("已有密钥但缺少数据目录，请核对备份，未创建空库");
        }
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) throw new IOException("access.key 无效");
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        var token = Files.readString(file);
        if (!token.matches("[a-f0-9]{64}")) throw new IOException("access.key 已损坏，请从备份恢复");
        return token;
    }

    static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    static void writePrivate(Path path, String text) throws IOException {
        Files.createFile(path, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        Files.writeString(path, text, WRITE, NOFOLLOW_LINKS);
    }

    final Process launch(List<String> args, String input) throws IOException {
        if (closed || Thread.currentThread().isInterrupted()) throw new IOException("服务正在关闭");
        var builder = new ProcessBuilder(args).directory(work.toFile()).redirectErrorStream(true);
        builder.environment().clear();
        builder.environment().put("LD_LIBRARY_PATH", runtime.resolve("lib/private").toString());
        builder.environment().put("MALLOC_ARENA_MAX", "2");
        builder.environment().put("LANG", "C");
        var log = work.resolve("server.log");
        if (Files.exists(log, NOFOLLOW_LINKS) && !Files.isRegularFile(log, NOFOLLOW_LINKS)) {
            throw new IOException("日志路径无效");
        }
        if (Files.exists(log) && Files.size(log) > 2_000_000) {
            Files.move(log, work.resolve("previous.log"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
        process = builder.start();
        try (var writer = process.getOutputStream()) {
            writer.write(input.getBytes(StandardCharsets.UTF_8));
        }
        return process;
    }

    private void waitForStartup() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(options.startupSeconds());
        while (process.isAlive() && !closed && System.nanoTime() < deadline) {
            try (var socket = new Socket()) {
                socket.connect(new InetSocketAddress(HOST, port), 250);
                if (process.isAlive()) return;
            } catch (IOException waiting) {
                Thread.sleep(150);
            }
        }
        throw new IOException("启动失败或超时，请检查 embedded/" + name + "/server.log");
    }

    String status() {
        var current = process;
        String state = status;
        if (ready && (current == null || !current.isAlive())) state = "已退出，等待下次检查";
        return "内置 " + name + " · " + state + " · 本机端口 " + port;
    }

    synchronized void close() throws IOException {
        closed = true;
        stopProcess();
        if (process != null && process.isAlive()) throw new IOException("内置服务未在期限内退出");
        if (channel != null) channel.close();
        try {
            Runtime.getRuntime().removeShutdownHook(shutdownHook);
        } catch (IllegalStateException shuttingDown) {
            // JVM 已在执行停机清理。
        }
    }

    private void stopProcess() {
        Process owned = process;
        if (owned == null || !owned.isAlive()) return;
        owned.destroy();
        try {
            owned.waitFor(options.startupSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
