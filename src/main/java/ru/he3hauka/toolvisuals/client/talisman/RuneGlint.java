package ru.he3hauka.toolvisuals.client.talisman;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import static net.minecraft.world.item.ItemDisplayContext.*;

public final class RuneGlint {
    public interface Layer {
        void toolvisuals$setRune(RunePalette.Shade shade);
    }



    private static final Map<int[], RunePalette.Shade> SUBMISSIONS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private RuneGlint() {}

    public static boolean visible(ItemDisplayContext display, HumanoidArm mainArm) {
        if (display == GUI) return true;
        if (mainArm == null) return false;
        return mainArm == HumanoidArm.RIGHT
                ? display == FIRST_PERSON_LEFT_HAND || display == THIRD_PERSON_LEFT_HAND
                : display == FIRST_PERSON_RIGHT_HAND || display == THIRD_PERSON_RIGHT_HAND;
    }

    public static int[] mark(int[] tints, RunePalette.Shade shade) {
        if (shade == null) return tints;
        var copy = tints.clone();
        SUBMISSIONS.put(copy, shade);
        return copy;
    }

    public static RunePalette.Shade lookup(int[] tints) {
        return SUBMISSIONS.get(tints);
    }
}
