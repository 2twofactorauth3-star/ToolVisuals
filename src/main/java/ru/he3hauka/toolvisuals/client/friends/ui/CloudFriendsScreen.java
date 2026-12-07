package ru.he3hauka.toolvisuals.client.friends.ui;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import ru.he3hauka.toolvisuals.client.cloud.CloudScreen;
import ru.he3hauka.toolvisuals.client.cloud.CloudSocial;
import ru.he3hauka.toolvisuals.client.cloud.PublicCosmetics;
import ru.he3hauka.toolvisuals.client.friends.network.CloudFriendShare;
import ru.he3hauka.toolvisuals.client.friends.network.FriendItems;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.screen.VisualEditorScreen;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.network.friends.FriendWire;

public final class CloudFriendsScreen extends VisualEditorScreen {
    private record Contact(String subject, UUID actor) {}
    private CloudSocial.Scope scope;
    private List<Contact> contacts = List.of();
    private Set<String> activeFriends = Set.of();
    private List<ItemStack> armor = List.of(), inventory = List.of();
    private CompletableFuture<JsonObject> pending;
    private Consumer<JsonObject> completed;
    private Component status = Component.empty();
    private String code = "", invite;
    private long inviteExpiry, detailsExpiry;
    private int index;
    private String health = "";
    private boolean online;

    public CloudFriendsScreen(Screen parent) { super(parent, text("title")); }
    private static Component text(String key, Object... args) {
        return UiI18n.tr("toolvisuals.cloud_friends." + key, args);
    }

    @Override protected void init() {
        frame(500, 386);
        button(18, 336, 125, 29, text("back"), null, this::onClose, null);
        if (scope == null) {
            button(18, 67, 464, 33, text("connect"), null,
                    () -> minecraft.gui.setScreen(new CloudScreen(this, false)), null);
            return;
        }
        for (var field : CloudFriendShare.Field.values())
            button(18 + field.ordinal() * 117, 91, 112, 29, text(field.name().toLowerCase(Locale.ROOT)), null,
                    () -> CloudFriendShare.toggle(field), () -> CloudFriendShare.shares(field));
        field(24, 132, 208, code, 32, value -> code = value);
        action(248, 132, 109, text("accept"), this::accept);
        action(365, 132, 117, text("make_code"), this::makeCode);
        action(18, 170, 144, text("copy"), () -> {
            if (invite != null && System.currentTimeMillis() < inviteExpiry) minecraft.keyboardHandler.setClipboard(invite);
        }).active &= invite != null;
        action(170, 170, 149, text("refresh"), this::refresh);
        if (!contacts.isEmpty()) {
            action(18, 207, 32, Component.literal("‹"), () -> select(-1)).active &= contacts.size() > 1;
            action(59, 207, 32, Component.literal("›"), () -> select(1)).active &= contacts.size() > 1;
            action(325, 207, 157, text("remove"), this::remove);
        }
    }

    private ru.he3hauka.toolvisuals.client.gui.module.VisualsButton action(int x, int y, int width, Component label, Runnable callback) {
        var control = button(x, y, width, 28, label, null, callback, null);
        control.active = pending == null;
        return control;
    }

    @Override public void tick() {
        var current = CloudSocial.scope();
        if (!Objects.equals(scope, current)) {
            if (pending != null) pending.cancel(false);
            pending = null; completed = null;
            scope = current; contacts = List.of(); activeFriends = Set.of(); index = 0; invite = null;
            status = Component.empty();
            clearDetails();
            if (current != null) refresh();
            else rebuildWidgets();
            return;
        }
        if (pending == null || !pending.isDone()) return;
        var result = pending;
        var apply = completed;
        pending = null; completed = null;
        try { apply.accept(result.join()); }
        catch (RuntimeException error) { status = text("unavailable"); }
        if (pending == null) rebuildWidgets();
    }

    private void request(String method, String path, JsonObject body, Consumer<JsonObject> apply) {
        if (scope == null || pending != null) return;
        status = Component.empty();
        pending = CloudSocial.request(scope, method, path, body);
        completed = apply;
        rebuildWidgets();
    }

    private void refresh() {
        request("GET", "/friends", null, reply -> {
            var next = new ArrayList<Contact>();
            for (var row : reply.getAsJsonArray("friends")) {
                var friend = row.getAsJsonObject();
                String subject = friend.get("subjectId").getAsString();
                if (!subject.matches("tr_[0-9a-f]{32}")) continue;
                UUID actor = null;
                for (var binding : friend.getAsJsonArray("bindings")) {
                    var value = binding.getAsJsonObject();
                    if ("realm:toolrise".equals(value.get("namespace").getAsString())) {
                        actor = UUID.fromString(value.get("gameUuid").getAsString());
                        break;
                    }
                }
                next.add(new Contact(subject, actor));
            }
            contacts = List.copyOf(next);
            index = Math.min(index, Math.max(0, contacts.size() - 1));
            if (contacts.isEmpty()) { activeFriends = Set.of(); clearDetails(); return; }
            request("GET", "/friends/active", null, active -> {
                var ids = new java.util.HashSet<String>();
                for (var entry : active.getAsJsonArray("friends")) ids.add(entry.getAsJsonObject().get("subjectId").getAsString());
                activeFriends = Set.copyOf(ids);
                readDetails();
            });
        });
    }

