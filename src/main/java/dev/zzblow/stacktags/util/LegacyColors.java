package dev.zzblow.stacktags.util;

/**
 * Converts legacy colour codes (&c, §c, &#RRGGBB, &x&R&R&G&G&B&B) into MiniMessage tags so that
 * placeholder output such as LuckPerms prefixes can sit inside MiniMessage text.
 */
public final class LegacyColors {

    // Legacy colour codes also cancel &l/&o/&n/&m/&k, MiniMessage colour tags don't.
    // Without this "&4&lADMIN &7name" ends up with a bold name.
    private static final String END_FORMATS = "<!bold><!italic><!underlined><!strikethrough><!obfuscated>";

    private LegacyColors() {
    }

    public static boolean containsLegacy(String s) {
        return s.indexOf('&') >= 0 || s.indexOf('§') >= 0;
    }

    public static String toMiniMessage(String in) {
        if (!containsLegacy(in)) {
            return in;
        }
        int len = in.length();
        StringBuilder out = new StringBuilder(len + 16);
        for (int i = 0; i < len; i++) {
            char c = in.charAt(i);
            if ((c == '&' || c == '§') && i + 1 < len) {
                char code = Character.toLowerCase(in.charAt(i + 1));

                // &#RRGGBB
                if (code == '#' && i + 7 < len && isHex(in, i + 2, 6)) {
                    out.append(END_FORMATS).append("<#").append(in, i + 2, i + 8).append('>');
                    i += 7;
                    continue;
                }
                // &x&R&R&G&G&B&B (Bungee hex)
                if (code == 'x' && i + 13 < len && isBungeeHex(in, i + 2)) {
                    out.append(END_FORMATS).append("<#");
                    for (int k = 0; k < 6; k++) {
                        out.append(in.charAt(i + 3 + k * 2));
                    }
                    out.append('>');
                    i += 13;
                    continue;
                }
                String tag = tagFor(code);
                if (tag != null) {
                    if (isColor(code)) {
                        out.append(END_FORMATS);
                    }
                    out.append(tag);
                    i++;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    private static boolean isHex(String s, int from, int count) {
        if (from + count > s.length()) {
            return false;
        }
        for (int i = from; i < from + count; i++) {
            if (Character.digit(s.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean isBungeeHex(String s, int from) {
        if (from + 12 > s.length()) {
            return false;
        }
        for (int k = 0; k < 6; k++) {
            char marker = s.charAt(from + k * 2);
            if (marker != '&' && marker != '§') {
                return false;
            }
            if (Character.digit(s.charAt(from + k * 2 + 1), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean isColor(char code) {
        return (code >= '0' && code <= '9') || (code >= 'a' && code <= 'f');
    }

    private static String tagFor(char code) {
        return switch (code) {
            case '0' -> "<black>";
            case '1' -> "<dark_blue>";
            case '2' -> "<dark_green>";
            case '3' -> "<dark_aqua>";
            case '4' -> "<dark_red>";
            case '5' -> "<dark_purple>";
            case '6' -> "<gold>";
            case '7' -> "<gray>";
            case '8' -> "<dark_gray>";
            case '9' -> "<blue>";
            case 'a' -> "<green>";
            case 'b' -> "<aqua>";
            case 'c' -> "<red>";
            case 'd' -> "<light_purple>";
            case 'e' -> "<yellow>";
            case 'f' -> "<white>";
            case 'k' -> "<obfuscated>";
            case 'l' -> "<bold>";
            case 'm' -> "<strikethrough>";
            case 'n' -> "<underlined>";
            case 'o' -> "<italic>";
            case 'r' -> "<reset>";
            default -> null;
        };
    }
}
