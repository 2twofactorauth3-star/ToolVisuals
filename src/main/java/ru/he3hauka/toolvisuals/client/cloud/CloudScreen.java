package ru.he3hauka.toolvisuals.client.cloud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.he3hauka.toolvisuals.animation.PairEmote;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.screen.VisualEditorScreen;

import static ru.he3hauka.toolvisuals.client.cloud.CloudVisuals.text;

public final class CloudScreen extends VisualEditorScreen {
    private final boolean rooms;
    private String code = "";
    private int emote;
    private boolean connected, busy, inRoom, hasPartner, incoming, outgoing;
    private String inviteCode;

    public CloudScreen(Screen parent, boolean rooms) {
        super(parent, text(rooms ? "rooms" : "appearance"));
        this.rooms = rooms;
    }

    @Override protected void init() {
        connected = CloudVisuals.signedIn();
        busy = CloudVisuals.busy();
        inRoom = CloudVisuals.inRoom();
        hasPartner = CloudVisuals.roomActive();
        incoming = CloudVisuals.invitation(true);
        outgoing = CloudVisuals.invitation(false);
        inviteCode = CloudVisuals.joinCode();
        frame(430, 270);
        button(18, 220, 118, 30, text("back"), null, this::onClose, null);
        if (!connected) {
            button(18, 120, 394, 34, text("connect"), null, () -> CloudVisuals.signIn(minecraft), null).active = !busy;
            return;
        }
        button(254, 220, 158, 30, text("signout"), null, () -> CloudVisuals.signOut(minecraft), null).active = !busy;
        if (!rooms) {
            button(18, 112, 190, 32, text("publish"), null, () -> CloudVisuals.publish(minecraft, true), null).active = !busy;
            button(220, 112, 192, 32, text("unpublish"), null, () -> CloudVisuals.publish(minecraft, false), null).active = !busy;
        } else if (!inRoom) {
            button(18, 92, 394, 30, text("create"), null, () -> command("room.create"), null);
            field(24, 132, 252, code, 24, value -> code = value);
            button(295, 132, 117, 28, text("join"), null,
                    () -> CloudVisuals.roomCommand(minecraft, "room.join", code.strip(), null, false), null);
        } else if (hasPartner) {
            button(18, 94, 190, 28, text("select_peer"), null, () -> CloudVisuals.selectPeer(minecraft), null);
            button(220, 94, 192, 28, text("leave"), null, () -> command("room.leave"), null);
            if (incoming) {
                button(18, 132, 190, 28, text("accept"), null,
                        () -> CloudVisuals.roomCommand(minecraft, "emote.pair.answer", null, null, true), null);
                button(220, 132, 192, 28, text("decline"), null, () -> command("emote.pair.answer"), null);
            } else if (outgoing) {
                button(18, 132, 394, 28, text("cancel"), null, () -> command("emote.pair.cancel"), null);
            } else {
                PairEmote selected = PairEmote.values()[emote];
                button(18, 132, 190, 28, ru.he3hauka.toolvisuals.client.localization.UiI18n.tr("toolvisuals.pairs." + selected.key),
                        null, () -> { emote = (emote + 1) % PairEmote.values().length; rebuildWidgets(); }, null);
                button(220, 132, 192, 28, text("invite"), null,
                        () -> CloudVisuals.roomCommand(minecraft, "emote.pair.invite", null, selected, false), null);
            }
        } else {
            button(18, 112, 192, 30, text("copy"), null, () -> {
                if (CloudVisuals.joinCode() != null) minecraft.keyboardHandler.setClipboard(CloudVisuals.joinCode());
            }, null).active = inviteCode != null;
            button(220, 112, 192, 30, text("leave"), null, () -> command("room.leave"), null);
        }
    }

    private void command(String type) { CloudVisuals.roomCommand(minecraft, type, null, null, false); }

    @Override public void tick() {
        if (connected != CloudVisuals.signedIn() || busy != CloudVisuals.busy() || inRoom != CloudVisuals.inRoom()
                || hasPartner != CloudVisuals.roomActive() || incoming != CloudVisuals.invitation(true)
                || outgoing != CloudVisuals.invitation(false) || !java.util.Objects.equals(inviteCode, CloudVisuals.joinCode())) {
            rebuildWidgets();
        }
    }

    @Override protected void paint(GuiGraphicsExtractor graphics, int mx, int my) {
        var hint = !rooms ? text("publish_hint") : hasPartner ? CloudVisuals.peerName(minecraft)
                : inviteCode != null && inRoom ? text("room_code", inviteCode) : text("rooms_hint");
        UiPaint.centered(graphics, UiPaint.fit(graphics, hint, 386, .78f), px + 18, py + 57, 394, 26, .78f, palette.text, 1);
        UiPaint.centered(graphics, CloudVisuals.status().getString(), px + 18, py + 177, 394, 26, .8f, palette.muted, 1);
    }
}
