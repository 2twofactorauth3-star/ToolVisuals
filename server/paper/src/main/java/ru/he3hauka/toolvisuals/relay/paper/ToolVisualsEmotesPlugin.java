package ru.he3hauka.toolvisuals.relay.paper;

import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Level;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import ru.he3hauka.toolvisuals.animation.network.*;
import ru.he3hauka.toolvisuals.animation.protocol.PlaybackWire;
import ru.he3hauka.toolvisuals.animation.protocol.server.*;
import ru.he3hauka.toolvisuals.animation.protocol.server.ObserverAdmissions;
import ru.he3hauka.toolvisuals.animation.social.*;
import ru.he3hauka.toolvisuals.minigame.network.MiniGameWire;
import ru.he3hauka.toolvisuals.network.friends.FriendWire;
import ru.he3hauka.toolvisuals.network.ingress.RequestAdmission;
import ru.he3hauka.toolvisuals.network.presence.PresenceWire;
import ru.he3hauka.toolvisuals.network.world.WorldContextWire;
import ru.he3hauka.toolvisuals.relay.paper.config.ServerConfiguration;
import ru.he3hauka.toolvisuals.relay.paper.friends.FriendRelay;
import ru.he3hauka.toolvisuals.relay.paper.minigame.MiniGameRelay;
import ru.he3hauka.toolvisuals.relay.paper.placeholder.PlaceholderHook;
import ru.he3hauka.toolvisuals.relay.paper.presence.ClientStatus;
import ru.he3hauka.toolvisuals.relay.paper.presence.PresenceRelay;
import ru.he3hauka.toolvisuals.relay.paper.reward.RewardCommand;
import ru.he3hauka.toolvisuals.relay.paper.reward.RewardService;
import ru.he3hauka.toolvisuals.relay.paper.world.WorldContextDelivery;

import static ru.he3hauka.toolvisuals.animation.protocol.PlaybackWire.*;

public final class ToolVisualsEmotesPlugin extends JavaPlugin implements Listener, PluginMessageListener {
    private static final class Peer {
        final Player player;
        final UUID id;
        final PlaybackLedger.Handle handle;
        final PacketBudget requests;
        final CommandInbox incoming=new CommandInbox();
        final PresenceRelay.Endpoint presence;
        final LinkedHashMap<UUID,SocialProtocol.Badge> notices=new LinkedHashMap<>();
        final LinkedHashMap<Integer,Reply> replies=new LinkedHashMap<>();
        final Set<UUID> publishedBadges=new HashSet<>();
        final AtomicBoolean scheduled=new AtomicBoolean();
        final AtomicBoolean refreshing=new AtomicBoolean();
        final AtomicBoolean closed=new AtomicBoolean();
        volatile Set<String> channels=Set.of();
        volatile Set<UUID> viewers=Set.of();
        volatile UUID world;
        final WorldContextDelivery worldContext = new WorldContextDelivery();
        volatile ScheduledTask watch;
        long ticks;
        Peer(Player player,PlaybackLedger.Handle handle,Peer previous,UUID server){
            this.player=player;this.id=handle.actor();this.handle=handle;
            presence=new PresenceRelay.Endpoint(server,handle.epoch(),previous==null?null:previous.presence);
            requests=previous==null?new PacketBudget(12,8,System.nanoTime()):previous.requests;
            if(previous!=null)synchronized(previous){publishedBadges.addAll(previous.publishedBadges);}
        }
        synchronized boolean accept(long now){return !closed.get()&&requests.allow(now);}
        synchronized void reply(Reply value){
            var old=replies.get(0);
            if(old==null||value.requestId()>=old.requestId())replies.put(0,value);
        }
        synchronized void notice(UUID source,SocialProtocol.Badge value){
            if(notices.containsKey(source)||notices.size()<64)notices.put(source,value);
        }
        synchronized boolean permitsBadge(UUID actor,boolean visible){return publishedBadges.contains(actor)||visible&&publishedBadges.size()<RelayLimits.MAX_PLAYERS;}
        synchronized void sentBadge(UUID actor,boolean visible){if(visible)publishedBadges.add(actor);else publishedBadges.remove(actor);}
        synchronized Object control(){if(!replies.isEmpty())return replies.values().iterator().next();return notices.isEmpty()?null:notices.values().iterator().next();}
        synchronized void sent(Object value){if(value instanceof Reply reply)replies.values().removeIf(v->v==reply);else notices.values().removeIf(v->v==value);}
        synchronized boolean pending(){return !replies.isEmpty()||!notices.isEmpty();}

    }

