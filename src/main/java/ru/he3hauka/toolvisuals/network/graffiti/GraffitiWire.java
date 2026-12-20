package ru.he3hauka.toolvisuals.network.graffiti;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public final class GraffitiWire {
    public static final String REQUEST = "toolvisuals:graffiti_c2s_v1";
    public static final String STATE = "toolvisuals:graffiti_s2c_v1";
    public static final int SIZE = 16, BYTES = 128, MAX = 24, RANGE = 24;
    public static final int FACE = 13, ENTRY = FACE + BYTES;
    public static final int MAX_REQUEST = 9 + ENTRY, MAX_REPLY = 10 + MAX * ENTRY;

    private GraffitiWire() {}


    public record Face(int x, int y, int z, int side) {
        public Face {
            if (side < 0 || side > 5 || Math.abs((long)x) > 30_000_000 || Math.abs((long)z) > 30_000_000
                    || y < -2048 || y > 2047) throw new IllegalArgumentException("Invalid block face");
        }

        public double distance(double px, double py, double pz) {
            double dx = x + .5 - px, dy = y + .5 - py, dz = z + .5 - pz;
            return dx * dx + dy * dy + dz * dz;
        }

        void write(ByteBuffer out) {
            out.putInt(x).putInt(y).putInt(z).put((byte)side);
        }

        static Face read(ByteBuffer in) {
            return new Face(in.getInt(), in.getInt(), in.getInt(), in.get());
        }
    }

    public static final class Drawing {
        private final byte[] data;

        public Drawing(byte[] data) {
            if (data.length != BYTES) throw new IllegalArgumentException("Invalid pixel count");
            this.data = data.clone();
        }

        public byte[] copy() { return data.clone(); }

        public int pixel(int x, int y) {
            return data[y * 8 + x / 2] >> ((x & 1) * 4) & 15;
        }

        public boolean empty() {
            for (byte b : data) if (b != 0) return false;
            return true;
        }

        static Drawing read(ByteBuffer in) {
            byte[] data = new byte[BYTES];
            in.get(data);
            return new Drawing(data);
        }
    }

    public record Mark(Face face, Drawing drawing) {}
    public record Request(long token, Face face, Drawing drawing) {}
    public record Reply(long token, boolean denied, List<Mark> marks) {}

    public static byte[] request(long token, Face face, Drawing drawing) {
        int kind = face == null ? 0 : drawing == null ? 1 : 2;
        var out = ByteBuffer.allocate(9 + (kind == 0 ? 0 : kind == 1 ? FACE : ENTRY));
        out.putLong(token).put((byte)kind);
        if (face != null) face.write(out);
        if (kind == 2) out.put(drawing.data);
        return out.array();
    }

    public static Request request(byte[] bytes) {
        if (bytes.length < 9 || bytes.length > MAX_REQUEST) throw new IllegalArgumentException();
        var in = ByteBuffer.wrap(bytes);
        long token = in.getLong();
        int kind = in.get();
        if (kind < 0 || kind > 2 || in.remaining() != (kind == 0 ? 0 : kind == 1 ? FACE : ENTRY))
            throw new IllegalArgumentException();
        Face face = kind == 0 ? null : Face.read(in);
        Drawing drawing = kind == 2 ? Drawing.read(in) : null;
        if (drawing != null && drawing.empty()) throw new IllegalArgumentException();
        return new Request(token, face, drawing);
    }

    public static byte[] reply(long token, boolean denied, List<Mark> marks) {
        if (marks.size() > MAX) throw new IllegalArgumentException();
        var out = ByteBuffer.allocate(10 + marks.size() * ENTRY);
        out.putLong(token).put((byte)(denied ? 1 : 0)).put((byte)marks.size());
        for (var entry : marks) {
            entry.face.write(out);
            out.put(entry.drawing.data);
        }
        return out.array();
    }

    public static Reply reply(byte[] bytes) {
        if (bytes.length < 10 || bytes.length > MAX_REPLY) throw new IllegalArgumentException();
        var in = ByteBuffer.wrap(bytes);
        long token = in.getLong();
        int denied = in.get(), count = in.get();
        if ((denied & ~1) != 0 || count < 0 || in.remaining() != count * ENTRY) throw new IllegalArgumentException();
        var marks = new ArrayList<Mark>(count);
        for (int i = 0; i < count; i++) marks.add(new Mark(Face.read(in), Drawing.read(in)));
        return new Reply(token, denied == 1, List.copyOf(marks));
    }
}
