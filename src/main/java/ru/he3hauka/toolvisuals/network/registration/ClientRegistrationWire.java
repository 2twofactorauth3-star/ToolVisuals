package ru.he3hauka.toolvisuals.network.registration;

import java.nio.ByteBuffer;
import java.util.UUID;

/** Compatibility handshake used by the game server for rewards and placeholders. */
public final class ClientRegistrationWire {
    public static final String REQUEST_CHANNEL = "toolvisuals:playback_request_v3";
    public static final String REPLY_CHANNEL = "toolvisuals:playback_reply_v3";
    public static final int REQUEST_BYTES = 10;

    private ClientRegistrationWire() {}

    public static long requestId(byte[] bytes) {
        if (bytes == null || bytes.length != REQUEST_BYTES || bytes[0] != 0 || (bytes[9] & 0xfe) != 0) return 0;
        return Math.max(0, ByteBuffer.wrap(bytes).getLong(1));
    }

    public static byte[] accepted(long requestId, UUID server, UUID player, long epoch) {
        // The v3 reply carries a terminal state as its registration envelope.
        var buffer = ByteBuffer.allocate(72);
        buffer.putLong(requestId).put((byte) 0).put((byte) 0).put((byte) 1);
        uuid(buffer, server);
        uuid(buffer, player);
        buffer.putLong(epoch).putLong(0).put((byte) 0).putLong(0).putShort((short) -1).putShort((short) 0);
        return buffer.array();
    }

    private static void uuid(ByteBuffer buffer, UUID id) {
        buffer.putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits());
    }
}
