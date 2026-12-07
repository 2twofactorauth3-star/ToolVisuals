package ru.he3hauka.toolvisuals.client.cape;

import java.nio.BufferUnderflowException;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.cloud.PublicCosmetics;
import ru.he3hauka.toolvisuals.client.animation.PlaybackClient;
import ru.he3hauka.toolvisuals.client.cape.network.CapePayload;
import ru.he3hauka.toolvisuals.client.cosmetic.preview.PlayerPreview;
import ru.he3hauka.toolvisuals.client.replay.integration.ReplayLifecycle;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.cosmetic.cape.*;
import ru.he3hauka.toolvisuals.cosmetic.sync.CosmeticReplica;
import ru.he3hauka.toolvisuals.network.fragment.PacketFragments;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.CAPES;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class CapeClient {
    private record Publication(boolean receive,CapeDesign design){}
    private static final CosmeticReplica<CapeWire.State> REMOTE=new CosmeticReplica<>(256);
    private static final Map<UUID,CapeTexture> TEXTURES=new HashMap<>();
    private static final PacketFragments.Assembler<UUID> TRANSFERS=new PacketFragments.Assembler<>(64);
    private static Object connection,player,world;
    private static UUID server;
    private static long epoch,sequence,lastSent;
    private static Publication publication;
    private static CapeWire.Request pending;
    private static CapeDesign selectedSource,selectedPublication;
    private static boolean confirmed;
    private CapeClient(){}
    public static void initialize(){
        PayloadTypeRegistry.serverboundPlay().register(CapePayload.FragmentRequest.TYPE,CapePayload.FragmentRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CapePayload.FragmentState.TYPE,CapePayload.FragmentState.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CapePayload.Request.TYPE,CapePayload.Request.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CapePayload.AnimatedRequest.TYPE,CapePayload.AnimatedRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CapePayload.AnimatedState.TYPE,CapePayload.AnimatedState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CapePayload.State.TYPE,CapePayload.State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CapePayload.Ack.TYPE,CapePayload.Ack.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(CapePayload.FragmentState.TYPE,(payload,context)->receive(payload.value()));
        ClientPlayNetworking.registerGlobalReceiver(CapePayload.Ack.TYPE,(payload,context)->{
            var ack=payload.value();if(pending!=null&&ack.requestId()==pending.requestId()&&ack.epoch()==epoch&&Objects.equals(server,ack.server())&&ack.accepted()){pending=null;confirmed=true;}
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->client.execute(()->{
            if(connection==handler||connection==null&&client.getConnection()==null)reset(true);
        }));
        ReplayLifecycle.unload((entity,level)->{release(entity.getUUID());REMOTE.unload(entity.getUUID());});
        ClientLifecycleEvents.CLIENT_STOPPING.register(client->reset(true));
    }
    private static void reset(boolean reconnect){
        TEXTURES.values().forEach(CapeTexture::close);TEXTURES.clear();REMOTE.clear();TRANSFERS.clear();publication=null;pending=null;confirmed=false;server=null;epoch=0;
        if(reconnect){connection=null;player=null;world=null;sequence=0;selectedSource=selectedPublication=null;}
    }
    public static boolean shared(){return available()&&confirmed&&pending==null;}
    public static boolean available(){return !PublicCosmetics.supported(Minecraft.getInstance())&&PlaybackClient.available()&&animatedSharing();}
    public static boolean animatedSharing(){return ClientPlayNetworking.canSend(CapePayload.FragmentRequest.TYPE);}
    public static void tick(Minecraft client){
        if(connection!=client.getConnection()){reset(true);connection=client.getConnection();}
        if(player!=client.player||world!=client.level||epoch!=PlaybackClient.epoch()||!Objects.equals(server,PlaybackClient.server())){
            reset(false);player=client.player;world=client.level;epoch=PlaybackClient.epoch();server=PlaybackClient.server();
        }
        if(client.player==null||!available()||epoch<=0||server==null)return;
        boolean enabled=ToolVisualsClient.CONFIG.active(CAPES);
        var selected=ToolVisualsClient.CAPES.selected();
        var source=selected==null?null:selected.design();
        if(source!=selectedSource){selectedSource=source;selectedPublication=CapeAnimationPolicy.limit(source);}
        var next=new Publication(enabled&&ToolVisualsClient.CONFIG.flag(CAPE_OTHERS),enabled&&ToolVisualsClient.CONFIG.flag(CAPE_SHARE)?selectedPublication:null);
        long now=System.nanoTime();
        if(!next.equals(publication)){
            if(publication!=null&&publication.receive!=next.receive){TEXTURES.values().forEach(CapeTexture::close);TEXTURES.clear();REMOTE.clear();TRANSFERS.clear();}
            if(!enabled){TEXTURES.values().forEach(CapeTexture::close);TEXTURES.clear();}
            publication=next;pending=new CapeWire.Request(++sequence,epoch,next.receive,next.design);confirmed=false;lastSent=Long.MIN_VALUE;}
        if(pending!=null&&(lastSent==Long.MIN_VALUE||now-lastSent>=2_000_000_000L)){
            for(var part:CapeTransferWire.split(pending))ClientPlayNetworking.send(new CapePayload.FragmentRequest(part));
            lastSent=now;
        }
    }
    private static void receive(CapeTransferWire.StatePart part){
        if(!available()||!Objects.equals(PlaybackClient.server(),part.server()))return;
        final CapeWire.State state;
        try{var bytes=TRANSFERS.accept(part.actor(),part.epoch(),part.revision(),part.fragment(),System.nanoTime());if(bytes==null)return;state=CapeTransferWire.assembled(part,bytes);}
        catch(IllegalArgumentException|BufferUnderflowException error){TRANSFERS.remove(part.actor(),part.epoch());return;}
        receive(state);
    }
    private static void receive(CapeWire.State state){
        if(!available()||!Objects.equals(PlaybackClient.server(),state.server()))return;
        var result=REMOTE.accept(PlaybackClient.server(),state);if(!result.accepted())return;
        if(state.design()==null)release(state.actor());if(result.evicted()!=null)release(result.evicted());
        var client=Minecraft.getInstance();if(client.level==null||client.level.getPlayerByUUID(state.actor())==null)REMOTE.unload(state.actor());
    }

    private static void release(UUID actor){TRANSFERS.remove(actor);var texture=TEXTURES.remove(actor);if(texture!=null)texture.close();}
    public static CapeDesign design(UUID actor){
        var client=Minecraft.getInstance();if(client.player==null)return null;
        if(actor.equals(client.player.getUUID())){var selected=ToolVisualsClient.CAPES.selected();return selected==null?null:selected.design();}
        if(PublicCosmetics.supported(client))return PublicCosmetics.cape(client,actor);
        var remote=REMOTE.state(actor);return remote==null?null:remote.design();
    }
    public static void apply(UUID actor,AvatarRenderState state){
        if(PlayerPreview.preparing())return;
        if(ReplayScope.active())return;
        var client=Minecraft.getInstance();
        if(client.player==null||!ToolVisualsClient.CONFIG.active(CAPES))return;
        boolean own=actor.equals(client.player.getUUID());
        if(!ToolVisualsClient.CONFIG.flag(own?CAPE_SELF:CAPE_OTHERS)){state.showCape=false;return;}
        CapeDesign design=design(actor);
        if(design==null){
            var old=TEXTURES.remove(actor);
            if(old!=null)old.close();
            return;
        }
        var target=own?client.player:client.level==null?null:client.level.getPlayerByUUID(actor);
        if(!ToolVisualsClient.CONFIG.flag(CAPE_ANIMATIONS)||!CapeAnimationPolicy.animate(own,target==null?Double.POSITIVE_INFINITY:client.player.distanceToSqr(target)))design=design.frame(0);
        if(!TEXTURES.containsKey(actor)&&TEXTURES.size()>=257)return;
        var texture=TEXTURES.computeIfAbsent(actor,id->new CapeTexture());
        texture.apply(state,design);
    }
    public static void skin(AvatarRenderState state,ClientAsset.Texture cape){
        if(state.skin==null||cape==null)return;
        var old=state.skin;var elytra=old.elytra()!=null?old.elytra():old.cape()!=null&&!custom(old.cape().texturePath())?old.cape():null;state.skin=new PlayerSkin(old.body(),cape,elytra,old.model(),old.secure());state.showCape=true;
    }
    public static boolean custom(Identifier id){return id.getNamespace().equals("toolvisuals")&&id.getPath().startsWith("capes/");}
}
