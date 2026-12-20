package ru.he3hauka.toolvisuals.client.graffiti;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.chat.message.ChatMessages;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;
import static ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.*;

public final class GraffitiClient implements ClientModInitializer {
    private record Packet(Type<Packet> type, byte[] bytes) implements CustomPacketPayload {
        static final Type<Packet> OUT = new Type<>(Identifier.parse(REQUEST));
        static final Type<Packet> IN = new Type<>(Identifier.parse(STATE));

        static StreamCodec<FriendlyByteBuf, Packet> codec(Type<Packet> type, int max) {
            return StreamCodec.of((buf, packet) -> buf.writeBytes(packet.bytes), buf -> {
                if (buf.readableBytes() > max) throw new IllegalArgumentException("Graffiti payload too large");
                var bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new Packet(type, bytes);
            });
        }
    }

    private static ClientLevel level;
    private static boolean shared;
    private static int delay;
    private static long token, accepted;
    private static List<Mark> marks = List.of();
    private static boolean open;

    @Override public void onInitializeClient() {
        PayloadTypeRegistry.serverboundPlay().register(Packet.OUT, Packet.codec(Packet.OUT, MAX_REQUEST));
        PayloadTypeRegistry.clientboundPlay().register(Packet.IN, Packet.codec(Packet.IN, MAX_REPLY));
        ClientPlayNetworking.registerGlobalReceiver(Packet.IN, (packet, context) -> receive(packet.bytes));
        ClientTickEvents.END_CLIENT_TICK.register(GraffitiClient::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                dispatcher.register(literal("graffiti").executes(ctx -> {
                    open = true;
                    return 1;
                })));
    }

    public static boolean active() {
        return !ReplayScope.active() && ToolVisualsClient.CONFIG.active(VisualModule.GRAFFITI);
    }

    static boolean shared() { return shared; }

    private static void tick(Minecraft client) {
        boolean enabled = client.player != null && client.level != null && active();
        boolean online = enabled && client.getConnection() != null && ClientPlayNetworking.canSend(Packet.OUT);
        if (level != client.level || shared != online || !enabled) {
            level = client.level;
            shared = online;
            marks = List.of();
            accepted = ++token;
            delay = 0;
        }
        if (open) {
            open = false;
            if (enabled) client.gui.setScreen(new GraffitiScreen(null));
            else message("off");
        }
        if (!enabled) return;
        if (shared && --delay <= 0) send(null, null);
        if (!shared && !marks.isEmpty() && client.player.tickCount % 10 == 0) {
            var remaining = marks.stream().filter(mark -> valid(mark.face())).toList();
            if (remaining.size() != marks.size()) marks = remaining;
        }
    }

    static List<Mark> visible() {
        return level == Minecraft.getInstance().level && active() ? marks : List.of();
    }

    static boolean valid(Face face) {
        if (level == null) return false;
        var pos = new BlockPos(face.x(), face.y(), face.z());
        return level.hasChunkAt(pos) && level.getBlockState(pos).isSolidRender();
    }

    static String apply(Drawing drawing) {
        var client = Minecraft.getInstance();
        if (!active()) return "off";
        if (drawing != null && drawing.empty()) return "empty";
        if (client.level != level || client.player == null || client.player.isSpectator()
                || !(client.player.pick(5, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || client.player.getEyePosition().distanceToSqr(hit.getLocation()) > 25) return "aim";
        var pos = hit.getBlockPos();
        var face = new Face(pos.getX(), pos.getY(), pos.getZ(), hit.getDirection().ordinal());
        if (!valid(face)) return "aim";
        if (shared) send(face, drawing);
        else {
            var next = new ArrayList<>(marks);
            next.removeIf(mark -> mark.face().equals(face));
            if (drawing != null) next.add(new Mark(face, drawing));
            if (next.size() > MAX) next.removeFirst();
            marks = List.copyOf(next);
        }
        return null;
    }

    private static void send(Face face, Drawing drawing) {
        delay = 20;
        ClientPlayNetworking.send(new Packet(Packet.OUT, GraffitiWire.request(++token, face, drawing)));
    }

    private static void receive(byte[] bytes) {
        if (!shared || level != Minecraft.getInstance().level || !active()) return;
        try {
            var reply = GraffitiWire.reply(bytes);
            if (reply.token() <= accepted || reply.token() > token) return;
            accepted = reply.token();
            marks = reply.marks();
            if (reply.denied()) message("denied");
        } catch (IllegalArgumentException ignored) {

        }
    }

    private static void message(String key) {
        var client = Minecraft.getInstance();
        if (client.player != null) ChatMessages.notice("graffiti." + key);
    }
}
