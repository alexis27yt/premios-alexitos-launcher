package com.premiosalexitos.lanzador;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * Instala Minecraft 1.21.11 (desde los servidores de Mojang) + Fabric Loader, y arma todo lo necesario
 * para arrancarlo: classpath, argumentos y assets.
 */
public final class Instalador {
    public static final String MC = "1.21.11";

    /** Lo que se necesita para arrancar. */
    public static final class Perfil {
        public final List<Path> classpath = new ArrayList<>();
        public String mainClass;
        public JsonObject vanilla;
        public JsonArray jvmFabric = new JsonArray(), gameFabric = new JsonArray();
        public String assetIndex;
    }

    public interface Aviso { void estado(String texto, double avance); }

    private static String os() { return Datos.WINDOWS ? "windows" : System.getProperty("os.name", "").toLowerCase().contains("mac") ? "osx" : "linux"; }

    /** ¿Aplica esta regla de Mojang a esta compu? */
    static boolean reglas(JsonElement r) {
        if (r == null || !r.isJsonArray()) return true;
        boolean permitido = false;
        for (JsonElement e : r.getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            boolean aplica = true;
            if (o.has("os")) {
                JsonObject os = o.getAsJsonObject("os");
                if (os.has("name") && !os.get("name").getAsString().equals(os())) aplica = false;
                if (os.has("arch") && os.get("arch").getAsString().equals("x86") && System.getProperty("os.arch", "").contains("64")) aplica = false;
            }
            if (o.has("features")) aplica = false;   // demo, resolución, quick play: los manejamos aparte
            if (aplica) permitido = o.get("action").getAsString().equals("allow");
        }
        return permitido;
    }

