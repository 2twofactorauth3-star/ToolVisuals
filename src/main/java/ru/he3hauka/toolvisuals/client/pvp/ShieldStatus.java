package ru.he3hauka.toolvisuals.client.pvp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.hud.target.VisualTarget;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.SHIELD_STATUS;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.SHIELD_STATUS_SELF;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.SHIELD_STATUS_TARGET;

public final class ShieldStatus {
    public enum State {
        READY("ready", 0xff79e5a0), COOLDOWN("cooldown", 0xffff7581), UNKNOWN("unknown", 0xffb7adca);
        public final String key;
        public final int color;
        State(String key, int color) { this.key = key; this.color = color; }
    }

    private static final Identifier BREAK_SOUND = Identifier.parse("item.shield.break");
    private static final int VANILLA_ESTIMATE_TICKS = 100;
    private static ClientLevel level;
    private static Player observed;
    private static long lastBlocking, lastDisabled;
    private static boolean stoppedBlocking;

    private ShieldStatus() {}

    private static boolean enabled(Minecraft client) {
        return ToolVisualsClient.CONFIG.active(SHIELD_STATUS) && client.level != null && client.player != null
                && client.player.isAlive() && !client.player.isSpectator() && !ReplayScope.active();
    }

    public static void tick(Minecraft client) {
        Player target = null;
        if (enabled(client) && ToolVisualsClient.CONFIG.flag(SHIELD_STATUS_TARGET)
                && VisualTarget.current() instanceof Player player && remoteVisible(client, player)) target = player;
        if (level != client.level || observed != target) {
            level = client.level;
            observed = target;
            lastBlocking = lastDisabled = Long.MIN_VALUE;
            stoppedBlocking = false;
        }
        if (target == null) return;
        if (blocking(target)) {
            lastBlocking = level.getGameTime();
            if (stoppedBlocking) lastDisabled = Long.MIN_VALUE;
        } else if (lastDisabled != Long.MIN_VALUE) stoppedBlocking = true;
    }

    public static void event(ClientboundEntityEventPacket packet) {
        if (packet.getEventId() != 30 || observed == null || level == null || packet.getEntity(level) != observed) return;
        var client = Minecraft.getInstance();
        if (enabled(client) && remoteVisible(client, observed)) disabled();
    }

    public static void sound(ClientboundSoundPacket packet) {
        if (observed == null || level == null || lastBlocking == Long.MIN_VALUE
                || !BREAK_SOUND.equals(BuiltInRegistries.SOUND_EVENT.getKey(packet.getSound().value()))) return;
        var client = Minecraft.getInstance();
        if (!enabled(client) || !remoteVisible(client, observed)) return;
        var source = new Vec3(packet.getX(), packet.getY(), packet.getZ());
        long sinceBlocking = level.getGameTime() - lastBlocking;
        if (sinceBlocking < 0 || sinceBlocking > 6 || observed.position().distanceToSqr(source) > 1) return;
        var area = AABB.ofSize(source, 2, 2, 2);
        for (var player : level.getEntitiesOfClass(Player.class, area, candidate -> candidate != observed)) {
            if (!shield(player).isEmpty() && player.position().distanceToSqr(source) <= 1) return;
        }
        disabled();
    }

    private static void disabled() {
        long now = level.getGameTime();
        if (lastDisabled != Long.MIN_VALUE && now - lastDisabled <= 3) return;
        lastDisabled = now;
        stoppedBlocking = false;
    }

    private static boolean remoteVisible(Minecraft client, Player player) {
        return SmartAim.visiblePlayer(client, player) && player.distanceToSqr(client.player) <= 64
                && !shield(player).isEmpty() && client.player.hasLineOfSight(player);
    }

    private static ItemStack shield(Player player) {
        if (player.getUseItem().is(Items.SHIELD)) return player.getUseItem();
        if (player.getOffhandItem().is(Items.SHIELD)) return player.getOffhandItem();
        return player.getMainHandItem().is(Items.SHIELD) ? player.getMainHandItem() : ItemStack.EMPTY;
    }

