package ru.he3hauka.toolvisuals.client.optimization;

import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.animation.Emote;
import ru.he3hauka.toolvisuals.animation.PairEmote;
import ru.he3hauka.toolvisuals.client.animation.EmotePose;
import ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.AccessoryModels;
import ru.he3hauka.toolvisuals.client.diagnostics.error.ClientErrors;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry;
import ru.he3hauka.toolvisuals.client.effects.KillEffects;
import ru.he3hauka.toolvisuals.client.effects.KillGeometry;
import ru.he3hauka.toolvisuals.cosmetic.accessory.AccessoryLook;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_ANIMATION_PRELOAD;

public final class AnimationPreload {
    private static Queue<Runnable> jobs;

    static Queue<Runnable> queue() {
        var result = new ArrayDeque<Runnable>();
        for (int i = 0; i < 5; i++) {
            int style = i;
            result.add(() -> warmEffect(style, 4));
        }
        result.add(() -> warmEffect(0, KillEffects.IMPACT + 4));
        for (var item : AccessoryLook.Back.values()) {
            if (item == AccessoryLook.Back.NONE) continue;
            result.add(() -> AccessoryModels.wing(item, false));
            result.add(() -> AccessoryModels.wing(item, true));
        }
        for (var item : AccessoryLook.Head.values()) {
            if (item == AccessoryLook.Head.NONE) continue;
            result.add(() -> AccessoryModels.headpiece(item, false));
            result.add(() -> AccessoryModels.headpiece(item, true));
        }
        for (var emote : Emote.values()) result.add(() -> EmotePose.sample(emote, 4));
        for (var pair : PairEmote.values()) result.add(() -> EmotePose.samplePair(pair, 4, true));
        return result;
    }

    private static void warmEffect(int style, double age) {
        var burst = new KillEffects.Burst(Vec3.ZERO, new Vec3(4, 4, 9), 0, style);
        var frame = new EffectGeometry.Frame(null, age, Vec3.ZERO, new Vec3(1, 0, 0),
                new Vec3(0, 1, 0), 0, 0, 0, 0, 0, 0, 0, 0, 0);
        KillGeometry.emit(java.util.List.of(burst), frame, (x, y, z, color) -> {});
    }

    public static boolean pending() {
        return Optimizations.enabled(OPT_ANIMATION_PRELOAD) && (jobs == null || !jobs.isEmpty());
    }

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || client.isPaused()) return;
        try {
            if (jobs == null) jobs = queue();
            if (!jobs.isEmpty()) jobs.remove().run();
        } catch (RuntimeException error) {
            jobs = new ArrayDeque<>();
            ClientErrors.report("Animation preload", error);
        }
    }
}
