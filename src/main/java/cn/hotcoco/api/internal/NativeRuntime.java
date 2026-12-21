package cn.hotcoco.api.internal;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipInputStream;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** 解包和校验只在后台进行，运行时不访问下载站。 */
final class NativeRuntime {
    private NativeRuntime() {}

    static Path privateDirectory(Path directory) throws IOException {
        var owner = PosixFilePermissions.fromString("rwx------");
        if (!Files.exists(directory, NOFOLLOW_LINKS)) {
            Files.createDirectories(directory, PosixFilePermissions.asFileAttribute(owner));
        }
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) throw new IOException("数据目录无效");
        return Files.setPosixFilePermissions(directory, owner);
    }

    static Path install(Path work, String service) throws IOException {
        String prefix = "/native/linux-x64/" + service;
        byte[] index;
        try (var input = resource(prefix + ".sha256")) {
            index = input.readAllBytes();
        }
        String id = HexFormat.of().formatHex(sha256().digest(index), 0, 8);
        Path home = work.resolve("runtime-" + id);
        var expected = new LinkedHashMap<String, String>();
        for (String row : new String(index, java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
            expected.put(row.substring(65), row.substring(0, 64));
        }
        boolean fresh = !Files.exists(home, NOFOLLOW_LINKS);
        Path source = fresh ? Files.createTempDirectory(work, "install-") : home;
        if (fresh) extract(prefix, source, expected);
        verify(source, expected);
        if (fresh) Files.move(source, home, ATOMIC_MOVE);
        return home;
    }

    private static void extract(String prefix, Path directory, Map<String, String> expected) throws IOException {
        try (var zip = new ZipInputStream(resource(prefix + ".zip"))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                Path target = directory.resolve(entry.getName()).normalize();
                if (!target.startsWith(directory) || !expected.containsKey(entry.getName())) {
                    throw new IOException("内置程序清单不一致");
                }
                Files.createDirectories(target.getParent());
                try (var file = Files.newOutputStream(target, CREATE_NEW)) {
                    zip.transferTo(file);
                }
                if (entry.getName().startsWith("bin/")) {
                    Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rwx------"));
                }
            }
        }
        Files.createDirectories(directory.resolve("lib/plugin"));
    }

    private static void verify(Path directory, Map<String, String> expected) throws IOException {
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) throw new IOException("运行目录无效");
        var digest = sha256();
        var buffer = new byte[64 * 1024];
        for (var item : expected.entrySet()) {
            Path path = directory.resolve(item.getKey());
            if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw new IOException("内置程序缺少文件");
            try (var file = Files.newInputStream(path)) {
                int count;
                while ((count = file.read(buffer)) >= 0) digest.update(buffer, 0, count);
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(item.getValue())) {
                throw new IOException("内置程序校验失败");
            }
        }
    }

    private static InputStream resource(String path) throws IOException {
        var stream = NativeRuntime.class.getResourceAsStream(path);
        if (stream == null) throw new IOException("安装包缺少 Linux 运行文件");
        return stream;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
