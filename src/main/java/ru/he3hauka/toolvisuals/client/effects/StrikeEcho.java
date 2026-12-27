package ru.he3hauka.toolvisuals.client.effects;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.animation.death.AscensionTimeline;
import ru.he3hauka.toolvisuals.client.animation.death.SoulRenderState;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

public record StrikeEcho(UUID actor, int id, PlayerSkin skin, EntityType<?> type, float yaw) {
    static StrikeEcho capture(Player victim) {
        if (!(victim instanceof AbstractClientPlayer player) || player.isInvisible() || player.getSkin() == null)
            return null;
        return new StrikeEcho(player.getUUID(), player.getId(), player.getSkin(), player.getType(), player.getYRot());
    }

    public static void extract(LevelRenderState level) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || ReplayScope.active()
                || !ToolVisualsClient.CONFIG.active(VisualModule.KILL_EFFECTS) || NoRender.hides(RenderOption.PLAYERS)) return;
        for (var burst : KillEffects.snapshot()) {
            var echo = burst.echo();
            if (echo == null) continue;
            double age = level.gameTime - burst.start() + level.worldPartialTicks;
            if (age < 0 || age >= KillEffects.IMPACT) continue;
            var player = client.level.getPlayerByUUID(echo.actor);
            if (player != null && (player.isInvisible() || NoRender.hidesEntity(player))) continue;
            var pos = burst.center().add(0, -.85, 0);
            double distance = level.cameraRenderState.pos.distanceToSqr(pos);
            if (distance > 96 * 96) continue;
            var soul = new AscensionTimeline.Soul<>(echo.actor, echo.id, echo, pos.x, pos.y, pos.z, 0, 5, 0);
            float alpha = .6f + .08f * (float)Math.cos(age * .16);
            var frame = new AscensionTimeline.Frame(.025 * Math.sin(age * .16), alpha, .02);
            var state = new SoulRenderState(echo.skin, echo.type, echo.yaw, soul, frame, 0xb9dbff, 15728880);
            state.distanceToCameraSq = distance;
            level.entityRenderStates.add(state);
        }
    }
}
