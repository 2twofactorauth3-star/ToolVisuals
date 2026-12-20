package ru.he3hauka.toolvisuals.relay.paper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import ru.he3hauka.toolvisuals.animation.network.PacketBudget;
import ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire;
import static ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.*;

final class GraffitiRelay implements Listener, PluginMessageListener {
    private static final BlockFace[] SIDES = {BlockFace.DOWN, BlockFace.UP, BlockFace.NORTH,
            BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST};
    private final JavaPlugin plugin;
    private final WallGallery gallery = new WallGallery();
    private final PacketBudget global = new PacketBudget(512, 512, System.nanoTime());
    private final Map<UUID, PacketBudget> budgets = new HashMap<>();

    GraffitiRelay(JavaPlugin plugin) {
        this.plugin = plugin;
        var messenger = plugin.getServer().getMessenger();
        messenger.registerIncomingPluginChannel(plugin, REQUEST, this);
        messenger.registerOutgoingPluginChannel(plugin, STATE);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        if (!REQUEST.equals(channel) || bytes.length < 9 || bytes.length > MAX_REQUEST) return;
        synchronized (budgets) {
            var id = player.getUniqueId();
            if (budgets.size() >= 4096 && !budgets.containsKey(id)) return;
            long now = System.nanoTime();
            if (!budgets.computeIfAbsent(id, k -> new PacketBudget(5, 3, now)).allowTogether(global, now)) return;
        }
        try {
            var request = GraffitiWire.request(bytes);
            player.getScheduler().run(plugin, task -> respond(player, request), null);
        } catch (IllegalArgumentException ignored) {

        }
    }

    private void respond(Player player, Request request) {
        if (!player.isOnline() || !player.getListeningPluginChannels().contains(STATE)) return;
        var location = player.getLocation();
        UUID world = player.getWorld().getUID();
        boolean denied = false;
        if (request.face() != null) {
            denied = !player.hasPermission("toolvisuals.graffiti") || !matches(player, request.face())
                    || !gallery.edit(world, player.getUniqueId(), request.face(), request.drawing(),
                            player.hasPermission("toolvisuals.graffiti.moderate"));
        }
        var marks = gallery.nearby(world, location.getX(), location.getY(), location.getZ());
        player.sendPluginMessage(plugin, STATE, GraffitiWire.reply(request.token(), denied, marks));
    }

    private boolean matches(Player player, Face face) {
        if (player.isDead() || player.getGameMode() == org.bukkit.GameMode.SPECTATOR) return false;
        var eye = player.getEyeLocation();
        if (face.distance(eye.getX(), eye.getY(), eye.getZ()) > 36) return false;
        var world = player.getWorld();
        if (!Bukkit.isOwnedByCurrentRegion(world, face.x() >> 4, face.z() >> 4)
                || !world.isChunkLoaded(face.x() >> 4, face.z() >> 4)) return false;
        var hit = player.rayTraceBlocks(5);
        if (hit == null || hit.getHitBlockFace() != SIDES[face.side()]) return false;
        Block block = hit.getHitBlock();
        return block != null && block.getX() == face.x() && block.getY() == face.y()
                && block.getZ() == face.z() && block.getType().isOccluding();
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        synchronized (budgets) { budgets.remove(event.getPlayer().getUniqueId()); }
    }

    private void clear(Block block) {
        gallery.remove(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broken(BlockBreakEvent event) { clear(event.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void placed(BlockPlaceEvent event) { clear(event.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void exploded(EntityExplodeEvent event) { event.blockList().forEach(this::clear); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void exploded(BlockExplodeEvent event) { event.blockList().forEach(this::clear); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pushed(BlockPistonExtendEvent event) { event.getBlocks().forEach(this::clear); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pulled(BlockPistonRetractEvent event) { event.getBlocks().forEach(this::clear); }
}
