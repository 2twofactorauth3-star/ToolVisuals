package ru.he3hauka.toolvisuals.client.replay.video;

import java.io.IOException;

interface VideoEncoder extends AutoCloseable {
    void write(int[] pixels, long index, long frames) throws IOException;
    void close() throws IOException;
}