    public static Perfil instalar(Aviso aviso) throws Exception {
        Path comp = Datos.compartido();
        Perfil p = new Perfil();
        aviso.estado("Revisando Minecraft " + MC + "…", 0.02);
        // 1. versión vanilla
        Path vj = comp.resolve("versions").resolve(MC).resolve(MC + ".json");
        if (!Files.exists(vj)) {
            JsonObject man = Datos.json(Red.texto("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"));
            String url = null;
            for (JsonElement e : man.getAsJsonArray("versions"))
                if (e.getAsJsonObject().get("id").getAsString().equals(MC)) url = e.getAsJsonObject().get("url").getAsString();
            if (url == null) throw new IOException("Mojang no tiene la versión " + MC);
            Files.createDirectories(vj.getParent());
            Files.writeString(vj, Red.texto(url));
        }
        JsonObject v = Datos.json(Files.readString(vj));
        p.vanilla = v;
        List<Red.Archivo> bajar = new ArrayList<>();
        JsonObject cliente = v.getAsJsonObject("downloads").getAsJsonObject("client");
        Path jar = comp.resolve("versions").resolve(MC).resolve(MC + ".jar");
        bajar.add(new Red.Archivo(cliente.get("url").getAsString(), jar, cliente.get("sha1").getAsString(), cliente.get("size").getAsLong()));
        // librerías vanilla (las nativas de 1.21 vienen como librerías con clasificador)
        Set<String> vistas = new HashSet<>();
        List<Path> libs = new ArrayList<>();
        for (JsonElement e : v.getAsJsonArray("libraries")) {
            JsonObject l = e.getAsJsonObject();
            if (!reglas(l.get("rules"))) continue;
            JsonObject art = l.getAsJsonObject("downloads").getAsJsonObject("artifact");
            if (art == null) continue;
            Path f = comp.resolve("libraries").resolve(art.get("path").getAsString());
            bajar.add(new Red.Archivo(art.get("url").getAsString(), f, art.get("sha1").getAsString(), art.get("size").getAsLong()));
            libs.add(f);
            vistas.add(l.get("name").getAsString());
        }
        // 2. Fabric
        aviso.estado("Revisando Fabric…", 0.04);
        Path fj = comp.resolve("versions").resolve("fabric-" + MC).resolve("perfil.json");
        String loader = null;
        try {
            JsonArray ls = Datos.GSON.fromJson(Red.texto("https://meta.fabricmc.net/v2/versions/loader/" + MC), JsonArray.class);
            for (JsonElement e : ls) if (e.getAsJsonObject().getAsJsonObject("loader").get("stable").getAsBoolean()) { loader = e.getAsJsonObject().getAsJsonObject("loader").get("version").getAsString(); break; }
        } catch (Exception e) { Datos.log("meta fabric: " + e); }
        JsonObject fab;
        if (loader != null && (!Files.exists(fj) || !Files.readString(fj).contains("\"" + loader + "\"") && !Files.readString(fj).contains(loader))) {
            String txt = Red.texto("https://meta.fabricmc.net/v2/versions/loader/" + MC + "/" + loader + "/profile/json");
            Files.createDirectories(fj.getParent());
            Files.writeString(fj, txt);
        }
        if (!Files.exists(fj)) throw new IOException("No se pudo bajar Fabric");
        fab = Datos.json(Files.readString(fj));
        List<Path> libsFabric = new ArrayList<>();
        for (JsonElement e : fab.getAsJsonArray("libraries")) {
            JsonObject l = e.getAsJsonObject();
            String nombre = l.get("name").getAsString();
            String ruta = ruta(nombre);
            String base = l.has("url") ? l.get("url").getAsString() : "https://maven.fabricmc.net/";
            if (!base.endsWith("/")) base += "/";
            Path f = comp.resolve("libraries").resolve(ruta);
            bajar.add(new Red.Archivo(base + ruta, f, l.has("sha1") ? l.get("sha1").getAsString() : null, l.has("size") ? l.get("size").getAsLong() : -1));
            libsFabric.add(f);
        }
        // si Fabric trae una versión distinta de una librería vanilla (p. ej. ASM), gana la de Fabric
        Set<String> deFabric = new HashSet<>();
        for (JsonElement e : fab.getAsJsonArray("libraries")) deFabric.add(sinVersion(e.getAsJsonObject().get("name").getAsString()));
        for (JsonElement e : v.getAsJsonArray("libraries")) {
            JsonObject l = e.getAsJsonObject();
            if (!reglas(l.get("rules"))) continue;
            JsonObject art = l.getAsJsonObject("downloads").getAsJsonObject("artifact");
            if (art == null) continue;
            if (deFabric.contains(sinVersion(l.get("name").getAsString()))) libs.remove(comp.resolve("libraries").resolve(art.get("path").getAsString()));
        }
        p.classpath.addAll(libsFabric);
        p.classpath.addAll(libs);
        p.classpath.add(jar);
        p.mainClass = fab.get("mainClass").getAsString();
        if (fab.has("arguments")) {
            JsonObject args = fab.getAsJsonObject("arguments");
            if (args.has("jvm")) p.jvmFabric = args.getAsJsonArray("jvm");
            if (args.has("game")) p.gameFabric = args.getAsJsonArray("game");
        }
        // 3. assets (sonidos, idiomas, texturas de vanilla)
        JsonObject ai = v.getAsJsonObject("assetIndex");
        p.assetIndex = ai.get("id").getAsString();
        Path aif = comp.resolve("assets").resolve("indexes").resolve(p.assetIndex + ".json");
        Red.Archivo indice = new Red.Archivo(ai.get("url").getAsString(), aif, ai.get("sha1").getAsString(), ai.get("size").getAsLong());
        if (!Red.listo(indice)) Red.bajar(indice, null);
        JsonObject objetos = Datos.json(Files.readString(aif)).getAsJsonObject("objects");
        for (Map.Entry<String, JsonElement> e : objetos.entrySet()) {
            String h = e.getValue().getAsJsonObject().get("hash").getAsString();
            long t = e.getValue().getAsJsonObject().get("size").getAsLong();
            String r = h.substring(0, 2) + "/" + h;
            bajar.add(new Red.Archivo("https://resources.download.minecraft.net/" + r, comp.resolve("assets").resolve("objects").resolve(r), h, t));
        }
        // 4. descargar lo que falte (los assets ya bajados no se vuelven a revisar con sha1 para ir rápido)
        aviso.estado("Revisando archivos…", 0.06);
        List<Red.Archivo> faltan = new ArrayList<>();
        for (Red.Archivo a : bajar) {
            boolean esAsset = a.destino().startsWith(comp.resolve("assets").resolve("objects"));
            if (esAsset ? !(Files.isRegularFile(a.destino()) && Files.size(a.destino()) == a.tam()) : !Red.listo(a)) faltan.add(a);
        }
        if (!faltan.isEmpty()) {
            long mb = faltan.stream().mapToLong(Red.Archivo::tam).sum() / (1024 * 1024);
            Datos.log("Minecraft: faltan " + faltan.size() + " archivos (" + mb + " MB)");
            Red.bajarTodos(faltan, (h, t) -> aviso.estado("Descargando Minecraft " + MC + "… " + h / (1024 * 1024) + " de " + t / (1024 * 1024) + " MB",
                    0.06 + 0.6 * h / (double) t));
        }
        return p;
    }

    /** "grupo:artefacto:versión[:clasificador]" → ruta maven */
    static String ruta(String nombre) {
        String[] s = nombre.split(":");
        String g = s[0].replace('.', '/'), a = s[1], ver = s[2];
        String cl = s.length > 3 ? "-" + s[3] : "";
        return g + "/" + a + "/" + ver + "/" + a + "-" + ver + cl + ".jar";
    }

    static String sinVersion(String nombre) {
        String[] s = nombre.split(":");
        return s[0] + ":" + s[1] + (s.length > 3 ? ":" + s[3] : "");
    }

    private Instalador() {}
}
