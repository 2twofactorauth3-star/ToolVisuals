package ru.he3hauka.toolvisuals.client.animation;

import ru.he3hauka.toolvisuals.animation.Emote;
import ru.he3hauka.toolvisuals.animation.PairEmote;

public final class EmotePose {
    public record Rotation(float x, float y, float z) {
        public static final Rotation ZERO = new Rotation(0, 0, 0);
    }

    public static final EmotePose NEUTRAL = new EmotePose(Rotation.ZERO, Rotation.ZERO, Rotation.ZERO,
            Rotation.ZERO, Rotation.ZERO, Rotation.ZERO, Rotation.ZERO, 0, 0);
    public final Rotation head, body, rightArm, leftArm, rightLeg, leftLeg, root;
    public final float lift, weight;

    EmotePose(Rotation head, Rotation body, Rotation rightArm, Rotation leftArm, Rotation rightLeg,
                      Rotation leftLeg, Rotation root, float lift, float weight) {
        this.head = head;
        this.body = body;
        this.rightArm = rightArm;
        this.leftArm = leftArm;
        this.rightLeg = rightLeg;
        this.leftLeg = leftLeg;
        this.root = root;
        this.lift = lift;
        this.weight = weight;
    }

    static Rotation rotation(double x, double y, double z) {
        return new Rotation((float) Math.toRadians(x), (float) Math.toRadians(y), (float) Math.toRadians(z));
    }

    public static EmotePose sample(Emote emote, double ticks) {
        return emote.group == ru.he3hauka.toolvisuals.animation.EmoteGroup.TRENDS
                ? TrendDances.sample(emote, ticks) : SoloPoses.sample(emote, ticks);
    }

    public EmotePose mirrored() {
        return new EmotePose(mirror(head),mirror(body),mirror(leftArm),mirror(rightArm),mirror(leftLeg),mirror(rightLeg),mirror(root),lift,weight);
    }

    public static EmotePose samplePair(PairEmote emote, double ticks, boolean second) {
        if (!Double.isFinite(ticks)) ticks = 0;
        var base = sample(emote.animation, ticks);
        double t = Math.clamp(ticks / emote.animation.duration, 0, 1), wave = Math.sin(t * Math.TAU * 3);
        Rotation head = base.head, right = base.rightArm, left = base.leftArm, root = base.root;
        switch (emote) {
            case HUG -> { right = rotation(-80, -35, 8); left = rotation(-80, 35, -8); head = rotation(4, 0, second ? -9 : 9); }
            case KISS -> { double lean = ease(t / .3) * (1 - ease((t - .7) / .3)); head = rotation(5, 0, second ? -10 : 10); right = rotation(-55, -18, 8); left = rotation(-55, 18, -8); root = rotation(5 * lean, 0, 0); }
            case HANDSHAKE -> { right = rotation(-65 + 4 * wave, -18, 6); left = rotation(0, 0, -3); head = rotation(3, 0, 0); }
            case HIGH_FIVE -> { right = rotation(-128 + 3 * wave, -8, 0); left = rotation(0, 0, -5); head = rotation(-6, 0, 0); }
            case DANCE -> { right = rotation(-65 + 3 * wave, -30, 8); left = rotation(-65 - 3 * wave, 30, -8); root = rotation(0, 3 * wave, 2 * wave); }
            case HEART -> { right = rotation(-100, -35, 12); left = rotation(-100, 35, -12); head = rotation(3, 0, second ? -5 : 5); }
        }
        var pose = new EmotePose(head, base.body, right, left, base.rightLeg, base.leftLeg, scale(root, base.weight), base.lift, base.weight);
        return second && emote != PairEmote.HANDSHAKE ? pose.mirrored() : pose;
    }

    private static Rotation mirror(Rotation value){return new Rotation(value.x,-value.y,-value.z);}

    static double ease(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    static Rotation rootOffset(EmotePose from, EmotePose to) {
        return new Rotation(turnOffset(from.root.x, to.root.x), turnOffset(from.root.y, to.root.y), turnOffset(from.root.z, to.root.z));
    }

    private static float turnOffset(float from, float to) { return (float) (Math.rint((from - to) / Math.TAU) * Math.TAU); }

    static EmotePose mix(EmotePose from, EmotePose to, double progress, Rotation offset) {
        float t = (float) ease(progress);
        if (t <= 0) return from;
        if (t >= 1) return to;
        float first = from.weight * (1 - t), second = to.weight * t, weight = first + second;
        return new EmotePose(
                joint(from.head, to.head, first, second, weight), joint(from.body, to.body, first, second, weight),
                joint(from.rightArm, to.rightArm, first, second, weight), joint(from.leftArm, to.leftArm, first, second, weight),
                joint(from.rightLeg, to.rightLeg, first, second, weight), joint(from.leftLeg, to.leftLeg, first, second, weight),
                new Rotation(lerp(from.root.x, to.root.x + offset.x, t), lerp(from.root.y, to.root.y + offset.y, t), lerp(from.root.z, to.root.z + offset.z, t)),
                lerp(from.lift, to.lift, t), weight);
    }

    private static Rotation joint(Rotation from, Rotation to, float first, float second, float weight) {
        if (weight < .000001f) return Rotation.ZERO;
        return new Rotation((from.x * first + to.x * second) / weight, (from.y * first + to.y * second) / weight, (from.z * first + to.z * second) / weight);
    }

    static Rotation scale(Rotation value, float scale) { return new Rotation(value.x * scale, value.y * scale, value.z * scale); }
    private static float lerp(float from, float to, float t) { return from + (to - from) * t; }
}
