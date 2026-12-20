package ru.he3hauka.toolvisuals.client.talisman;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public final class TalismanIndicator implements ClientModInitializer {
    private static volatile RunePalette palette;
    private final Path folder = FabricLoader.getInstance().getConfigDir().resolve("toolvisuals/talismans");

    public static RunePalette palette() {
        return palette;
    }

    @Override public void onInitializeClient() {
        try {
            palette = RunePalette.bundled();
            GlintStrength.load(folder);
            palette = RunePalette.initialize(folder);
        } catch (IOException | SecurityException error) {
            LoggerFactory.getLogger("ToolVisuals").warn("Could not load talisman palette, using bundled defaults", error);
        }
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                dispatcher.register(literal("tvtalisman")
                        .executes(ctx -> describe(ctx.getSource()))
                        .then(literal("strength").executes(ctx -> strength(ctx.getSource()))
                                .then(argument("value", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1.5, 3))
                                        .executes(ctx -> {
                                            if (!GlintStrength.save(ctx.getArgument("value", Double.class))) {
                                                ctx.getSource().sendError(UiI18n.tr("toolvisuals.strength.error"));
                                                return 0;
                                            }
                                            return strength(ctx.getSource());
                                        })))
                        .then(literal("check").executes(ctx -> check(ctx.getSource())))
                        .then(literal("use").then(argument("name", StringArgumentType.word())
                                .executes(ctx -> select(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))));
    }

    private static int strength(FabricClientCommandSource source) {
        source.sendFeedback(UiI18n.tr("toolvisuals.strength.value", GlintStrength.value()));
        return 1;
    }

    private int select(FabricClientCommandSource source, String name) {
        try {
            var next = RunePalette.load(folder, name);
            Files.writeString(folder.resolve("active.txt"), next.name);
            palette = next;
            return describe(source);
        } catch (IOException | SecurityException error) {
            source.sendError(UiI18n.tr("toolvisuals.talisman.error"));
            return 0;
        }
    }

    private static int describe(FabricClientCommandSource source) {
        source.sendFeedback(UiI18n.tr("toolvisuals.talisman.palette", palette == null ? "—" : palette.name));
        return 1;
    }

    private static int check(FabricClientCommandSource source) {
        int totems = 0, values = 0, ids = 0, known = 0;
        for (var player : source.getPlayer().level().players()) {
            if (player == source.getPlayer()) continue;
            var stack = player.getOffhandItem();
            if (!stack.is(Items.TOTEM_OF_UNDYING)) continue;
            totems++;
            var tags = RuneData.values(stack);
            if (tags != null) values++;
            String id = RuneData.id(tags);
            if (!id.isEmpty()) ids++;
            if (palette != null && palette.entries.containsKey(id)) known++;
        }
        source.sendFeedback(UiI18n.tr("toolvisuals.talisman.check", totems, values, ids, known));
        return 1;
    }
}
