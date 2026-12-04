package com.premiosalexitos.lanzador;

import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Revisa la clave del evento. Mientras la web no esté en línea, contra acceso.json del repositorio
 * (solo trae una sal y el hash; la clave no se puede leer). Cuando acceso.json trae "web", pregunta a la web.
 */
public final class Acceso {
    public record Resultado(boolean ok, String mensaje, String servidor, int puerto, byte[] llave) {
        Resultado(boolean ok, String mensaje, String servidor, int puerto) { this(ok, mensaje, servidor, puerto, null); }
    }

    public static Resultado revisar(String usuario, String clave) {
        if (!usuario.matches("[A-Za-z0-9_]{3,16}"))
            return new Resultado(false, "Tu usuario debe tener de 3 a 16 letras, números o guion bajo (sin espacios ni acentos).", null, 0);
        if (clave.isBlank()) return new Resultado(false, "Escribe la clave del evento.", null, 0);
        JsonObject a;
        try { a = Datos.json(Red.texto(Datos.BASE + "acceso.json")); }
        catch (Exception e) {
            Datos.log("acceso.json: " + e);
            return new Resultado(false, "No me pude conectar para revisar la clave. Revisa tu internet e intenta otra vez.", null, 0);
        }
        String servidor = a.has("servidor") ? a.get("servidor").getAsString() : "premiosalexitos.exaroton.me";
        int puerto = a.has("puerto") ? a.get("puerto").getAsInt() : 25565;
        if (a.has("expira")) {
            try {
                if (Instant.now().isAfter(Instant.parse(a.get("expira").getAsString())))
                    return new Resultado(false, "Los Premios Alexitos 2026 ya terminaron. ¡Gracias por venir! Nos vemos en 2027.", null, 0);
            } catch (Exception ignored) {}
        }
        if (a.has("web") && !a.get("web").isJsonNull() && !a.get("web").getAsString().isBlank()) {
            try {
                JsonObject q = new JsonObject();
                q.addProperty("usuario", usuario);
                q.addProperty("clave", clave);
                q.addProperty("launcher", Datos.VERSION);
                JsonObject r = Datos.json(Red.post(a.get("web").getAsString(), q.toString()));
                boolean ok = r.has("ok") && r.get("ok").getAsBoolean();
                String msg = r.has("mensaje") ? r.get("mensaje").getAsString() : ok ? "" : "La clave no es correcta.";
                return new Resultado(ok, msg, servidor, puerto, ok ? abrir(a, clave.trim()) : null);
            } catch (Exception e) {
                Datos.log("web: " + e);   // si la web falla, se usa el hash de respaldo
            }
        }
        String sal = a.get("sal").getAsString();
        String esperado = a.get("hash").getAsString();
        boolean ok = MessageDigest.isEqual(hash(sal, clave.trim()).getBytes(StandardCharsets.UTF_8), esperado.getBytes(StandardCharsets.UTF_8));
        return new Resultado(ok, ok ? "" : "La clave no es correcta. Pídesela a Alexis.", servidor, puerto, ok ? abrir(a, clave.trim()) : null);
    }

    static String hash(String sal, String clave) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest((sal + ":" + clave).getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < 20000; i++) h = md.digest(h);   // más lento de adivinar
            return HexFormat.of().formatHex(h);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** Para generar acceso.json: java -cp launcher.jar com.premiosalexitos.lanzador.Acceso <clave> */
    /** La llave del mod viene cifrada en acceso.json: solo se abre con la clave correcta del evento. */
    static byte[] abrir(JsonObject a, String clave) {
        if (!a.has("llave")) return null;
        try {
            byte[] todo = java.util.Base64.getDecoder().decode(a.get("llave").getAsString());
            javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            c.init(javax.crypto.Cipher.DECRYPT_MODE, aes(a.get("sal").getAsString(), clave), new javax.crypto.spec.GCMParameterSpec(128, todo, 0, 12));
            return c.doFinal(todo, 12, todo.length - 12);
        } catch (Exception e) { Datos.log("llave: " + e); return null; }
    }

    private static javax.crypto.spec.SecretKeySpec aes(String sal, String clave) {
        return new javax.crypto.spec.SecretKeySpec(HexFormat.of().parseHex(hash(sal + ":llave", clave)), "AES");
    }

    /** Deja la llave donde el mod la busca (config/premiosalexitos/llave.bin). */
    static void guardarLlave(byte[] llave) throws java.io.IOException {
        if (llave == null) return;
        java.nio.file.Path f = Datos.juego().resolve("config").resolve("premiosalexitos").resolve("llave.bin");
        java.nio.file.Files.createDirectories(f.getParent());
        java.nio.file.Files.write(f, llave);
    }

    /** Genera acceso.json: java -cp launcher.jar ...Acceso CLAVE SECRETO_HEX */
    public static void main(String[] args) throws Exception {
        byte[] s = new byte[16];
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        rnd.nextBytes(s);
        String sal = HexFormat.of().formatHex(s);
        String llave = "";
        if (args.length > 1) {
            byte[] iv = new byte[12];
            rnd.nextBytes(iv);
            javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            c.init(javax.crypto.Cipher.ENCRYPT_MODE, aes(sal, args[0]), new javax.crypto.spec.GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(HexFormat.of().parseHex(args[1].trim()));
            byte[] todo = new byte[12 + ct.length];
            System.arraycopy(iv, 0, todo, 0, 12);
            System.arraycopy(ct, 0, todo, 12, ct.length);
            llave = java.util.Base64.getEncoder().encodeToString(todo);
        }
        System.out.println("{\"sal\": \"" + sal + "\", \"hash\": \"" + hash(sal, args[0]) + "\", \"llave\": \"" + llave + "\"}");
    }

    private Acceso() {}
}
