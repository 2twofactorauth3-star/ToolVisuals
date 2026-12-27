package ru.he3hauka.toolvisuals.client.animation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record DanceClip(String name, List<Key> frames) {
    public static final int LIMIT = 12;

    public DanceClip {
        if (name.length() > 24 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid clip name");
        }
        frames = List.copyOf(frames);
        if (frames.isEmpty() || frames.size() > LIMIT) throw new IllegalArgumentException("Invalid frame count");
    }

    public static DanceClip empty() {
        return new DanceClip("", List.of(new Key(20, Collections.nCopies(21, 0), 0)));
    }

    public record Key(int ticks, List<Integer> angles, int lift) {
        public Key {
            angles = List.copyOf(angles);
            if (angles.size() != 21 || angles.stream().anyMatch(a -> a < -180 || a > 180)
                    || ticks < 2 || ticks > 100 || lift < -30 || lift > 60) {
                throw new IllegalArgumentException("Invalid pose");
            }
        }

        public Key rotate(int index, int degrees) {
            var next = new ArrayList<>(angles);
            next.set(index, degrees);
            return new Key(ticks, next, lift);
        }

        public Key mirrored() {
            var next = new ArrayList<Integer>(21);
            for (int joint : new int[]{0, 1, 3, 2, 5, 4, 6}) {
                next.add(angles.get(joint * 3));
                next.add(-angles.get(joint * 3 + 1));
                next.add(-angles.get(joint * 3 + 2));
            }
            return new Key(ticks, next, lift);
        }

        private EmotePose.Rotation joint(int start) {
            return EmotePose.rotation(angles.get(start), angles.get(start + 1), angles.get(start + 2));
        }

        public EmotePose pose() {
            return new EmotePose(joint(0), joint(3), joint(6), joint(9), joint(12), joint(15), joint(18), lift / 100f, 1);
        }
    }

    public int duration() {
        int total = 0;
        for (Key key : frames) total += key.ticks;
        return total;
    }

    public int index(double age) {
        for (int i = 0; i < frames.size(); i++) {
            age -= frames.get(i).ticks;
            if (age < 0) return i;
        }
        return 0;
    }

    public EmotePose sample(double age) {
        int i = index(age);
        for (int j = 0; j < i; j++) age -= frames.get(j).ticks;
        var key = frames.get(i);
        var from = key.pose();
        var to = frames.get((i + 1) % frames.size()).pose();
        return EmotePose.mix(from, to, age / key.ticks, EmotePose.rootOffset(from, to));
    }

    EmotePose playback(double age) {
        var pose = sample(age);
        double fade = Math.min(5, duration() * .25);
        double strength = Math.min(age, duration() - age) / fade;
        return strength >= 1 ? pose : EmotePose.mix(EmotePose.NEUTRAL, pose, strength, EmotePose.Rotation.ZERO);
    }
}
