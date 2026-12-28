package cn.hotcoco.api.internal.ui;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 只保存 textures 属性，绝不保留玩家对象。没有纹理时不向外网发起补全。 */
public final class LocalSkins {
    private static final int RECENT_LIMIT = 256;
    private static final ConcurrentHashMap<UUID, ProfileProperty> online = new ConcurrentHashMap<>();
    private static final LinkedHashMap<UUID, ProfileProperty> recent = new LinkedHashMap<>();

    private LocalSkins() {}

    /** 在目标玩家自己的实体线程调用，可处理登录后由皮肤插件设置的新纹理。 */
    static void remember(Player player) {
        UUID id = player.getUniqueId();
        for (var property : player.getPlayerProfile().getProperties()) {
            if ("textures".equals(property.getName()) && !property.getValue().isBlank()) {
                online.put(id, property);
                return;
            }
        }
    }

    static void leave(UUID id) {
        var property = online.remove(id);
        if (property == null) return;
        synchronized (recent) {
            recent.remove(id);
            recent.put(id, property);
            if (recent.size() > RECENT_LIMIT) recent.pollFirstEntry();
        }
    }

    public static void apply(SkullMeta meta, UUID id) {
        var player = Bukkit.getPlayer(id);
        if (player != null && Bukkit.isOwnedByCurrentRegion(player)) remember(player);
        var texture = online.get(id);
        if (texture == null) {
            synchronized (recent) { texture = recent.get(id); }
        }
        var profile = Bukkit.createProfileExact(id, null);
        if (texture != null) {
            profile.setProperty(texture);
        } else {
            // 已知 UUID，只读 Lophine 的本机档案缓存，不调用 update 或 complete。
            profile.completeFromCache(false, true);
        }
        if (profile.hasProperty("textures")) meta.setPlayerProfile(profile);
    }

    static void clear() {
        online.clear();
        synchronized (recent) { recent.clear(); }
    }
}
