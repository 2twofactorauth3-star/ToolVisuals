package ru.he3hauka.toolvisuals.client.animation;

import ru.he3hauka.toolvisuals.animation.Emote;
import static ru.he3hauka.toolvisuals.client.animation.EmotePose.*;
import static ru.he3hauka.toolvisuals.client.animation.TrendDances.Beat.*;

final class TrendDances {
    private TrendDances() {}


    enum Beat {
        CROSS(-84, -38, 6, -98, 36, -4, -12, 4, 10, 0),
        OPEN(-34, 8, 78, -34, -8, -78, 4, 4, 0, 0),
        REACH(-158, 0, 28, -32, 8, -20, -32, 0, -22, .04),
        FRAME(-118, -15, 36, -104, 24, -23, 0, -9, 20, 0),
        LOW(-20, -12, 24, -22, 12, -24, -14, -14, 0, -.09),
        KICK(-32, 8, 22, -85, 30, -15, -52, 4, 16, .025),
        SWEEP(-82, 45, 28, -78, 52, -2, 6, -8, 26, 0),
        POP(-112, -15, 18, -56, -10, -40, -8, 8, -15, .02),
        VEE(-150, 0, 48, -150, 0, -48, -16, -16, 0, .13),
        TAP(-28, 12, 9, -60, 0, -12, 25, -5, -12, 0),
        PULSE(-92, -22, 19, -92, 22, -19, 0, -12, 7, .01),
        DRUM(-116, -6, 8, -36, 12, -18, 0, -25, -9, 0),
        LUNGE(-16, 0, 60, -125, 0, -22, -25, 16, 26, -.035),
        POINT(-95, 4, 22, -12, 12, -8, -20, 0, -19, .01);

        final EmotePose pose;

        Beat(int rx, int ry, int rz, int lx, int ly, int lz, int knee, int heel, int twist, double height) {
            double tilt = twist * .28;
            pose = new EmotePose(rotation(-height * 60, -twist * .8, -tilt),
                    rotation(-height * 90, twist * .24, 0), rotation(rx, ry, rz), rotation(lx, ly, lz),
                    rotation(knee, 0, 6 + tilt), rotation(heel, 0, -6 + tilt),
                    rotation(-height * 36, twist, tilt), (float)height, 1);
        }
    }

    private static Beat[] beats(Beat... moves) { return moves; }

    private static final java.util.Map<Emote, Beat[]> STEPS = steps();

    private static java.util.Map<Emote, Beat[]> steps() {
        var map = new java.util.EnumMap<Emote, Beat[]>(Emote.class);
        map.put(Emote.CROSS_POP, beats(CROSS, OPEN, CROSS, POP, SWEEP, LOW, REACH, POP));
        map.put(Emote.HEEL_SWITCH, beats(TAP, KICK, TAP, LOW, TAP, LUNGE, KICK, TAP));
        map.put(Emote.SNAP_STEP, beats(POINT, POP, POINT, TAP, SWEEP, POP, LOW, VEE));
        map.put(Emote.CAMERA_POSE, beats(FRAME, FRAME, SWEEP, POINT, CROSS, FRAME, VEE, FRAME));
        map.put(Emote.BASS_DROP, beats(VEE, OPEN, LOW, LOW, POP, LOW, REACH, LOW));
        map.put(Emote.SKY_PUNCH, beats(LOW, REACH, POP, REACH, VEE, TAP, REACH, KICK));
        map.put(Emote.MIRROR_MOVE, beats(SWEEP, FRAME, OPEN, FRAME, SWEEP, LUNGE, POINT, FRAME));
        map.put(Emote.SLIDE_BEAT, beats(LUNGE, TAP, SWEEP, LUNGE, LOW, KICK, OPEN, TAP));
        map.put(Emote.DRUM_ROLL, beats(DRUM, POP, DRUM, CROSS, DRUM, REACH, LOW, DRUM));
        map.put(Emote.HEART_STEP, beats(PULSE, OPEN, PULSE, PULSE, FRAME, TAP, VEE, PULSE));
        map.put(Emote.ZIG_ZAG, beats(POP, SWEEP, LUNGE, REACH, TAP, POP, KICK, SWEEP));
        map.put(Emote.FREEZE_STEP, beats(KICK, POINT, POINT, LOW, VEE, FRAME, FRAME, CROSS));
        return map;
    }

    private static EmotePose frame(Beat[] sequence, int count) {
        var pose = sequence[count % 8].pose;
        return (count & 8) == 0 ? pose : pose.mirrored();
    }

    static EmotePose sample(Emote emote, double ticks) {
        double time = Double.isFinite(ticks) ? Math.clamp(ticks, 0, emote.duration) : 0;
        double beat = time * 16 / emote.duration;
        int index = (int)beat;
        var sequence = STEPS.get(emote);
        var pose = mix(frame(sequence, index), frame(sequence, index + 1), beat - index, Rotation.ZERO);
        float weight = (float)ease(Math.min(time, emote.duration - time) / 8);
        float bounce = (float)(.018 * (1 - Math.cos(beat * Math.TAU)));
        return new EmotePose(pose.head, pose.body, pose.rightArm, pose.leftArm, pose.rightLeg, pose.leftLeg,
                scale(pose.root, weight), (pose.lift + bounce) * weight, weight);
    }
}
