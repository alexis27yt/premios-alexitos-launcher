package com.premiosalexitos.lanzador;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Arranca Minecraft con Fabric, el usuario del evento y entrando directo al server de la gala. */
public final class Juego {

    public static Process arrancar(Instalador.Perfil p, String usuario, int memoriaMb, String servidor, int puerto) throws Exception {
        Path comp = Datos.compartido(), juego = Datos.juego();
        Files.createDirectories(juego);
        Path nativos = comp.resolve("natives").resolve(Instalador.MC);
        Files.createDirectories(nativos);
        String uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + usuario).getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
        Map<String, String> var = new HashMap<>();
        var.put("auth_player_name", usuario);
        var.put("version_name", "premios-alexitos-" + Instalador.MC);
        var.put("game_directory", juego.toString());
        var.put("assets_root", comp.resolve("assets").toString());
        var.put("assets_index_name", p.assetIndex);
        var.put("auth_uuid", uuid);
        var.put("auth_access_token", "0");
        var.put("clientid", "0");
        var.put("auth_xuid", "0");
        var.put("user_type", "legacy");
        var.put("version_type", "release");
        var.put("natives_directory", nativos.toString());
        var.put("launcher_name", "premios-alexitos");
        var.put("launcher_version", Datos.VERSION);
        StringJoiner cp = new StringJoiner(File.pathSeparator);
        for (Path x : p.classpath) cp.add(x.toString());
        var.put("classpath", cp.toString());
        var.put("classpath_separator", File.pathSeparator);
        var.put("library_directory", comp.resolve("libraries").toString());

        String java = Path.of(System.getProperty("java.home"), "bin", Datos.WINDOWS ? "javaw.exe" : "java").toString();
        List<String> cmd = new ArrayList<>();
        cmd.add(java);
        cmd.add("-Xms512M");
        cmd.add("-Xmx" + memoriaMb + "M");
        cmd.add("-XX:+UseG1GC");
        cmd.add("-XX:MaxGCPauseMillis=50");
        cmd.add("-Dfile.encoding=UTF-8");
        cmd.add("-Dpremios.launcher=" + Datos.VERSION);
        argumentos(p.vanilla.getAsJsonObject("arguments").getAsJsonArray("jvm"), var, cmd);
        argumentos(p.jvmFabric, var, cmd);
        cmd.add(p.mainClass);
        argumentos(p.vanilla.getAsJsonObject("arguments").getAsJsonArray("game"), var, cmd);
        argumentos(p.gameFabric, var, cmd);
        cmd.add("--width"); cmd.add("1280"); cmd.add("--height"); cmd.add("720");
        cmd.add("--quickPlayMultiplayer");
        cmd.add(puerto == 25565 ? servidor : servidor + ":" + puerto);
        Datos.log("Arrancando Minecraft (" + memoriaMb + " MB) como " + usuario);
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(juego.toFile());
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(Datos.carpeta().resolve("minecraft.log").toFile()));
        return pb.start();
    }

    private static void argumentos(JsonArray arr, Map<String, String> var, List<String> cmd) {
        if (arr == null) return;
        for (JsonElement e : arr) {
            if (e.isJsonPrimitive()) cmd.add(poner(e.getAsString(), var));
            else {
                JsonObject o = e.getAsJsonObject();
                if (!Instalador.reglas(o.get("rules"))) continue;
                JsonElement val = o.get("value");
                if (val.isJsonArray()) for (JsonElement x : val.getAsJsonArray()) cmd.add(poner(x.getAsString(), var));
                else cmd.add(poner(val.getAsString(), var));
            }
        }
    }

    private static String poner(String s, Map<String, String> var) {
        for (var e : var.entrySet()) s = s.replace("${" + e.getKey() + "}", e.getValue());
        return s;
    }

    private Juego() {}
}
