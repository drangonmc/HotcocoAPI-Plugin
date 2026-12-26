package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.ui.PlayerChoice;

import java.util.*;

/** 同名不同人仍有不同的 UUID。名称只用于展示和搜索。 */
final class Candidates {
    private Candidates() {}

    static List<PlayerChoice> sorted(Collection<PlayerChoice> values) {
        var unique = new HashMap<UUID, PlayerChoice>();
        for (var value : values) unique.put(value.id(), value);
        return unique.values().stream().sorted(Comparator.comparing(PlayerChoice::online).reversed()
                .thenComparing(PlayerChoice::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(PlayerChoice::id)).toList();
    }

    static List<PlayerChoice> filter(List<PlayerChoice> values, String search) {
        String needle = search.strip().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return values;
        return values.stream().filter(value -> value.name().toLowerCase(Locale.ROOT).contains(needle)
                || value.id().toString().equals(needle)).toList();
    }
}
