package ru.he3hauka.toolvisuals.client.optimization;

import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import ru.he3hauka.toolvisuals.client.armor.ArmorTint;
import ru.he3hauka.toolvisuals.client.friends.Friends;
import ru.he3hauka.toolvisuals.client.hud.target.VisualTarget;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.potion.liquid.PotionLiquid;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class DetailLevel {
    static boolean distant(double distanceSquared, double range) {
        return distanceSquared > range * range;
    }

    public interface State {
        int toolvisuals$detail();
        void toolvisuals$detail(int flags);
    }

    private static final int ARMOR = 1;
    private static final int SHADOW = 2;

    static double range(double configured, boolean crowded) {
        return crowded ? Math.min(12, configured) : configured;
    }

    private static boolean low(Entity actor, double distance) {
        double configured = FramePolicy.distance(ToolVisualsClient.CONFIG.value(OPT_LOD_RANGE));
        if (!distant(distance, range(configured, MassPvp.active()))) return false;
        var client = Minecraft.getInstance();
        if (client.player == null || actor == client.player || actor.level() != client.level
                || actor == client.getCameraEntity() || actor == client.crosshairPickEntity
                || actor == VisualTarget.current() || ReplayScope.active()) return false;
        return !(actor instanceof Player player) || !Friends.renderAllowed(player)
                || ToolVisualsClient.FRIENDS.get(player.getGameProfile().name()) == null;
    }

    public static boolean trim(Entity actor) {
        var client = Minecraft.getInstance();
        if (!FramePolicy.enabled(OPT_SMART_TEXTURES) || client.player == null || actor == client.player
                || actor.level() != client.level || ReplayScope.active()) return false;
        return low(actor, actor.distanceToSqr(client.player));
    }

    public static boolean omitAccessories(Entity actor, double distance) {
        if (!FramePolicy.enabled(OPT_SMART_COSMETICS)) return false;
        if (!MassPvp.active() && actor.level().players().size() <= 12) return false;
        if (!low(actor, distance)) return false;
        int nearer = 0;
        var viewer = Minecraft.getInstance().player;
        for (var player : actor.level().players()) {
            if (player == viewer || player == actor || !player.isAlive() || player.isSpectator()
                    || player.isInvisibleTo(viewer) || player.distanceToSqr(viewer) >= distance) continue;
            if (++nearer >= 8) return true;
        }
        return false;
    }

    public static boolean simplified(Entity actor, double distance) {
        return Optimizations.enabled(OPT_ENTITY_LOD) && low(actor, distance);
    }

    public static int flags(Entity actor) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.level != actor.level() || actor == client.player) return 0;
        boolean armor = actor instanceof Player && Optimizations.enabled(OPT_ARMOR_LOD);
        boolean shadow = Optimizations.enabled(OPT_SMART_SHADOWS);
        if (!armor && !shadow) return 0;
        double distance = actor.distanceToSqr(client.player);
        if (shadow && actor instanceof ItemEntity && distance > 36 && actor != client.crosshairPickEntity
                && !ReplayScope.active()) return SHADOW;
        if (!low(actor, distance)) return 0;
        return (armor ? ARMOR : 0) | (shadow ? SHADOW : 0);
    }

    public static boolean armor(Object state) {
        return state instanceof State data && (data.toolvisuals$detail() & ARMOR) != 0
                && (!(state instanceof ArmorTint.Preview p) || !p.toolvisuals$armorPreview());
    }

    public static boolean shadow(Object state) {
        return state instanceof State data && (data.toolvisuals$detail() & SHADOW) != 0;
    }

    public static void glint(ItemStackRenderState state, ItemStack stack, ItemDisplayContext display, Object owner) {
        if (display != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && display != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return;
        if (!Optimizations.enabled(OPT_SMART_GLINT) || !(owner instanceof Player actor)
                || stack.is(Items.TOTEM_OF_UNDYING) || !stack.hasFoil()) return;
        var client = Minecraft.getInstance();
        if (client.player == null || actor == client.player || actor.level() != client.level
                || !low(actor, actor.distanceToSqr(client.player))) return;
        if (state instanceof PotionLiquid.Layers layers) {
            for (int i = 0; i < layers.toolvisuals$potionLayerCount(); i++)
                layers.toolvisuals$potionLayers()[i].setFoilType(ItemStackRenderState.FoilType.NONE);
        }
    }
}
