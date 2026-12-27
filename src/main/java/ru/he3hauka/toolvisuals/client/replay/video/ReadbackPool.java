package ru.he3hauka.toolvisuals.client.replay.video;

import java.util.ArrayDeque;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ReadbackPool<T> {
    private final ArrayDeque<T> available = new ArrayDeque<>();
    private final Consumer<T> dispose;
    private long size;

    ReadbackPool(Consumer<T> dispose) {
        this.dispose = dispose;
    }

    T acquire(long bytes, Supplier<T> allocate) {
        if (size != bytes) release();
        size = bytes;
        return available.isEmpty() ? allocate.get() : available.removeFirst();
    }

    void recycle(T buffer, long bytes, boolean enabled) {
        if (enabled && size == bytes && available.size() < 4) available.addLast(buffer);
        else dispose.accept(buffer);
    }

    void release() {
        size = 0;
        while (!available.isEmpty()) dispose.accept(available.removeFirst());
    }
}
