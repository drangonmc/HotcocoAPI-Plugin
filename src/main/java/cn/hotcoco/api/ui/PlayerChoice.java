package cn.hotcoco.api.ui;

import java.util.Objects;
import java.util.UUID;

/** 以 UUID 标识玩家。online 是选人时的状态，后续业务必须自行复查。 */
public record PlayerChoice(UUID id, String name, boolean online) {
    public PlayerChoice {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        if (name.isBlank() || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("玩家名应为非空单行");
        }
    }

    public PlayerChoice(UUID id, String name) { this(id, name, false); }
}
