package cn.hotcoco.api.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * 不可变的等距多色渐变。输入一律按纯文本处理，返回可直接用于聊天、物品或容器的组件。
 * 可跨线程复用颜色方案，不保存传入的玩家文本。
 */
public final class Gradient {
    public static final Gradient BRAND = of(0x38BDF8, 0x818CF8);

    private static final Pattern CHARACTER = Pattern.compile("\\X");
    private static final int MAX_RUNS = 256;
    private final int[] colors;
    private final boolean solid;

    private Gradient(int[] colors) {
        if (colors.length < 2) throw new IllegalArgumentException("渐变至少需要两种颜色");
        this.colors = colors;
        boolean same = true;
        for (int rgb : colors) {
            if ((rgb & 0xFF000000) != 0) throw new IllegalArgumentException("颜色必须是 24 位 RGB");
            same &= rgb == colors[0];
        }
        solid = same;
    }

    public static Gradient of(int... colors) {
        return new Gradient(colors.clone());
    }

    /** 接受 #RRGGBB 或 RRGGBB。 */
    public static Gradient hex(String... colors) {
        var stops = new int[colors.length];
        for (int i = 0; i < colors.length; i++) {
            String color = colors[i];
            int offset = color.startsWith("#") ? 1 : 0;
            if (color.length() - offset != 6) throw new IllegalArgumentException("颜色格式应为 #RRGGBB");
            stops[i] = HexFormat.fromHexDigits(color, offset, color.length());
        }
        return new Gradient(stops);
    }

    /** 使用可见字符簇作边界。长文本最多分为 256 段，同色相邻段合并。 */
    public Component text(String input) {
        if (input.isEmpty()) return Component.empty();
        if (solid || input.length() == 1) return paint(input, colors[0]);
        var cursor = CHARACTER.matcher(input);
        int count = 0;
        while (cursor.find()) count++;
        if (count <= 1) return paint(input, colors[0]);

        var result = Component.text();
        int steps = Math.min(count, MAX_RUNS);
        int previous = colors[0];
        int start = 0;
        int index = 0;
        int lastStep = 0;
        cursor.reset();
        while (cursor.find()) {
            int step = (int) ((long) index++ * steps / count);
            if (step == lastStep) continue;
            lastStep = step;
            int next = interpolate(step, steps - 1);
            if (previous != next) {
                result.append(paint(input.substring(start, cursor.start()), previous));
                previous = next;
                start = cursor.start();
            }
        }
        return result.append(paint(input.substring(start), previous)).build();
    }

    private static Component paint(String value, int rgb) {
        return Component.text(value, TextColor.color(rgb));
    }

    /** 先定位相邻色标，再对三个通道分别做定点插值，保证两端颜色精确。 */
    private int interpolate(int index, int intervals) {
        if (index == intervals) return colors[colors.length - 1];
        long position = (long) index * (colors.length - 1);
        int left = (int) (position / intervals);
        int weight = (int) (position % intervals);
        int a = colors[left];
        int b = colors[left + 1];
        int value = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int low = (a >> shift) & 255;
            int high = (b >> shift) & 255;
            int channel = (low * (intervals - weight) + high * weight + intervals / 2) / intervals;
            value |= channel << shift;
        }
        return value;
    }
}
