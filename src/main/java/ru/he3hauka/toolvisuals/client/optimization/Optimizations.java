package ru.he3hauka.toolvisuals.client.optimization;

import java.util.EnumSet;
import java.util.List;
import ru.he3hauka.toolvisuals.client.config.ClientConfig;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.optimization.particles.ParticleFluids;
import ru.he3hauka.toolvisuals.client.optimization.network.NetworkOptimizations;
import ru.he3hauka.toolvisuals.client.optimization.text.PreparedTextCache;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class Optimizations {
    private static final VisualSetting[] FEATURES = {OPT_RECORDING, OPT_PREPARED_TEXT,OPT_UI_METRICS,OPT_PARTICLE_LIGHT,OPT_PARTICLE_FLUID,
            OPT_ENTITY_LOD, OPT_SMART_GLINT, OPT_SMART_HUD,
            OPT_SMART_BLUR, OPT_SMART_RADAR, OPT_ARMOR_LOD, OPT_SMART_SHADOWS,
            OPT_MASS_PVP, OPT_ANIMATION_PRELOAD, OPT_PERFORMANCE_ANALYZER,
            OPT_FAST_VISUALS,OPT_FAST_HUD,OPT_ENTITY_CULLING,OPT_BLOCK_ENTITY_CULLING,OPT_EFFECT_BUDGET,
            OPT_HIDDEN_FACES,OPT_STATIC_BLOCK_ENTITIES,OPT_CHUNK_BUDGET};
    private static final VisualSetting[] OPTIONAL = {OPT_DYNAMIC_RESOLUTION, OPT_SMART_TEXTURES,
            OPT_SMART_LIQUIDS, OPT_SMART_WEATHER, OPT_SMART_COSMETICS, OPT_AFK, OPT_FREEZE_DETECTOR};
    private static volatile EnumSet<VisualSetting> enabled = defaults();

    private static EnumSet<VisualSetting> defaults() {
        var result = EnumSet.copyOf(List.of(FEATURES));
        result.remove(OPT_PERFORMANCE_ANALYZER);
        return result;
    }
    public static boolean enabled(VisualSetting feature) { return enabled.contains(feature); }
    public static void update(ClientConfig config) {
        NetworkOptimizations.update(config);
        var next = EnumSet.noneOf(VisualSetting.class);
        if (config.active(VisualModule.OPTIMIZATION)) {
            for (var feature : FEATURES)
                if (config.flag(feature)) next.add(feature);
            for (var option : OPTIONAL)
                if (config.flag(option)) next.add(option);
        }
        if (enabled.equals(next)) return;
        enabled = next; PreparedTextCache.invalidate();
        ParticleFluids.invalidate();
    }
}
