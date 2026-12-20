package ru.he3hauka.toolvisuals.relay.paper;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import ru.he3hauka.toolvisuals.animation.network.PacketBudget;
import ru.he3hauka.toolvisuals.network.registration.ClientRegistrationWire;
import ru.he3hauka.toolvisuals.network.world.WorldContextWire;
import ru.he3hauka.toolvisuals.relay.paper.config.ServerConfiguration;
import ru.he3hauka.toolvisuals.relay.paper.placeholder.PlaceholderHook;
import ru.he3hauka.toolvisuals.relay.paper.presence.ClientStatus;
import ru.he3hauka.toolvisuals.relay.paper.reward.RewardCommand;
import ru.he3hauka.toolvisuals.relay.paper.reward.RewardService;
import ru.he3hauka.toolvisuals.relay.paper.world.WorldContextDelivery;

import static ru.he3hauka.toolvisuals.network.registration.ClientRegistrationWire.REPLY_CHANNEL;
import static ru.he3hauka.toolvisuals.network.registration.ClientRegistrationWire.REQUEST_CHANNEL;

public final class ToolVisualsPlugin extends JavaPlugin implements Listener, PluginMessageListener {
    static final Set<String> OUTPUT_CHANNELS = Set.of(REPLY_CHANNEL, WorldContextWire.CHANNEL,
            WorldContextWire.EXTENDED_CHANNEL, WorldContextWire.NAMED_CHANNEL);
    private static final int MAX_SESSIONS = 4096;

    private static final class Session {
        final Player player;
        final UUID id;
        final long epoch;
        final PacketBudget requests = new PacketBudget(12, 8, System.nanoTime());
        final WorldContextDelivery world = new WorldContextDelivery();
        volatile ScheduledTask watch;
        boolean registered;

        Session(Player player, long epoch) {
            this.player = player;
            this.id = player.getUniqueId();
            this.epoch = epoch;
        }

        synchronized boolean accept(long now) { return requests.allow(now); }
    }

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final UUID server = UUID.randomUUID();
    private final ClientStatus clients = new ClientStatus();
    private final PacketBudget registrations = new PacketBudget(128, 512, System.nanoTime());
    private volatile boolean running;
    private long epoch;
    private RewardService rewards;
    private AutoCloseable placeholders;

    @Override public void onEnable() {
        ServerConfiguration configuration = null;
        try {
            configuration = new ServerConfiguration(this);
            rewards = new RewardService(this, clients, configuration);
        } catch (Exception | LinkageError error) {
            getLogger().log(Level.SEVERE, "ToolVisuals rewards could not start", error);
        }
        var command = Objects.requireNonNull(getCommand("toolvisuals"));
        var rewardCommand = new RewardCommand(rewards, configuration == null ? null : configuration.reward);
        command.setExecutor(rewardCommand);
        command.setTabCompleter(rewardCommand);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            placeholders = PlaceholderHook.register(this, clients,
                    configuration == null ? "Да" : configuration.reward.usingText,
                    configuration == null ? "Нет" : configuration.reward.notUsingText);
        }
        new GraffitiRelay(this);
        running = true;
        var messenger = getServer().getMessenger();
        messenger.registerIncomingPluginChannel(this, REQUEST_CHANNEL, this);
        for (String channel : OUTPUT_CHANNELS) messenger.registerOutgoingPluginChannel(this, channel);
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override public void onDisable() {
        running = false;
        for (var session : List.copyOf(sessions.values())) retire(session);
        if (rewards != null) rewards.close();
        if (placeholders != null) {
            try { placeholders.close(); }
            catch (Exception error) { getLogger().log(Level.WARNING, "Could not unregister ToolVisuals placeholders", error); }
        }
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }

    private synchronized Session attach(Player player) {
        if (!running) return null;
        var existing = sessions.get(player.getUniqueId());
        if (existing != null) return existing.player == player ? existing : null;
        if (sessions.size() >= MAX_SESSIONS) return null;
        var session = new Session(player, ++epoch);
        sessions.put(session.id, session);
        clients.open(session.id, session.epoch);
        if (rewards != null) rewards.open(session.id, session.epoch, player.getName());
        session.watch = player.getScheduler().runAtFixedRate(this, task -> refresh(session), () -> retire(session), 1, 20);
        if (session.watch != null) return session;
        retire(session);
        return null;
    }

    private void retire(Session session) {
        if (!sessions.remove(session.id, session)) return;
        clients.close(session.id, session.epoch);
        if (rewards != null) rewards.disconnect(session.id, session.epoch);
        var task = session.watch;
        if (task != null) task.cancel();
    }

    private boolean current(Session session) { return running && sessions.get(session.id) == session; }

    private void refresh(Session session) {
        if (!current(session)) return;
        var channels = session.player.getListeningPluginChannels();
        updateStatus(session, session.registered && channels.contains(REPLY_CHANNEL));
        int version = channels.contains(WorldContextWire.NAMED_CHANNEL) ? 3
                : channels.contains(WorldContextWire.EXTENDED_CHANNEL) ? 2 : channels.contains(WorldContextWire.CHANNEL) ? 1 : 0;
        if (version != 0) session.world.send(this, session.player, true, version);
    }

    private void updateStatus(Session session, boolean using) {
        clients.update(session.id, session.epoch, using);
        if (rewards != null) rewards.observe(session.id, session.epoch, using);
    }

    private synchronized boolean allowRegistration(long now) { return registrations.allow(now); }

    @Override public void onPluginMessageReceived(String channel, Player player, byte[] bytes) {
        if (!running || !REQUEST_CHANNEL.equals(channel)) return;
        long requestId = ClientRegistrationWire.requestId(bytes);
        if (requestId == 0) return;
        var session = attach(player);
        long now = System.nanoTime();
        if (session == null || !session.accept(now) || !allowRegistration(now)) return;
        player.getScheduler().run(this, task -> {
            if (!current(session) || !player.getListeningPluginChannels().contains(REPLY_CHANNEL)) return;
            player.sendPluginMessage(this, REPLY_CHANNEL,
                    ClientRegistrationWire.accepted(requestId, server, session.id, session.epoch));
            session.registered = true;
            updateStatus(session, true);
        }, () -> retire(session));
    }

    @EventHandler public void channel(PlayerRegisterChannelEvent event) {
        if (OUTPUT_CHANNELS.contains(event.getChannel())) attach(event.getPlayer());
    }

    @EventHandler public void world(PlayerChangedWorldEvent event) {
        var session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null && session.player == event.getPlayer()) refresh(session);
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        var session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null && session.player == event.getPlayer()) retire(session);
    }
}
