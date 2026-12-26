package cn.hotcoco.api.ui;

/** 页码从 1 开始。start 为首条记录下标，end 为不包含的末尾下标。 */
public final class Page {
    private final int number;
    private final int pages;
    private final int total;
    private final int start;
    private final int end;

    private Page(int total, int capacity, int requested) {
        if (total < 0 || capacity <= 0) throw new IllegalArgumentException("记录数量或每页容量无效");
        this.total = total;
        pages = Math.max(1, Math.ceilDiv(total, capacity));
        number = Math.clamp(requested, 1, pages);
        start = (number - 1) * capacity;
        end = start + Math.min(total - start, capacity);
    }

    public static Page of(int total, int capacity, int requested) { return new Page(total, capacity, requested); }
    public int total() { return total; }
    public int number() { return number; }
    public int pages() { return pages; }
    public int start() { return start; }
    public int end() { return end; }
    public boolean multiple() { return pages > 1; }
    public boolean hasPrevious() { return number > 1; }
    public boolean hasNext() { return number < pages; }
}
