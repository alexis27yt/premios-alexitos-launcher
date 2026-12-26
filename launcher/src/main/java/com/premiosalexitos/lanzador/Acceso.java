package com.premiosalexitos.lanzador;

import com.google.gson.JsonObject;

import java.time.Instant;

/**
 * Se entra solo con el usuario (Alexis, 26 dic): ya no hay clave del evento. acceso.json dice a qué server entrar y hasta cuándo.
 * Quién es quién lo comprueba el server con la huella de cada compu (la hace el mod).
 */
public final class Acceso {
    public record Resultado(boolean ok, String mensaje, String servidor, int puerto) {}

    public static Resultado revisar(String usuario) {
        if (!usuario.matches("[A-Za-z0-9_]{3,16}"))
            return new Resultado(false, "Tu usuario debe tener de 3 a 16 letras, números o guion bajo (sin espacios ni acentos).", null, 0);
        JsonObject a;
        try { a = Datos.json(Red.texto(Datos.BASE + "acceso.json")); }
        catch (Exception e) {
            Datos.log("acceso.json: " + e);
            return new Resultado(false, "No me pude conectar. Revisa tu internet e intenta otra vez.", null, 0);
        }
        if (a.has("expira")) {
            try {
                if (Instant.now().isAfter(Instant.parse(a.get("expira").getAsString())))
                    return new Resultado(false, "Los Premios Alexitos 2026 ya terminaron. ¡Gracias por venir! Nos vemos en 2027.", null, 0);
            } catch (Exception ignored) {}
        }
        return new Resultado(true, "", a.has("servidor") ? a.get("servidor").getAsString() : "premiosalexitos.exaroton.me", a.has("puerto") ? a.get("puerto").getAsInt() : 25565);
    }

    private Acceso() {}
}
