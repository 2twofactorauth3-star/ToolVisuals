package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import ru.he3hauka.toolvisuals.cosmetic.accessory.AccessoryLook;
import ru.he3hauka.toolvisuals.cosmetic.style.ColorPalette;

record CloudAppearance(String capeHash, AccessoryLook accessory, Boolean badge) {
    CloudAppearance(String capeHash, AccessoryLook accessory) {
        this(capeHash, accessory, null);
    }

    static CloudAppearance read(JsonObject body) {
        var cape = body.get("capeSha256");
        var look = body.get("accessory");
        String hash = cape.isJsonNull() ? null : cape.getAsString();
        if (hash != null && !hash.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid cape digest");
        var marker = body.get("badge");
        if (marker != null && (!marker.isJsonPrimitive() || !marker.getAsJsonPrimitive().isBoolean())) {
            throw new IllegalArgumentException("Invalid published badge");
        }
        return new CloudAppearance(hash, look.isJsonNull() ? null : readAccessory(look.getAsJsonObject()),
                marker == null ? null : marker.getAsBoolean());
    }

    JsonObject write() {
        var body = new JsonObject();
        if (capeHash == null) body.add("capeSha256", JsonNull.INSTANCE); else body.addProperty("capeSha256", capeHash);
        body.add("accessory", accessory == null ? JsonNull.INSTANCE : writeAccessory(accessory));
        if (badge != null) body.addProperty("badge", badge);
        return body;
    }

    private static AccessoryLook readAccessory(JsonObject body) {
        return new AccessoryLook(AccessoryLook.Back.byId(body.get("back").getAsInt()),
                AccessoryLook.Head.byId(body.get("head").getAsInt()),
                readPalette(body.getAsJsonObject("backColors")), readPalette(body.getAsJsonObject("headColors")),
                body.get("backScale").getAsFloat(), body.get("headScale").getAsFloat(), body.get("speed").getAsFloat(),
                body.get("animated").getAsBoolean());
    }

    private static JsonObject writeAccessory(AccessoryLook look) {
        var body = new JsonObject();
        body.addProperty("back", look.back().id);
        body.addProperty("head", look.head().id);
        body.add("backColors", writePalette(look.backColors()));
        body.add("headColors", writePalette(look.headColors()));
        body.addProperty("backScale", look.backScale());
        body.addProperty("headScale", look.headScale());
        body.addProperty("speed", look.speed());
        body.addProperty("animated", look.animated());
        return body;
    }

    private static ColorPalette readPalette(JsonObject body) {
        var values = body.getAsJsonArray("colors");
        if (values.isEmpty() || values.size() > ColorPalette.LIMIT) throw new IllegalArgumentException("Invalid palette");
        var colors = new ArrayList<Integer>(values.size());
        values.forEach(value -> colors.add(value.getAsInt()));
        return new ColorPalette(colors, ColorPalette.Mode.byId(body.get("mode").getAsInt()),
                ColorPalette.Space.byId(body.get("space").getAsInt()), body.get("duration").getAsDouble(),
                body.get("hold").getAsDouble(), body.get("phase").getAsDouble(), body.get("spread").getAsDouble(),
                body.get("smooth").getAsBoolean(), body.get("reverse").getAsBoolean());
    }

    private static JsonObject writePalette(ColorPalette palette) {
        var body = new JsonObject();
        var colors = new JsonArray();
        palette.colors.forEach(colors::add);
        body.add("colors", colors);
        body.addProperty("mode", palette.mode.id);
        body.addProperty("space", palette.space.id);
        body.addProperty("duration", palette.duration);
        body.addProperty("hold", palette.hold);
        body.addProperty("phase", palette.phase);
        body.addProperty("spread", palette.spread);
        body.addProperty("smooth", palette.smooth);
        body.addProperty("reverse", palette.reverse);
        return body;
    }
}
