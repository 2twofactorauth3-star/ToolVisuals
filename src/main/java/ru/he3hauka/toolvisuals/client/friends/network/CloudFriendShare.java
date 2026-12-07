package ru.he3hauka.toolvisuals.client.friends.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.EnumSet;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import ru.he3hauka.toolvisuals.client.cloud.CloudSocial;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.module.VisualModule;

public final class CloudFriendShare {
    public enum Field { PRESENCE, HEALTH, ARMOR, INVENTORY }
    private static final EnumSet<Field> CONSENT = EnumSet.noneOf(Field.class);
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final long UPDATE_INTERVAL = 6_000_000_000L;
    private static CloudSocial.Scope scope;
    private static String sessionId;
    private static CompletableFuture<JsonObject> pending;
    private static long sequence, nextUpdate, lastGeneration;
    private static boolean wasSharing, reduced, submittedEnabled;

    private CloudFriendShare() {}

    public static boolean shares(Field field) { return CONSENT.contains(field); }
    public static void toggle(Field field) {
        if (CloudSocial.scope() == null) return;
        if (CONSENT.remove(field)) reduced = true;
        else CONSENT.add(field);
    }

    public static void tick(Minecraft client) {
        var current = CloudSocial.scope();
        if (!Objects.equals(scope, current)) {
            if (pending != null) pending.cancel(false);
            pending = null;
            if (current != null && !current.sessionId().equals(sessionId)) {
                CONSENT.clear();
                sessionId = current.sessionId();
                sequence = 0;
                wasSharing = false;
            }
            if (current != null && current.generation() != lastGeneration) {
                wasSharing = false;
                lastGeneration = current.generation();
            }
            scope = current;
            nextUpdate = 0;
        }
        if (current == null || client.player == null || client.level == null) return;
        if (!ToolVisualsClient.CONFIG.available(VisualModule.FRIENDS_LIST) && !CONSENT.isEmpty()) {
            CONSENT.clear();
            reduced = true;
        }
        if (pending != null) {
            if (!pending.isDone()) return;
            if (!pending.isCompletedExceptionally() && !submittedEnabled) wasSharing = false;
            pending = null;
        }
        if (CONSENT.isEmpty() && !wasSharing) return;
        long now = System.nanoTime();
        if (!reduced && nextUpdate != 0 && now - nextUpdate < 0) return;
        nextUpdate = now + UPDATE_INTERVAL;
        reduced = false;
        submittedEnabled = !CONSENT.isEmpty();
        wasSharing |= submittedEnabled;
        pending = CloudSocial.request(current, "PUT", "/friends/self", snapshot(client, current.generation(), ++sequence));
    }

    public static JsonObject publication(long generation, long sequence, boolean presence, JsonObject health,
                                         JsonArray armor, JsonArray inventory) {
        var body = new JsonObject();
        body.addProperty("scopeGeneration", generation);
        body.addProperty("sequence", sequence);
        body.addProperty("presence", presence);
        body.add("health", health);
        body.add("armor", armor);
        body.add("inventory", inventory);
        return body;
    }

    private static JsonObject snapshot(Minecraft client, long generation, long sequence) {
        var player = client.player;
        JsonObject health = null;
        JsonArray armor = null, inventory = null;
        if (shares(Field.HEALTH)) {
            health = new JsonObject();
            float maximum = boundedHealth(player.getMaxHealth(), 2048);
            health.addProperty("health", boundedHealth(player.getHealth(), maximum));
            health.addProperty("maximum", maximum);
            health.addProperty("absorption", boundedHealth(player.getAbsorptionAmount(), 2048));
        }
        if (shares(Field.ARMOR)) {
            armor = new JsonArray(4);
            for (var slot : ARMOR) armor.add(item(player.getItemBySlot(slot)));
        }
        if (shares(Field.INVENTORY)) {
            inventory = new JsonArray(37);
            for (int i = 0; i < 36; i++) inventory.add(item(player.getInventory().getItem(i)));
            inventory.add(item(player.getOffhandItem()));
        }
        return publication(generation, sequence, shares(Field.PRESENCE), health, armor, inventory);
    }

    private static float boundedHealth(float value, float maximum) {
        return Float.isFinite(value) ? Math.clamp(value, 0, maximum) : 0;
    }

    private static JsonElement item(ItemStack stack) {
        if (stack.isEmpty()) return JsonNull.INSTANCE;
        String key = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (key.length() > 64 || !key.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return JsonNull.INSTANCE;
        var value = new JsonObject();
        value.addProperty("key", key);
        value.addProperty("count", Math.clamp(stack.getCount(), 1, 127));
        int maximum = Math.clamp(stack.getMaxDamage(), 0, 1000000);
        value.addProperty("maximum", maximum);
        value.addProperty("damage", Math.clamp(stack.getDamageValue(), 0, maximum));
        value.addProperty("enchanted", stack.isEnchanted());
        return value;
    }
}
