package br.com.pasta.arquivos;

import android.content.Context;

enum AccentPalette {
    DEFAULT("Padrão (roxo)", R.color.light_accent, R.color.dark_accent, 0, 0),
    BLUE("Azul", R.color.accent_blue_light, R.color.accent_blue_dark,
        R.style.AccentBlueLight, R.style.AccentBlueDark),
    TEAL("Turquesa", R.color.accent_teal_light, R.color.accent_teal_dark,
        R.style.AccentTealLight, R.style.AccentTealDark),
    GREEN("Verde", R.color.accent_green_light, R.color.accent_green_dark,
        R.style.AccentGreenLight, R.style.AccentGreenDark),
    PINK("Rosa", R.color.accent_pink_light, R.color.accent_pink_dark,
        R.style.AccentPinkLight, R.style.AccentPinkDark),
    ORANGE("Laranja", R.color.accent_orange_light, R.color.accent_orange_dark,
        R.style.AccentOrangeLight, R.style.AccentOrangeDark);

    final String label;
    private final int lightColor;
    private final int darkColor;
    private final int lightOverlay;
    private final int darkOverlay;

    AccentPalette(String label, int lightColor, int darkColor, int lightOverlay, int darkOverlay) {
        this.label = label;
        this.lightColor = lightColor;
        this.darkColor = darkColor;
        this.lightOverlay = lightOverlay;
        this.darkOverlay = darkOverlay;
    }

    static AccentPalette fromPreference(String value) {
        for (AccentPalette palette : values()) {
            if (palette.name().equals(value)) {
                return palette;
            }
        }
        return DEFAULT;
    }

    int color(Context context, boolean dark) {
        return context.getColor(dark ? darkColor : lightColor);
    }

    void apply(Context context, boolean dark) {
        int overlay = dark ? darkOverlay : lightOverlay;
        if (overlay != 0) {
            context.getTheme().applyStyle(overlay, true);
        }
    }
}
