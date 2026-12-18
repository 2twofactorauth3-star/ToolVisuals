package ru.he3hauka.toolvisuals.client.chat.reply;

import java.util.List;
import java.util.regex.Pattern;

public final class ReplyPresets {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    public static final List<String> WIN = List.of(
            "! Слушай, {player}, тебе надо отдохнуть, ты слишком слаб, пойди травку пощупай не знаю.",
            "! {player}, хороший бой! Спасибо за игру.",
            "! GG, {player}!",
            "! {player}, этот раунд за мной. До реванша!",
            "! {player}, отправляю тебя на короткий перерыв. Без обид!");
    public static final List<String> LOSE = List.of(
            "! О боже, {player}, какое ты лакерное, порадуйся выбитой сетке",
            "! {player}, хороший бой! В этот раз ты сильнее.",
            "! GG, {player}, реванш?",
            "! {player}, раунд твой, но я ещё вернусь!",
            "! {player}, ладно, победу одалживаю. В следующий раз заберу!");
    public static final int CUSTOM = WIN.size();
    public static final int MAX_LENGTH = 256;
    private static final String PLAYER = "{player}";

    private ReplyPresets() {}

    // Reserve room for the longest valid name at every insertion, including repeated placeholders.
    public static boolean valid(String text) {
        if (text == null || text.length() > MAX_LENGTH || text.stripLeading().startsWith("/")) return false;
        if (text.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xa7 || c == 0x2028 || c == 0x2029
                || Character.getType(c) == Character.SURROGATE)) return false;
        return text.replace(PLAYER, "1234567890123456").length() <= MAX_LENGTH;
    }

    public static String message(boolean win, int preset, String name, String custom) {
        if (preset != CUSTOM) return message(win, preset, name);
        if (!valid(custom) || custom.isBlank() || name == null || !NAME.matcher(name).matches()) return null;
        return custom.strip().replace(PLAYER, name);
    }

    public static String message(boolean win, int preset, String name) {
        if (preset == CUSTOM || name == null || !NAME.matcher(name).matches()) return null;
        var messages = win ? WIN : LOSE;
        return messages.get(Math.clamp(preset, 0, messages.size() - 1)).replace(PLAYER, name);
    }
}