    private final Map<UUID,Peer> peers=new ConcurrentHashMap<>();
    private final PlaybackLedger ledger=new PlaybackLedger();
    private final PresenceRelay presence=new PresenceRelay();
    private final RelayLimits limits=new RelayLimits(System.nanoTime());
    private final RequestAdmission ingress=new RequestAdmission(System.nanoTime());
    private final ObserverAdmissions observers=new ObserverAdmissions();
    private final LongAdder malformed=new LongAdder(),throttled=new LongAdder(),deferred=new LongAdder(),sent=new LongAdder();
    private volatile boolean running;
    private final ClientStatus clients = new ClientStatus();
    private RewardService rewards;
    private AutoCloseable placeholders;
    private MiniGameRelay minigames;
    private FriendRelay friendRelay;

    @Override public void onEnable(){
        running=true;
        minigames=new MiniGameRelay(this);
        friendRelay=new FriendRelay(this,ledger.server);
        ServerConfiguration configuration = null;
        try { configuration = new ServerConfiguration(this); rewards = new RewardService(this, clients, configuration); }
        catch (Exception | LinkageError error) { getLogger().log(Level.SEVERE, "Rewards could not start; the visual relay remains available", error); }
        var command = Objects.requireNonNull(getCommand("toolvisuals"));
        var rewardCommand = new RewardCommand(rewards, configuration == null ? null : configuration.reward); command.setExecutor(rewardCommand); command.setTabCompleter(rewardCommand);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            placeholders = PlaceholderHook.register(this, clients,
                    configuration == null ? "Да" : configuration.reward.usingText, configuration == null ? "Нет" : configuration.reward.notUsingText);
        }
        var messenger=getServer().getMessenger();
        for(var channel:REGISTERED_INPUTS)messenger.registerIncomingPluginChannel(this,channel.id,this);
        for(String channel:OUTPUT_CHANNELS)messenger.registerOutgoingPluginChannel(this,channel);
        getServer().getPluginManager().registerEvents(this,this);
        getLogger().info("ToolVisuals registration and server services enabled");
    }
    @Override public void onDisable(){
        running=false;
        if(minigames!=null)minigames.close();
        if(friendRelay!=null)friendRelay.close();
        ingress.clear();
        for(var peer:List.copyOf(peers.values()))retire(peer);
        if (rewards != null) rewards.close();
        if (placeholders != null) try { placeholders.close(); } catch (Exception error) { getLogger().warning("Could not unregister ToolVisuals placeholders"); }
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
        getLogger().info("Relay packets="+sent.sum()+", malformed="+malformed.sum()+", throttled="+throttled.sum()+", deferred="+deferred.sum());
    }
    private Peer attach(Player player){return attach(player,null);}
    private synchronized Peer attach(Player player,Peer previous){
        UUID id=player.getUniqueId();var old=peers.get(id);
        if(old!=null)return old.player==player&&!old.closed.get()?old:null;
        var opened=ledger.open(id);if(opened==null)return null;
        var peer=new Peer(player,opened.handle(),previous,ledger.server);peers.put(id,peer);route(opened.effects());
        clients.open(id, peer.handle.epoch());
        if (rewards != null) rewards.open(id, peer.handle.epoch(), player.getName());
        peer.watch=player.getScheduler().runAtFixedRate(this,task->watch(peer),()->retire(peer),1,2);
        if(peer.watch==null){retire(peer);return null;}return peer;
    }
    private void retire(Peer peer){
        if(!peer.closed.compareAndSet(false,true))return;
        clients.close(peer.id, peer.handle.epoch());
        if (rewards != null) rewards.disconnect(peer.id, peer.handle.epoch());
        route(ledger.close(peer.handle));
        peer.presence.close();presence.remove(peer.id,peer.handle.epoch());
        peers.remove(peer.id,peer);limits.remove(peer.id);
        peer.incoming.close();
        synchronized(peer){peer.notices.clear();peer.replies.clear();}
        if(peer.watch!=null)peer.watch.cancel();
    }
    private boolean current(Peer peer){return running&&!peer.closed.get()&&peers.get(peer.id)==peer;}
    static final Set<RequestAdmission.Channel> REGISTERED_INPUTS=Set.of(RequestAdmission.Channel.PLAYBACK,
            RequestAdmission.Channel.FRIENDS,RequestAdmission.Channel.PRESENCE,RequestAdmission.Channel.MINI_GAMES);
    private static final Set<String> OUTPUT_CHANNELS=Set.of(FriendWire.STATE_CHANNEL,MiniGameWire.STATE_CHANNEL,
            REPLY_CHANNEL,SocialProtocol.STATE_CHANNEL,PresenceWire.STATE_CHANNEL,WorldContextWire.CHANNEL,
            WorldContextWire.EXTENDED_CHANNEL,WorldContextWire.NAMED_CHANNEL);
    private void capabilities(Peer peer){
        peer.channels=capabilities(peer.player);
    }
    private Set<String> capabilities(Player player){
        var listening=player.getListeningPluginChannels();var supported=new HashSet<String>();
        for(var channel:OUTPUT_CHANNELS)if(listening.contains(channel))supported.add(channel);
        return Set.copyOf(supported);
    }
    private void discover(Player player){discover(player,null);}
    private void discover(Player player,Peer source){
        UUID id=player.getUniqueId();if(peers.containsKey(id)||!observers.acquire(id,System.nanoTime()))return;
        var task=player.getScheduler().run(this,ignored->{
            long delay=ObserverAdmissions.UNSUPPORTED_NANOS;
            try{
                if(!running||!player.isOnline())return;
                var channels=capabilities(player);
                if(!channels.contains(REPLY_CHANNEL))return;
                delay=ObserverAdmissions.RETRY_NANOS;
                var peer=attach(player);if(peer==null)return;peer.channels=channels;
                delay=0;
                route(ledger.observe(peer.handle,position(peer),System.nanoTime()));refreshViewers(peer);
                if(source!=null)refreshOwned(source);
            }finally{observers.finish(id,System.nanoTime(),delay);}
        },()->observers.release(id));
        if(task==null)observers.release(id);
    }
    private void refreshOwned(Peer peer){
        if(!current(peer)||!peer.refreshing.compareAndSet(false,true))return;
        owned(peer,()->{try{refreshViewers(peer);}finally{peer.refreshing.set(false);}});
    }
    static boolean available(Player player){return player.isOnline()&&!player.isDead()&&player.getGameMode()!=GameMode.SPECTATOR&&!player.isSleeping()&&!player.isInsideVehicle()&&!player.isGliding();}
    private SocialCoordinator.Position position(Peer peer){
        var location=peer.player.getLocation();peer.world=peer.player.getWorld().getUID();
        return new SocialCoordinator.Position(peer.world,location.getX(),location.getY(),location.getZ(),available(peer.player),System.nanoTime());
    }
    private void watch(Peer peer){
        if(!current(peer))return;
        peer.ticks+=2;
        boolean worldV2=peer.channels.contains(WorldContextWire.EXTENDED_CHANNEL);
        boolean worldV3=peer.channels.contains(WorldContextWire.NAMED_CHANNEL);
        if(worldV3||worldV2||peer.channels.contains(WorldContextWire.CHANNEL))peer.worldContext.send(this,peer.player,peer.ticks%20==0,worldV3?3:worldV2?2:1);
        if(peer.ticks%20!=0)return;
        capabilities(peer);
        if(peer.ticks%20==0){
            boolean using = supportsState(peer) && ledger.registered(peer.handle);
            clients.update(peer.id, peer.handle.epoch(), using);
            if (rewards != null) rewards.observe(peer.id, peer.handle.epoch(), using);
            if(peer.presence.requested.get()&&System.nanoTime()-peer.presence.lastRequest>90_000_000_000L){peer.presence.requested.set(false);peer.presence.outgoing.subscribe(false);}
            refreshViewers(peer);refreshPresence(peer,false);
        }
    }
    private void refreshViewers(Peer peer){
        if(!current(peer))return;
        var viewers=new HashSet<UUID>();
        for(var observer:peer.player.getTrackedBy()){
            var recipient=peers.get(observer.getUniqueId());
            if(recipient==null)discover(observer,peer);
            if(recipient!=null&&supportsState(recipient))viewers.add(recipient.id);
        }
        peer.viewers=Set.copyOf(viewers);
        for(var id:viewers){var recipient=peers.get(id);if(recipient!=null)snapshot(peer,recipient);}
        snapshot(peer,peer);
    }
    private boolean supportsState(Peer peer){return peer.channels.contains(REPLY_CHANNEL);}
    private void snapshot(Peer actor,Peer recipient){
        var badge=ledger.badge(actor.id);
        if(badge!=null&&recipient.channels.contains(SocialProtocol.STATE_CHANNEL)){
            recipient.notice(actor.id,badge);schedule(recipient);
        }
    }
    @Override public void onPluginMessageReceived(String channel,Player player,byte[] bytes){
        if(!running)return;
        var input=RequestAdmission.Channel.byId(channel);
        if(input==null||!REGISTERED_INPUTS.contains(input))return;
        long now=System.nanoTime();
        var admission=ingress.admit(player.getUniqueId(),input,bytes==null?0:bytes.length,now);
        if(admission==RequestAdmission.Decision.THROTTLED){throttled.increment();return;}
        if(admission==RequestAdmission.Decision.MALFORMED){malformed.increment();return;}
        if(channel.equals(MiniGameWire.REQUEST_CHANNEL)){minigames.receive(player,bytes);return;}
        if(channel.equals(PresenceWire.REQUEST_CHANNEL)){receivePresence(player,bytes);return;}
        if(channel.equals(FriendWire.REQUEST_CHANNEL)){friendRelay.receive(player,bytes);return;}
        final Hello request;
        try{request=registrationRequest(bytes);}
        catch(RuntimeException error){malformed.increment();return;}
        if(request==null||!limits.request(now))return;
        var peer=attach(player);if(peer==null||!peer.accept(now))return;
        if(peer.incoming.offer(request,false))owned(peer,()->{
            capabilities(peer);
            for(var command:peer.incoming.drain()){
                route(ledger.request(peer.handle,command.request(),position(peer),false,System.nanoTime()));
            }
            refreshViewers(peer);
        });
    }

    static Hello registrationRequest(byte[] bytes){
        return PlaybackWire.decodeRequest(bytes) instanceof Hello hello?hello:null;
    }
    private void receivePresence(Player player,byte[] bytes){
        final PresenceWire.Subscription request;
        try{request=PresenceWire.subscription(bytes);}catch(RuntimeException error){malformed.increment();return;}
        boolean enabled=request!=PresenceWire.Subscription.OFF;
        var peer=enabled?attach(player):peers.get(player.getUniqueId());
        if(peer==null||peer.player!=player||!current(peer))return;
        if(enabled){
            if(!presence.accept(peer.presence,System.nanoTime())){throttled.increment();return;}
            peer.presence.lastRequest=System.nanoTime();peer.presence.requested.set(true);
        }else if(!peer.presence.requested.getAndSet(false))return;
        if(peer.presence.incoming.offer(peer.id,request))owned(peer,()->{
            capabilities(peer);
            for(var value:peer.presence.incoming.drain()){
                peer.presence.outgoing.subscribe(value!=PresenceWire.Subscription.OFF&&peer.presence.requested.get()
                        &&peer.channels.contains(PresenceWire.STATE_CHANNEL)&&ledger.registered(peer.handle));
                if(value!=PresenceWire.Subscription.OFF){
                    refreshPresence(peer,true);
                    if(value==PresenceWire.Subscription.START)peer.presence.outgoing.replay(System.nanoTime());
                }
            }
            if(peer.presence.outgoing.next()!=null)schedulePresence(peer);
            else presence.idle(peer.id);
        });
    }
    private void refreshPresence(Peer peer,boolean force){
        if(!current(peer)||!peer.presence.outgoing.subscribed()||!peer.channels.contains(PresenceWire.STATE_CHANNEL))return;
        long now=System.nanoTime();var published=presence.directory.snapshot(now);
        if(!force&&peer.presence.observed==published&&now-peer.presence.nextVisibilityCheck<0)return;
        var visible=new ArrayList<UUID>();
        for(var entry:published.entrySet()){
            var actor=peers.get(entry.getKey());
            if(actor!=null&&current(actor)&&actor.handle.epoch()==entry.getValue()&&presence.directory.advertised(actor.id,actor.handle.epoch())
                    &&(actor==peer||peer.player.canSee(actor.player)))visible.add(actor.id);
        }
        peer.presence.observed=published;peer.presence.nextVisibilityCheck=now+5_000_000_000L;
        peer.presence.outgoing.offer(visible,now);
        if(peer.presence.outgoing.next()!=null)schedulePresence(peer);
    }
    private void schedulePresence(Peer peer){
        if(!current(peer)||!peer.presence.scheduled.compareAndSet(false,true))return;
        var task=peer.player.getScheduler().runDelayed(this,ignored->{
            peer.presence.scheduled.set(false);
            if(!current(peer))return;
            drainPresence(peer);
            if(peer.presence.outgoing.next()!=null)schedulePresence(peer);
        },()->retire(peer),5);
        if(task==null){peer.presence.scheduled.set(false);retire(peer);}
    }
    private void drainPresence(Peer peer){
        if(!peer.channels.contains(PresenceWire.STATE_CHANNEL)){peer.presence.outgoing.clear();presence.idle(peer.id);return;}
        for(int count=0;count<2;count++){
            var page=peer.presence.outgoing.next();if(page==null)break;
            if(!presence.send(peer.id,System.nanoTime())){deferred.increment();break;}
            boolean hidden=false;
            for(var id:page.players()){var actor=peers.get(id);if(actor!=null&&actor!=peer&&!peer.player.canSee(actor.player)){hidden=true;break;}}
            if(hidden){peer.presence.outgoing.invalidate();refreshPresence(peer,true);break;}
            peer.player.sendPluginMessage(this,PresenceWire.STATE_CHANNEL,PresenceWire.encode(page));
            sent.increment();peer.presence.outgoing.sent(page);
        }
        if(peer.presence.outgoing.next()==null)presence.idle(peer.id);
    }
    private void owned(Peer peer,Runnable action){
        if(!current(peer))return;
        var task=peer.player.getScheduler().run(this,ignored->{if(current(peer))action.run();},()->retire(peer));
        if(task==null)retire(peer);
    }
    private void route(Iterable<PlaybackLedger.Effect> effects){
        if(!running)return;
        for(var effect:effects){
            if(effect instanceof PlaybackLedger.Answered answered){
                var peer=peers.get(answered.recipient());
                if(peer!=null&&peer.channels.contains(REPLY_CHANNEL)){peer.reply(answered.reply());schedule(peer);}
            }else if(effect instanceof PlaybackLedger.Social social
                    &&social.delivery().state() instanceof SocialProtocol.Badge badge){
                var actor=peers.get(badge.player());
                if(actor==null)continue;
                var latest=ledger.badge(actor.id);
                presence.directory.advertise(actor.id,actor.handle.epoch(),current(actor)&&latest!=null&&latest.visible());
                if(social.delivery().recipient()!=null)queueBadge(peers.get(social.delivery().recipient()),badge);
                else {queueBadge(actor,badge);for(var id:actor.viewers)queueBadge(peers.get(id),badge);}
            }
        }
    }
    private void queueBadge(Peer peer,SocialProtocol.Badge badge){
        if(peer==null||!current(peer)||!peer.channels.contains(SocialProtocol.STATE_CHANNEL))return;
        peer.notice(badge.player(),badge);schedule(peer);
    }
    private void schedule(Peer peer){
        if(!current(peer)||!peer.scheduled.compareAndSet(false,true))return;
        var task=peer.player.getScheduler().runDelayed(this,ignored->drain(peer),()->retire(peer),1);
        if(task==null){peer.scheduled.set(false);retire(peer);}
    }
    private void drain(Peer peer){
        if(!current(peer)){peer.scheduled.set(false);return;}
        capabilities(peer);
        for(int count=0;count<64;count++){
            Object control=peer.control();
            if(control==null)break;
            String channel;byte[] bytes;UUID badgeActor=null;boolean badgeVisible=false;
            if(control instanceof Reply reply){
                channel=REPLY_CHANNEL;bytes=PlaybackWire.encode(reply);
            }else{
                var badge=(SocialProtocol.Badge)control;
                channel=SocialProtocol.STATE_CHANNEL;
                var latest=ledger.badge(badge.player());var source=peers.get(badge.player());
                badgeVisible=latest!=null&&latest.visible()&&source!=null
                        &&(peer.id.equals(source.id)||source.viewers.contains(peer.id)&&peer.player.canSee(source.player));
                if(!peer.permitsBadge(badge.player(),badgeVisible)){peer.sent(control);continue;}
                badgeActor=badge.player();
                bytes=SocialProtocol.encode(new SocialProtocol.Badge(badgeActor,badgeVisible));
            }
            if(!peer.channels.contains(channel)){peer.sent(control);continue;}
            if(limits.delivery(peer.id,System.nanoTime())!=RelayLimits.Delivery.SEND){deferred.increment();break;}
            peer.player.sendPluginMessage(this,channel,bytes);sent.increment();
            if(badgeActor!=null)peer.sentBadge(badgeActor,badgeVisible);
            peer.sent(control);
        }
        drainPresence(peer);
        peer.scheduled.set(false);
        if(current(peer)&&peer.pending())schedule(peer);else limits.idle(peer.id);
    }
    @EventHandler public void quit(PlayerQuitEvent event){ingress.remove(event.getPlayer().getUniqueId());observers.forget(event.getPlayer().getUniqueId());var peer=peers.get(event.getPlayer().getUniqueId());if(peer!=null&&peer.player==event.getPlayer())retire(peer);}
    private void life(Player player){var peer=peers.get(player.getUniqueId());if(peer!=null&&peer.player==player){retire(peer);attach(player,peer);}}
    @EventHandler public void respawn(PlayerRespawnEvent event){life(event.getPlayer());}
    @EventHandler public void world(PlayerChangedWorldEvent event){life(event.getPlayer());}
    @EventHandler public void channel(PlayerRegisterChannelEvent event){if(!OUTPUT_CHANNELS.contains(event.getChannel()))return;observers.forget(event.getPlayer().getUniqueId());var peer=peers.get(event.getPlayer().getUniqueId());if(peer!=null)owned(peer,()->{capabilities(peer);refreshViewers(peer);});else discover(event.getPlayer());}
    @EventHandler public void unchannel(PlayerUnregisterChannelEvent event){if(!OUTPUT_CHANNELS.contains(event.getChannel()))return;var peer=peers.get(event.getPlayer().getUniqueId());if(peer!=null)owned(peer,()->capabilities(peer));}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void tracking(PlayerTrackEntityEvent event){
        if(!(event.getEntity() instanceof Player actor))return;
        var source=peers.get(actor.getUniqueId());var recipient=peers.get(event.getPlayer().getUniqueId());
        if(recipient==null)discover(event.getPlayer(),source);
        if(source==null||recipient==null)return;
        refreshOwned(source);
    }
}
