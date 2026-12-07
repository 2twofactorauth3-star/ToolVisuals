package ru.he3hauka.toolvisuals.client.social;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.cloud.CloudScreen;
import ru.he3hauka.toolvisuals.client.module.VisualModule;

public final class PairedEmoteInput {
    private PairedEmoteInput() {}

    public static void tick(Minecraft client) {
        while(ToolVisualsClient.pairedEmoteKey.consumeClick()) {
            if(client.player==null||client.level==null||!client.isWindowActive()||client.gui.screen()!=null||client.gui.overlay()!=null
                    ||!ToolVisualsClient.CONFIG.active(VisualModule.ANIMATIONS))continue;
            KeyMapping.releaseAll();
            client.gui.setScreen(new CloudScreen(null,true));
        }
    }
}
