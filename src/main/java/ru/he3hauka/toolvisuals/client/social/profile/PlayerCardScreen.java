package ru.he3hauka.toolvisuals.client.social.profile;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.cape.*;
import ru.he3hauka.toolvisuals.client.connection.policy.ClientFeature;
import ru.he3hauka.toolvisuals.client.cosmetic.accessory.AccessoryClient;
import ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.*;
import ru.he3hauka.toolvisuals.client.cosmetic.preview.PlayerPreview;
import ru.he3hauka.toolvisuals.client.gui.module.VisualsButton;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.screen.VisualEditorScreen;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.nameprotect.NameProtect;
import ru.he3hauka.toolvisuals.client.social.*;
import ru.he3hauka.toolvisuals.client.cloud.CloudScreen;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.ANIMATIONS;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class PlayerCardScreen extends VisualEditorScreen {
    private final UUID actor;
    private final String name;
    private final CapeTexture cape=new CapeTexture(true);
    private final long opened=System.nanoTime();
    private Object connection;
    private RemotePlayer preview;
    private boolean turning;
    private float yaw=180;
    private String status="";
    private VisualsButton friend,pair;

    public PlayerCardScreen(Screen parent,UUID actor,String name){super(parent,text("title"));this.actor=Objects.requireNonNull(actor);this.name=Objects.requireNonNull(name);}
    private static Component text(String key,Object... args){return UiI18n.tr("toolvisuals.profile."+key,args);}
    @Override protected void init(){
        frame(660,512);if(connection==null)connection=minecraft.getConnection();
        friend=button(336,330,298,32,text("add_friend"),UiPaint.Icon.STAR,()->{try{if(ToolVisualsClient.FRIENDS.get(name)==null)ToolVisualsClient.FRIENDS.add(name);else ToolVisualsClient.FRIENDS.remove(name);status="";}catch(IOException error){status=text("io_error").getString();}},()->ToolVisualsClient.FRIENDS.get(name)!=null);
        pair=button(336,370,298,32,UiI18n.tr("toolvisuals.cloud.rooms"),UiPaint.Icon.PLAYER,()->{if(canInvite())minecraft.gui.setScreen(new CloudScreen(this,true));},null);
        button(486,462,148,28,UiI18n.tr("toolvisuals.ui.back"),UiPaint.Icon.BACK,this::onClose,null);
    }
    private boolean canInvite(){return connection==minecraft.getConnection()&&minecraft.level!=null&&ToolVisualsClient.CONFIG.active(ANIMATIONS)
            &&ToolVisualsClient.CONFIG.flag(EMOTE_SYNC)&&PairTargets.available(minecraft,minecraft.level.getPlayerByUUID(actor));}
    @Override protected void paint(GuiGraphicsExtractor g,int mx,int my){
        var info=connection==minecraft.getConnection()&&minecraft.getConnection()!=null?minecraft.getConnection().getPlayerInfo(actor):null;
        boolean online=info!=null&&minecraft.level!=null;
        friend.setMessage(text(ToolVisualsClient.FRIENDS.get(name)==null?"add_friend":"remove_friend"));
        friend.visible=ToolVisualsClient.CONFIG.available(ClientFeature.FRIENDS);
        pair.visible=ToolVisualsClient.CONFIG.available(ANIMATIONS);
        friend.active=friend.visible&&(minecraft.player==null||!actor.equals(minecraft.player.getUUID()));pair.active=online&&canInvite();
        boolean self = minecraft.player != null && actor.equals(minecraft.player.getUUID());
        var config = ToolVisualsClient.CONFIG;
        var look = online && config.available(VisualModule.COSMETICS) ? AccessoryClient.look(actor) : null;
        var design = online && config.available(VisualModule.CAPES) ? CapeClient.design(actor) : null;
        UiPaint.rounded(g, px + 24, py + 66, 288, 306, 12, palette.field);
        UiPaint.rounded(g, px + 54, py + 98, 228, 228, 114, UiPaint.alpha(palette.accent, .10f));
        UiPaint.rounded(g, px + 70, py + 336, 196, 8, 4, UiPaint.alpha(palette.accent, .25f));
        line(g, Component.literal(NameProtect.text(name)), 336, 74, 1.18f, palette.text);
        chip(g, 336, 114, text(online ? "online" : "offline"), online);
        if (info != null) chip(g, 490, 114, text("ping", info.getLatency()), false);
        if (online && SocialClient.badgeVisible(actor)) {
            chip(g, 336, 148, Component.literal("ToolVisuals"), true);
        }
        if (self) chip(g, 490, 148, text("self"), true);
        else if (friend.visible && ToolVisualsClient.FRIENDS.get(name) != null) chip(g, 490, 148, text("friend"), true);
        UiPaint.rounded(g, px + 336, py + 190, 298, 124, 9, palette.field);
        line(g, text("style"), 350, 198, .85f, palette.accentText);
        if (design != null) chip(g, 480, 196, text("cape"), true);
        if (look == null || look.empty()) {
            line(g, text("empty"), 350, 230, .75f, palette.muted);
        } else {
            part(g, "back", look.back(), 228);
            part(g, "head", look.head(), 256);
        }
        if (self && online && config.active(VisualModule.COSMETICS) && config.flag(COSMETIC_SELF)) {
            var pet = PET_TYPE.formatted(config.value(PET_TYPE));
            var aura = AURA_STYLE.formatted(config.value(AURA_STYLE));
            line(g, text("companions", pet, aura), 350, 282, .69f, palette.accentText);
        }
        if (pair.visible && !self) line(g, text(pair.active ? "invite_hint" : "nearby_hint"), 336, 414, .71f, palette.muted);
        if (online) line(g, text("preview_hint"), 24, 384, .69f, palette.muted);
        if(online){
            if(preview==null||preview.level()!=minecraft.level)preview=new RemotePlayer(minecraft.level,info.getProfile());
            var state=PlayerPreview.prepare(preview,false,false);state.bodyRot=yaw;
            double seconds=(System.nanoTime()-opened)/1e9;
            if (look != null && !look.empty()) {
                ((AccessoryVisualState)state).toolvisuals$accessories(new AccessoryFrame(look, seconds, 0, false, true, false));
            }
            if (design != null) cape.apply(state, design);
            PlayerPreview.draw(g,state,px+30,py+72,276,292,110,1.05f);
        }
        if(!status.isEmpty())line(g,Component.literal(status),24,462,.72f,palette.muted);
    }
    private void part(GuiGraphicsExtractor g, String part, Enum<?> type, int y) {
        String prefix = "toolvisuals.cosmetics." + part;
        var value = UiI18n.tr(prefix + "_" + type.name().toLowerCase(Locale.ROOT));
        line(g, Component.empty().append(UiI18n.tr(prefix)).append("   ").append(value), 350, y, .76f, palette.text);
    }

    private void chip(GuiGraphicsExtractor g, int x, int y, Component label, boolean bright) {
        int color = bright ? palette.accentText : palette.muted;
        UiPaint.rounded(g, px + x, py + y, 144, 26, 13, UiPaint.alpha(color, .13f));
        UiPaint.icon(g, bright ? UiPaint.Icon.STAR : UiPaint.Icon.PLAYER, px + x + 9, py + y + 6, 14, color, 1);
        String value = UiPaint.fit(g, label, 108, .73f);
        UiPaint.centered(g, value, px + x + 25, py + y, 110, 26, .73f, color, 1);
    }

    private void line(GuiGraphicsExtractor g, Component message, int x, int y, float size, int color) {
        int width = x == 350 ? 270 : x == 336 ? 298 : y == 384 ? 288 : 440;
        UiPaint.baseline(g, UiPaint.fit(g, message, width, size), px + x, UiPaint.textBaseline(g, py + y, 24, size), size, color, 1);
    }
    @Override public boolean mouseClicked(MouseButtonEvent raw,boolean twice){var event=adjusted(raw);if(event.button()==InputConstants.MOUSE_BUTTON_LEFT&&event.x()>=px+24&&event.x()<px+312&&event.y()>=py+66&&event.y()<py+372){turning=true;return true;}return super.mouseClicked(raw,twice);}
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){if(turning){yaw+=(float)(dx/scale*.7);return true;}return super.mouseDragged(event,dx,dy);}
    @Override public boolean mouseReleased(MouseButtonEvent event){turning=false;return super.mouseReleased(event);}
    @Override public void removed(){cape.close();super.removed();}
}
