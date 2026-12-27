package ru.he3hauka.toolvisuals.client.replay.video;

import java.io.IOException;

interface VideoEncoder extends AutoCloseable {
    void write(java.nio.ByteBuffer pixels, int width, int height, long index, long frames) throws IOException;
    void close() throws IOException;
}