    private void makeCode() {
        request("POST", "/friends/codes", null, reply -> {
            invite = reply.get("code").getAsString();
            inviteExpiry = reply.get("expiresAt").getAsLong();
            status = text("code_ready");
        });
    }

    private void accept() {
        String entered = code.strip().toLowerCase(Locale.ROOT);
        if (!entered.matches("[0-9a-f]{32}")) { status = text("bad_code"); return; }
        var body = new JsonObject();
        body.addProperty("code", entered);
        request("POST", "/friends/accept", body, reply -> { code = ""; refresh(); });
    }

    private void remove() {
        if (!contacts.isEmpty()) request("DELETE", "/friends/" + contacts.get(index).subject, null, reply -> refresh());
    }

    private void select(int offset) {
        index = Math.floorMod(index + offset, contacts.size());
        readDetails();
    }

    private void readDetails() {
        clearDetails();
        if (contacts.isEmpty()) return;
        request("GET", "/friends/" + contacts.get(index).subject + "/details", null, reply -> {
            var localHealth = reply.get("health");
            if (localHealth != null && localHealth.isJsonObject()) {
                var h = localHealth.getAsJsonObject();
                health = h.get("health").getAsFloat() + " / " + h.get("maximum").getAsFloat();
            }
            armor = items(reply, "armor", 4);
            inventory = items(reply, "inventory", 37);
            online = reply.has("online") && reply.get("online").getAsBoolean();
            detailsExpiry = System.nanoTime() + 6_000_000_000L;
        });
    }

    private void clearDetails() { health = ""; armor = inventory = List.of(); online = false; detailsExpiry = 0; }

    private static List<ItemStack> items(JsonObject reply, String key, int length) {
        var value = reply.get(key);
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != length) return List.of();
        var items = new ArrayList<FriendWire.Item>(length);
        for (var element : value.getAsJsonArray()) {
            if (element.isJsonNull()) { items.add(FriendWire.Item.EMPTY); continue; }
            var row = element.getAsJsonObject();
            items.add(new FriendWire.Item(row.get("key").getAsString(), row.get("count").getAsInt(),
                    row.get("damage").getAsInt(), row.get("maximum").getAsInt(), row.get("enchanted").getAsBoolean()));
        }
        return FriendItems.decode(items);
    }

    @Override protected void paint(GuiGraphicsExtractor graphics, int mx, int my) {
        if (scope == null) return;
        line(graphics, text("share_hint"), 18, 66, 464);
        if (invite != null && System.currentTimeMillis() < inviteExpiry) line(graphics, Component.literal(invite), 327, 177, 155);
        if (contacts.isEmpty()) line(graphics, text("empty"), 18, 208, 464);
        else {
            var contact = contacts.get(index);
            var player = contact.actor == null || minecraft.player == null || minecraft.level == null || !PublicCosmetics.supported(minecraft)
                    ? null : minecraft.level.getPlayerByUUID(contact.actor);
            var name = player == null || player.isSpectator() || player.isInvisibleTo(minecraft.player)
                    ? contact.subject.substring(3, 11) : player.getName().getString();
            line(graphics, Component.literal((index + 1) + "/" + contacts.size() + "  " + name), 100, 214, 215);
            if (detailsExpiry != 0 && System.nanoTime() - detailsExpiry < 0) {
                if (!health.isEmpty()) line(graphics, text("health_value", health), 18, 249, 205);
                if (online && activeFriends.contains(contact.subject)) line(graphics, text("online"), 18, 269, 205);
                for (int i = 0; i < armor.size(); i++) FriendInventoryPaint.small(graphics, palette, armor.get(i), px + 18 + i * 19, py + 294);
                if (inventory.size() == 37) {
                    FriendInventoryPaint.grid(graphics, palette, inventory, px + 246, py + 247);
                    FriendInventoryPaint.small(graphics, palette, inventory.get(36), px + 423, py + 247);
                }
            }
        }
        line(graphics, pending == null ? status : text("loading"), 156, 344, 326);
    }

    private void line(GuiGraphicsExtractor graphics, Component content, int x, int y, int width) {
        UiPaint.baseline(graphics, UiPaint.fit(graphics, content, width, .76f), px + x, py + y + 10, .76f, palette.text, 1);
    }
}
