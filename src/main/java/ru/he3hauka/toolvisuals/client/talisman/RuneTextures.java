package ru.he3hauka.toolvisuals.client.talisman;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

public final class RuneTextures {
    static final Identifier SOURCE = Identifier.parse("minecraft:textures/misc/enchanted_glint_item.png");
    private static final RunePalette.Shade[] READY = new RunePalette.Shade[RunePalette.LIMIT];
    private static final RunePalette.Shade[] FAILED = new RunePalette.Shade[RunePalette.LIMIT];
    private static Object resources;
    private static double strength;

    private RuneTextures() {}

    public static Identifier id(int slot) {
        return Identifier.parse("toolvisuals:dynamic/rune_glint_" + slot);
    }

    public static boolean prepare(RunePalette.Shade shade) {
        var client = Minecraft.getInstance();
        var manager = client.getResourceManager();
        if (resources != manager || strength != GlintStrength.value()) {
            strength = GlintStrength.value();
            java.util.Arrays.fill(READY, null);
            java.util.Arrays.fill(FAILED, null);
            resources = manager;
        }
        int slot = shade.slot;
        if (READY[slot] == shade) return true;
        if (FAILED[slot] == shade) return false;
        try (var stream = manager.open(SOURCE)) {
            var image = NativeImage.read(stream);
            if (image.getWidth() > 1024 || image.getHeight() > 1024) {
                image.close();
                throw new IOException("Oversized glint texture");
            }
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    image.setPixel(x, y, recolor(image.getPixel(x, y), shade.rgb));
                }
            }
            client.getTextureManager().register(id(slot), new RuneTexture(image, strength));
            READY[slot] = shade;
            return true;
        } catch (IOException | RuntimeException error) {
            FAILED[slot] = shade;
            LoggerFactory.getLogger("ToolVisuals").warn("Using vanilla glint for talisman", error);
            return false;
        }
    }


    static int recolor(int pixel, int rgb) {
        double intensity = Math.max(pixel & 255, Math.max(pixel >> 8 & 255, pixel >> 16 & 255));
        return pixel & 0xff000000 | channel(intensity, rgb >> 16) << 16
                | channel(intensity, rgb >> 8) << 8 | channel(intensity, rgb);
    }

    static float scaled(int channel, double strength, int passes) {
        return (float)((channel & 255) * Math.sqrt(strength / passes));
    }

    private static int channel(double intensity, int component) {
        return (int)Math.round(intensity * Math.sqrt((component & 255) / 255.0));
    }
}
