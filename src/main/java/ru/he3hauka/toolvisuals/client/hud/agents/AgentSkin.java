package ru.he3hauka.toolvisuals.client.hud.agents;

import java.util.Arrays;
import net.minecraft.network.chat.Component;

public enum AgentSkin {
    CODEX("Codex", 0x829aff),
    CLAUDE("Claude", 0xf18a60),
    NOVA("Nova", 0xcc93ff),
    PIXEL("Pixel", 0x55efaa),
    GEMINI("Gemini", 0x5e9aff),
    DEEPSEEK("DeepSeek", 0x6a8fff),
    CHATGPT("ChatGPT", 0x51daaf),
    GITHUB("GitHub Copilot", 0xafc2ff),
    GROK("Grok", 0xe7eeff),
    MISTRAL("Mistral", 0xff932d),
    PERPLEXITY("Perplexity", 0x40e0d7),
    QWEN("Qwen", 0x9581ff),
    CURSOR("Cursor", 0xc3cfeb),
    COPILOT("Copilot", 0x73ddff),
    KIMI("Kimi", 0x679eff),
    ANTIGRAVITY("Antigravity", 0xffbf4f);

    private static final AgentSkin[] ALL = values();
    public final String name;
    public final int accent;

    AgentSkin(String name, int accent) {
        this.name = name;
        this.accent = 0xff000000 | accent;
    }

    public static String[] choices() {
        return Arrays.stream(ALL).map(s -> s.name).toArray(String[]::new);
    }

    public static AgentSkin at(int index) {
        return ALL[Math.floorMod(index, ALL.length)];
    }

    private static final class Labels {
        static final Component[] ITEMS = Arrays.stream(ALL).map(s -> Component.literal(s.name)).toArray(Component[]::new);
    }

    public Component label() {
        return Labels.ITEMS[ordinal()];
    }

    public static AgentSkin forChoice(Component label) {
        for (var skin : ALL) if (skin.label() == label) return skin;
        return null;
    }
}