    private static boolean blocking(Player player) {
        return player.isBlocking() && player.getUseItem().is(Items.SHIELD);
    }

    public static int estimatedRemaining(long now, long disabledAt) {
        if (disabledAt < 0 || now < disabledAt) return 0;
        return (int) Math.max(0, VANILLA_ESTIMATE_TICKS - (now - disabledAt));
    }

    public static State remoteState(boolean blocking, int estimate) {
        return estimate > 0 ? State.COOLDOWN : blocking ? State.READY : State.UNKNOWN;
    }

    public static int heldTint(Object owner, ItemStack stack, ItemDisplayContext display) {
        if (!(owner instanceof Player player) || !stack.is(Items.SHIELD)) return 0;
        if (!display.firstPerson() && display != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && display != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return 0;
        var client = Minecraft.getInstance();
        if (!enabled(client) || player.level() != client.level) return 0;
        if (player == client.player) {
            if (!ToolVisualsClient.CONFIG.flag(SHIELD_STATUS_SELF)) return 0;
            return (player.getCooldowns().isOnCooldown(stack) ? State.COOLDOWN : State.READY).color;
        }
        if (!ToolVisualsClient.CONFIG.flag(SHIELD_STATUS_TARGET) || player != observed || !remoteVisible(client, player)) return 0;
        var state = remoteState(blocking(player), estimatedRemaining(level.getGameTime(), lastDisabled));
        return state == State.UNKNOWN ? 0 : state.color;
    }

    public static void draw(GuiGraphicsExtractor graphics, UiPalette palette) {
        var client = Minecraft.getInstance();
        if (!enabled(client) || client.gui.screen() != null) return;
        int x = graphics.guiWidth() / 2, y = graphics.guiHeight() / 2 + 17;
        if (ToolVisualsClient.CONFIG.flag(SHIELD_STATUS_SELF)) {
            var stack = shield(client.player);
            if (!stack.isEmpty()) {
                boolean cooldown = client.player.getCooldowns().isOnCooldown(stack);
                float fraction = client.player.getCooldowns().getCooldownPercent(stack, 0);
                draw(graphics, palette, x, y, "self", cooldown ? State.COOLDOWN : State.READY, fraction, 0);
                y += 22;
            }
        }
        if (ToolVisualsClient.CONFIG.flag(SHIELD_STATUS_TARGET) && observed != null && remoteVisible(client, observed)) {
            int estimate = estimatedRemaining(level.getGameTime(), lastDisabled);
            draw(graphics, palette, x, y, "target", remoteState(blocking(observed), estimate),
                    estimate / (float) VANILLA_ESTIMATE_TICKS, estimate);
        }
    }

    private static void draw(GuiGraphicsExtractor graphics, UiPalette palette, int center, int y, String owner,
                             State state, float fraction, int estimate) {
        var title = UiI18n.tr("toolvisuals.shield_status." + owner);
        var label = estimate > 0
                ? UiI18n.tr("toolvisuals.shield_status.estimate", Math.ceil(estimate / 2d) / 10)
                : UiI18n.tr("toolvisuals.shield_status." + state.key);
        String text = title.getString() + "  " + label.getString();
        float width = UiPaint.textWidth(graphics, text, .76f) + 32, x = center - width / 2;
        UiPaint.rounded(graphics, x, y, width, 19, 5, palette.hudPanel);
        for (int row = 0; row < 11; row++) {
            int trim = Math.max(0, row - 5);
            UiPaint.rounded(graphics, x + 7 + trim, y + 4 + row, 12 - trim * 2, 1, .5f, state.color);
        }
        UiPaint.baseline(graphics, text, x + 24, UiPaint.textBaseline(graphics, y, 18, .76f), .76f, palette.text, 1);
        if (fraction > 0) UiPaint.rounded(graphics, x + 6, y + 16, (width - 12) * Math.clamp(fraction, 0, 1), 1.5f, .75f, state.color);
    }
}
