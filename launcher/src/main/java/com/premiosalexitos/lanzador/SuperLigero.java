package com.premiosalexitos.lanzador;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Modo súper ligero para laptops muy justas: ventana chica (menos de la mitad de los pixeles), menús sin fondo borroso, pocas partículas y tope de 40 fps.
 * Solo se pone a los usuarios de la lista (van con su sha1). A los demás no les toca nada.
 */
final class SuperLigero {
    private static final Set<String> QUIENES = Set.of("5be892f9c51d68899c86444d7de4884c75853d12");

    static boolean es(String usuario) {
        try { return usuario != null && QUIENES.contains(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(usuario.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)))); }
        catch (Exception e) { return false; }
    }

    /** Lo escribe en options.txt (guarda una copia la primera vez). true si quedó puesto; si algo falla, el juego abre como siempre. */
    static boolean pon(String usuario, Path juego) {
        if (!es(usuario)) return false;
        try {
            Path f = juego.resolve("options.txt"), antes = juego.resolve("options.txt.antes");
            if (!Files.exists(f)) return false;
            if (!Files.exists(antes)) Files.copy(f, antes);
            Map<String, String> n = new LinkedHashMap<>();
            n.put("overrideWidth", "854"); n.put("overrideHeight", "480"); n.put("fullscreen", "false"); n.put("fullscreenResolution", "800x600@60:24");
            n.put("renderDistance", "5"); n.put("simulationDistance", "5"); n.put("entityDistanceScaling", "0.75"); n.put("maxFps", "40"); n.put("particles", "2");
            n.put("mipmapLevels", "2"); n.put("ao", "false"); n.put("entityShadows", "false"); n.put("biomeBlendRadius", "0"); n.put("enableVsync", "false");
            n.put("bobView", "false"); n.put("menuBackgroundBlurriness", "0");
            List<String> l = new ArrayList<>();
            for (String s : Files.readAllLines(f, StandardCharsets.UTF_8)) { int i = s.indexOf(':'); if (i < 0 || !n.containsKey(s.substring(0, i))) l.add(s); }
            n.forEach((k, v) -> l.add(k + ":" + v));
            Files.writeString(f, String.join("\n", l) + "\n", StandardCharsets.UTF_8);
            Datos.log("Modo súper ligero puesto");
            return true;
        } catch (Exception e) { Datos.log("súper ligero: " + e); return false; }
    }

    private SuperLigero() {}
}
