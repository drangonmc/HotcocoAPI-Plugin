package cn.hotcoco.api.internal.ui;

import com.google.gson.stream.JsonReader;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.GZIPInputStream;

/** 只在后台读取本地存档。优先使用名字缓存，缺失时仅提取 bukkit.lastKnownName。 */
final class LocalPlayers {
    private LocalPlayers() {}

    static Map<UUID, String> load(Path world, Path cache) throws IOException {
        var result = new HashMap<UUID, String>();
        var names = names(cache);
        Path directory = world.resolve("players/data");
        if (!Files.isDirectory(directory)) directory = world.resolve("playerdata");
        if (!Files.isDirectory(directory)) return Map.of();
        byte[] scratch = new byte[128 * 1024];
        try (var records = Files.newDirectoryStream(directory, "*.dat")) {
            for (Path file : records) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                String key = file.getFileName().toString();
                if (key.length() != 40 || Files.isSymbolicLink(file)) continue;
                try {
                    UUID id = UUID.fromString(key.substring(0, 36));
                    String name = names.get(id);
                    if (!valid(name)) name = lastKnownName(file, scratch);
                    result.put(id, valid(name) ? name : id.toString());
                } catch (IllegalArgumentException invalid) {
                    // 跳过非玩家文件。
                }
            }
        }
        return Map.copyOf(result);
    }

    private static boolean valid(String name) {
        return name != null && !name.isBlank() && name.length() <= 64 && name.codePoints().noneMatch(Character::isISOControl);
    }

    private static Map<UUID, String> names(Path path) {
        var names = new HashMap<UUID, String>();
        if (!Files.isRegularFile(path)) return names;
        try (var json = new JsonReader(Files.newBufferedReader(path))) {
            json.beginArray();
            while (json.hasNext()) {
                json.beginObject();
                String id = null, name = null;
                while (json.hasNext()) {
                    switch (json.nextName()) {
                        case "uuid" -> id = json.nextString();
                        case "name" -> name = json.nextString();
                        default -> json.skipValue();
                    }
                }
                if (id != null && valid(name)) names.put(UUID.fromString(id), name);
                json.endObject();
            }
            json.endArray();
        } catch (IOException | RuntimeException unavailable) {
            // 服务器可能正在改写缓存，未读到的名字由存档补全。
        }
        return names;
    }

    /** 限制解压量与嵌套深度。损坏或过大的记录仍可凭 UUID 选择。 */
    private static String lastKnownName(Path file, byte[] buffer) {
        try (var bytes = Files.newInputStream(file); var gzip = new GZIPInputStream(bytes)) {
            int length = gzip.readNBytes(buffer, 0, buffer.length);
            var in = new DataInputStream(new ByteArrayInputStream(buffer, 0, length));
            if (in.readUnsignedByte() != 10) return null;
            in.readUTF();
            return compound(in, 0, false);
        } catch (IOException invalid) {
            return null;
        }
    }

    private static String compound(DataInputStream in, int depth, boolean bukkit) throws IOException {
        if (depth > 48) throw new IOException("玩家记录嵌套过深");
        while (true) {
            int type = in.readUnsignedByte();
            if (type == 0) return null;
            String key = in.readUTF();
            if (bukkit && type == 8 && key.equals("lastKnownName")) return in.readUTF();
            if (depth == 0 && type == 10 && key.equals("bukkit")) return compound(in, 1, true);
            skip(in, type, depth + 1);
        }
    }

    private static void skip(DataInputStream in, int type, int depth) throws IOException {
        if (depth > 48) throw new IOException("玩家记录嵌套过深");
        switch (type) {
            case 1 -> in.skipNBytes(1);
            case 2 -> in.skipNBytes(2);
            case 3, 5 -> in.skipNBytes(4);
            case 4, 6 -> in.skipNBytes(8);
            case 7, 11, 12 -> in.skipNBytes((long) size(in) * (type == 7 ? 1 : type == 11 ? 4 : 8));
            case 8 -> in.skipNBytes(in.readUnsignedShort());
            case 9 -> {
                int kind = in.readUnsignedByte(), length = size(in);
                for (int i = 0; i < length; i++) skip(in, kind, depth + 1);
            }
            case 10 -> compound(in, depth, false);
            default -> throw new IOException("无效玩家记录");
        }
    }

    private static int size(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > in.available()) throw new IOException("无效的记录长度");
        return n;
    }
}
