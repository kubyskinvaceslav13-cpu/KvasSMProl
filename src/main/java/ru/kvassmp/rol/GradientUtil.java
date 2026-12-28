package ru.kvassmp.rol;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import java.util.ArrayList;
import java.util.List;

public final class GradientUtil {

    private GradientUtil() {}

    public static Component animatedGradient(String text, List<String> hexColors, double phase) {
        if (text == null || text.isEmpty()) return Component.empty();
        List<TextColor> palette = new ArrayList<>();
        if (hexColors != null) {
            for (String hex : hexColors) {
                TextColor parsed = TextColor.fromHexString(hex);
                if (parsed != null) palette.add(parsed);
            }
        }
        if (palette.isEmpty()) palette.add(TextColor.color(0xFFFFFF));
        if (palette.size() == 1) return Component.text(text, palette.get(0));

        int len = text.length();
        Component result = Component.empty();
        double shiftedPhase = (phase % 1.0 + 1.0) % 1.0;

        for (int i = 0; i < len; i++) {
            double pos = ((double) i / Math.max(1, len - 1) + shiftedPhase) % 1.0;
            double scaled = pos * palette.size();
            int idxA = (int) Math.floor(scaled) % palette.size();
            int idxB = (idxA + 1) % palette.size();
            double t = scaled - Math.floor(scaled);

            TextColor color = lerp(palette.get(idxA), palette.get(idxB), t);
            result = result.append(Component.text(String.valueOf(text.charAt(i)), color));
        }
        return result;
    }

    public static TextColor phaseColor(List<String> hexColors, double phase) {
        List<TextColor> palette = new ArrayList<>();
        if (hexColors != null) {
            for (String hex : hexColors) {
                TextColor parsed = TextColor.fromHexString(hex);
                if (parsed != null) palette.add(parsed);
            }
        }
        if (palette.isEmpty()) return TextColor.color(0xFFFFFF);
        if (palette.size() == 1) return palette.get(0);

        double pos = (phase % 1.0 + 1.0) % 1.0;
        double scaled = pos * palette.size();
        int idxA = (int) Math.floor(scaled) % palette.size();
        int idxB = (idxA + 1) % palette.size();
        double t = scaled - Math.floor(scaled);
        return lerp(palette.get(idxA), palette.get(idxB), t);
    }

    private static TextColor lerp(TextColor a, TextColor b, double t) {
        int r = (int) Math.round(a.red() + (b.red() - a.red()) * t);
        int g = (int) Math.round(a.green() + (b.green() - a.green()) * t);
        int bl = (int) Math.round(a.blue() + (b.blue() - a.blue()) * t);
        return TextColor.color(clamp(r), clamp(g), clamp(bl));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
