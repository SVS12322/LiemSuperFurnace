package vn.liem.liemsuperfurnace.util;

import org.bukkit.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Chuyen text config -> chuoi co mau (§). Ho tro &, &#RRGGBB. */
public final class Text {

    private static final Pattern HEX = Pattern.compile("&#([0-9A-Fa-f]{6})");
    private static final char SECTION = '\u00A7';

    private Text() {
    }

    public static String color(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', replaceHex(input));
    }

    private static String replaceHex(String input) {
        Matcher m = HEX.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            StringBuilder legacy = new StringBuilder();
            legacy.append(SECTION).append('x');
            for (char c : m.group(1).toCharArray()) {
                legacy.append(SECTION).append(c);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(legacy.toString()));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
