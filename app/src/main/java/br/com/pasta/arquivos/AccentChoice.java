package br.com.pasta.arquivos;

import android.content.Context;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AccentChoice {
    private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{6})");

    final AccentPalette palette;
    final Integer hexColor;

    private AccentChoice(AccentPalette palette, Integer hexColor) {
        this.palette = palette;
        this.hexColor = hexColor;
    }

    static AccentChoice fromPreference(String value) {
        Integer hexColor = value != null && value.startsWith("#") ? parseHex(value) : null;
        return new AccentChoice(AccentPalette.fromPreference(value), hexColor);
    }

    static Integer parseHex(String value) {
        Matcher match = HEX.matcher(value.trim());
        return match.matches() ? 0xFF000000 | Integer.parseInt(match.group(1), 16) : null;
    }

    static String formatHex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    boolean isCustom() {
        return hexColor != null;
    }

    boolean isDefault() {
        return !isCustom() && palette == AccentPalette.DEFAULT;
    }

    String label() {
        return isCustom() ? formatHex(hexColor) : palette.label;
    }

    int color(Context context, boolean dark) {
        return isCustom() ? hexColor : palette.color(context, dark);
    }
}
