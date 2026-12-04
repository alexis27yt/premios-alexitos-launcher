package com.premiosalexitos.lanzador;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * Los archivos del evento (manifiesto.json): mods, pack, videos y voces. La carpeta de mods queda
 * EXACTAMENTE como dice el manifiesto (nadie mete mods propios). También deja listas las opciones del juego.
 */
public final class Evento {
    public record Resultado(JsonObject manifiesto, String launcherNuevo) {}

    public static Resultado preparar(Instalador.Aviso aviso, String servidor, int puerto) throws Exception {
        aviso.estado("Revisando los archivos del evento…", 0.68);
        JsonObject m = Datos.json(Red.texto(Datos.BASE + "manifiesto.json"));
        Path juego = Datos.juego();
        List<Red.Archivo> lista = new ArrayList<>();
        List<Union> uniones = new ArrayList<>();
        Set<String> mods = new HashSet<>();
        for (JsonElement e : m.getAsJsonArray("archivos")) {
            JsonObject a = e.getAsJsonObject();
            if (a.has("so") && !a.get("so").getAsString().equals(Datos.WINDOWS ? "windows" : "linux")) continue;   // p. ej. ffmpeg.exe
            String destino = a.get("destino").getAsString();
            Path f = juego.resolve(destino).normalize();
            if (!f.startsWith(juego)) continue;   // nunca fuera de la carpeta del juego
            Red.Archivo entero = new Red.Archivo(a.has("url") ? a.get("url").getAsString() : null, f, a.get("sha1").getAsString(), a.get("tam").getAsLong());
            if (a.has("partes")) {
                // archivos grandes (videos) van en partes de <100 MB por el límite de GitHub; se unen al final
                if (!Red.listo(entero)) {
                    List<Path> piezas = new ArrayList<>();
                    int i = 0;
                    for (JsonElement pe : a.getAsJsonArray("partes")) {
                        JsonObject q = pe.getAsJsonObject();
                        Path pz = Datos.carpeta().resolve("partes").resolve(destino.replace('/', '_') + "." + (i++));
                        piezas.add(pz);
                        lista.add(new Red.Archivo(q.get("url").getAsString(), pz, q.get("sha1").getAsString(), q.get("tam").getAsLong()));
                    }
                    uniones.add(new Union(entero, piezas));
                }
            } else lista.add(entero);
            if (destino.startsWith("mods/")) mods.add(f.getFileName().toString());
        }
        // carpeta de mods cerrada: se borra lo que no venga en el manifiesto
        Path dm = juego.resolve("mods");
        Files.createDirectories(dm);
        try (Stream<Path> s = Files.list(dm)) {
            for (Path f : s.toList()) if (!mods.contains(f.getFileName().toString())) {
                Datos.log("Quitando mod que no es del evento: " + f.getFileName());
                if (Files.isDirectory(f)) borrar(f); else Files.deleteIfExists(f);
            }
        }
        Red.bajarTodos(lista, (h, t) -> aviso.estado("Descargando los archivos del evento… " + h / (1024 * 1024) + " de " + t / (1024 * 1024) + " MB",
                0.68 + 0.27 * h / (double) t));
        for (Union u : uniones) unir(u);
        opciones(juego, m);
        servidores(juego, servidor, puerto);
        String nuevo = null;
        if (m.has("launcher")) {
            JsonObject l = m.getAsJsonObject("launcher");
            if (Version.menor(Datos.VERSION, l.get("version").getAsString())) nuevo = l.get("url").getAsString() + "|" + l.get("sha1").getAsString() + "|" + l.get("tam").getAsLong();
        }
        return new Resultado(m, nuevo);
    }

    private record Union(Red.Archivo destino, List<Path> piezas) {}

    private static void unir(Union u) throws IOException {
        Path f = u.destino().destino(), tmp = f.resolveSibling(f.getFileName() + ".uniendo");
        Files.createDirectories(f.getParent());
        try (var out = Files.newOutputStream(tmp)) { for (Path p : u.piezas()) Files.copy(p, out); }
        if (!u.destino().sha1().equalsIgnoreCase(Red.sha1(tmp))) { Files.deleteIfExists(tmp); throw new IOException("El video llegó dañado: " + f.getFileName()); }
        Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        for (Path p : u.piezas()) Files.deleteIfExists(p);
    }

    private static void borrar(Path d) throws IOException {
        try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p); }
    }

    /** options.txt: la primera vez se crea con lo del evento; después solo se aseguran idioma y pack. */
    static void opciones(Path juego, JsonObject m) throws IOException {
        Path f = juego.resolve("options.txt");
        Map<String, String> o = new LinkedHashMap<>();
        if (Files.exists(f)) for (String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
            int i = l.indexOf(':');
            if (i > 0) o.put(l.substring(0, i), l.substring(i + 1));
        } else {
            o.put("version", "4671");
            o.put("renderDistance", "10");
            o.put("simulationDistance", "8");
            o.put("guiScale", "0");
            o.put("fov", "0.0");
            o.put("soundCategory_music", "0.0");
            o.put("soundCategory_record", "1.0");
            o.put("soundCategory_voice", "1.0");
            o.put("tutorialStep", "none");
            o.put("skipMultiplayerWarning", "true");
            o.put("onboardAccessibility", "false");
            o.put("joinedFirstServer", "true");
            o.put("key_key.premiosalexitos.hablar", "key.keyboard.v");
        }
        o.put("lang", "es_mx");
        // el pack de la gala lo manda el server; aquí solo si el manifiesto pide uno local
        String pack = m.has("pack") ? m.get("pack").getAsString() : "";
        o.put("resourcePacks", pack.isBlank() ? "[\"vanilla\"]" : "[\"vanilla\",\"file/" + pack + "\"]");
        o.put("incompatibleResourcePacks", "[]");
        StringBuilder sb = new StringBuilder();
        for (var e : o.entrySet()) sb.append(e.getKey()).append(':').append(e.getValue()).append('\n');
        Files.createDirectories(juego);
        Files.writeString(f, sb.toString(), StandardCharsets.UTF_8);
        // Iris: los shaders empiezan apagados
        Path iris = juego.resolve("config").resolve("iris.properties");
        if (!Files.exists(iris)) { Files.createDirectories(iris.getParent()); Files.writeString(iris, "enableShaders=false\n"); }
    }

    /** servers.dat con la gala ya agregada y las texturas del server aceptadas. */
    static void servidores(Path juego, String host, int puerto) throws IOException {
        String dir = puerto == 25565 ? host : host + ":" + puerto;
        Nbt.Compuesto server = new Nbt.Compuesto()
                .texto("name", "§6§lPremios Alexitos 2026")
                .texto("ip", dir)
                .byteVal("acceptTextures", (byte) 1)
                .byteVal("hidden", (byte) 0);
        Nbt.Compuesto raiz = new Nbt.Compuesto().lista("servers", List.of(server));
        Files.createDirectories(juego);
        Files.write(juego.resolve("servers.dat"), Nbt.escribir(raiz));
    }

    private Evento() {}
}
