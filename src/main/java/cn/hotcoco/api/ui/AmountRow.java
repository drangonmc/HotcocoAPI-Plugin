package cn.hotcoco.api.ui;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * 七格调节条的不可变草稿。三档步长从小到大排列，小档靠近中央。
 * 金额使用十进制计算。按键只调整草稿，不转账、不扣物品。
 */
public final class AmountRow {
    private static final List<BigDecimal> DEFAULT_STEPS = List.of(BigDecimal.ONE, BigDecimal.TEN, BigDecimal.valueOf(50));
    private static final List<Integer> DEFAULT_FACTORS = List.of(1, 10, 100);
    private final String label;
    private final String unit;
    private final BigDecimal value;
    private final BigDecimal min;
    private final BigDecimal max;
    private final List<BigDecimal> steps;
    private final List<Integer> factors;
    private final int index;
    private final boolean money;

    private AmountRow(String label, String unit, BigDecimal value, BigDecimal min, BigDecimal max,
                      List<BigDecimal> steps, List<Integer> factors, int index, boolean money) {
        this.label = label;
        this.unit = unit;
        this.value = value;
        this.min = min;
        this.max = max;
        this.steps = steps;
        this.factors = factors;
        this.index = index;
        this.money = money;
    }

    public static AmountRow of(String label, String unit, long value, long min, long max) {
        return of(label, unit, BigDecimal.valueOf(value), BigDecimal.valueOf(min), BigDecimal.valueOf(max));
    }

    public static AmountRow of(String label, String unit, BigDecimal value, BigDecimal min, BigDecimal max) {
        if (label.isBlank() || value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException("请提供名称和范围内的初始值");
        }
        boolean currency = switch (Objects.requireNonNull(unit)) {
            case "金币", "银币", "铜币", "点券", "元" -> true;
            default -> false;
        };
        return new AmountRow(label, unit, value, min, max, DEFAULT_STEPS, DEFAULT_FACTORS, 0, currency);
    }

    /** 自定义货币可显式指定金额配色，保持范围、精度与当前倍率不变。 */
    public AmountRow asMoney() {
        return money ? this : new AmountRow(label, unit, value, min, max, steps, factors, index, true);
    }

    public AmountRow steps(BigDecimal small, BigDecimal medium, BigDecimal large) {
        if (small.signum() <= 0 || small.compareTo(medium) >= 0 || medium.compareTo(large) >= 0) {
            throw new IllegalArgumentException("三档步长须为递增的正数");
        }
        return new AmountRow(label, unit, value, min, max, List.of(small, medium, large), factors, index, money);
    }

    public AmountRow multipliers(int... values) {
        var options = java.util.Arrays.stream(values).boxed().toList();
        if (options.isEmpty() || options.stream().anyMatch(f -> f <= 0)
                || options.stream().distinct().count() != options.size()) {
            throw new IllegalArgumentException("倍率应为不重复的正整数");
        }
        return new AmountRow(label, unit, value, min, max, steps, options, 0, money);
    }

    public boolean isMoney() { return money; }
    public BigDecimal value() { return value; }
    public BigDecimal minimum() { return min; }
    public BigDecimal maximum() { return max; }
    public String label() { return label; }
    public String unit() { return unit; }
    public int factor() { return factors.get(index); }
    public String formatted() { return (value.toPlainString() + " " + unit).stripTrailing(); }

    /** 左三格 -3/-2/-1，中央 0 换倍率，右三格 1/2/3。超过范围时只调至边界。 */
    public AmountRow press(int offset) {
        if (offset < -3 || offset > 3) throw new IllegalArgumentException("按键必须位于中心左右三格内");
        if (offset == 0) {
            if (factors.size() == 1) return this;
            return new AmountRow(label, unit, value, min, max, steps, factors, (index + 1) % factors.size(), money);
        }
        BigDecimal delta = steps.get(Math.abs(offset) - 1).multiply(BigDecimal.valueOf(factor()));
        BigDecimal target = (offset < 0 ? value.subtract(delta) : value.add(delta)).max(min).min(max);
        if (value.compareTo(target) == 0) return this;
        if (target.scale() < value.scale()) target = target.setScale(value.scale());
        return new AmountRow(label, unit, target, min, max, steps, factors, index, money);
    }
}
