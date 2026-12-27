package ru.he3hauka.toolvisuals.client.hud.agents;

import java.util.EnumMap;
import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.hud.layout.HudElement;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class HudAgents {
    private static final EnumMap<VisualModule, VisualSetting> OPTIONS = new EnumMap<>(VisualModule.class);
    private static final EnumSet<VisualModule> SELECTED = EnumSet.noneOf(VisualModule.class);
    private static final State GAME = new State();
    private static final State EDITOR = new State();
    private static State state;
    private static boolean enabled;

    private static final class State {
        final AgentGroup group = new AgentGroup();
        final AgentSurfaces surfaces = new AgentSurfaces();
        Object level;

        void clear() {
            group.reset();
            surfaces.reset();
            level = null;
        }
    }

    static {
        for (var option : VisualSetting.values()) {
            if (option == AGENT_SLEEP || option == AGENT_ROAM || option == AGENT_CHEER) continue;
            if (option.module == VisualModule.AGENTS && option.kind == VisualSetting.Kind.BOOLEAN)
                OPTIONS.put(VisualModule.valueOf(option.name().substring("AGENT_".length())), option);
        }
    }

    public static void clear() {
        enabled = false;
        GAME.clear();
        EDITOR.clear();
        SELECTED.clear();
    }

    public static void begin() {
        var config = ToolVisualsClient.CONFIG;
        state = HudPlacement.preview() ? EDITOR : GAME;
        enabled = config.active(VisualModule.AGENTS);
        if (!enabled) {
            if (GAME.level != null) GAME.clear();
            if (EDITOR.level != null) EDITOR.clear();
            return;
        }
        var level = Minecraft.getInstance().level;
        if (state.level != level) state.clear();
        state.level = level;
        state.surfaces.begin();
        SELECTED.clear();
        for (var entry : OPTIONS.entrySet()) {
            if (config.flag(entry.getValue())) SELECTED.add(entry.getKey());
        }
    }

    public static boolean collecting() {
        return enabled;
    }

    public static void surface(HudElement element, float x, float y, float width, float height, float corner) {
        if (!enabled || element == null) return;
        boolean selected = SELECTED.isEmpty() || SELECTED.contains(element.module);
        state.surfaces.add(element, x, y, width, height, corner, selected);
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (!enabled) return;
        enabled = false;
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || client.level == null) {
            state.clear();
            return;
        }
        var config = ToolVisualsClient.CONFIG;
        var window = client.getWindow();
        float size = Math.clamp(window.getHeight() / 640f, 1, 3) * config.number(AGENT_SIZE) / window.getGuiScale();
        double now = System.nanoTime() * 1e-9;
        boolean active = player.isSwinging() || player.isUsingItem() || player.isShiftKeyDown()
                || client.options.keyJump.isDown();
        int width = g.guiWidth();
        int height = g.guiHeight();
        int count = (int)config.value(AGENT_COUNT);
        int first = (int)config.value(AGENT_SKIN);
        boolean roam = config.flag(AGENT_ROAM);
        var group = state.group;
        group.distribute(state.surfaces.resolve(size, width, height), size, count);
        for (int i = 0; i < count; i++) {
            var route = group.route(i);
            var motion = route.advance(player, now, config.number(AGENT_SPEED),
                    player.position(), player.getYRot(), player.getXRot(),
                    active, config.flag(AGENT_SLEEP), config.flag(AGENT_CHEER));
            var point = route.location(group.lane(i), size, width, height, motion, i, roam);
            if (point == null) continue;
            boolean below = state.surfaces.below(route.support());
            float y = below ? point.y() : Math.max(0, point.y() - (float)motion.lift() * size);
            g.pose().pushMatrix();
            try {
                g.pose().translate(point.x(), y);
                g.pose().scale(size, size);
                AgentSprite.draw(g, AgentSkin.at(first + i), motion, point.direction(), i, below);
            } finally {
                g.pose().popMatrix();
            }
        }
    }

    public static void win() {
        GAME.group.win(System.nanoTime() * 1e-9);
    }
}
