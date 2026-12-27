package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.KILL_EFFECTS;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

final class StrikeEngine extends AbstractTickableSoundInstance {
    private static final SoundEvent ENGINE = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("toolvisuals", "strike/engine"));
    private static final SoundEvent BLAST = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("toolvisuals", "strike/impact"));
    private final KillEffects.Burst burst;
    private final boolean impact;

    private StrikeEngine(KillEffects.Burst burst, boolean impact) {
        super(impact ? BLAST : ENGINE, SoundSource.PLAYERS, RandomSource.create());
        this.burst = burst;
        this.impact = impact;
        looping = false;
        update(0);
    }

    static void play(Minecraft client, KillEffects.Burst burst, boolean impact) {
        var config = ToolVisualsClient.CONFIG;
        if (config.flag(KILL_SOUND) && config.number(KILL_VOLUME) > 0)
            client.getSoundManager().play(new StrikeEngine(burst, impact));
    }

    private void update(long age) {
        var position = impact ? burst.center() : StrikeModel.position(burst.center(), burst.approach(), age);
        x = position.x;
        y = position.y;
        z = position.z;
        float t = (float)age / KillEffects.IMPACT;
        pitch = impact ? 1 : .982f + .034f * t;
        volume = (impact ? 1 : .37f + .57f * t * t) * ToolVisualsClient.CONFIG.number(KILL_VOLUME);
    }

    @Override public void tick() {
        var level = Minecraft.getInstance().level;
        var config = ToolVisualsClient.CONFIG;
        if (level == null || !config.active(KILL_EFFECTS) || !config.flag(KILL_SOUND)
                || ReplayScope.active() || !KillEffects.playing(burst)) {
            stop();
            return;
        }
        long age = level.getGameTime() - burst.start() - (impact ? KillEffects.IMPACT : 0);
        if (age < 0 || age >= (impact ? KillEffects.END - KillEffects.IMPACT : KillEffects.IMPACT)) stop();
        else update(age);
    }
}
