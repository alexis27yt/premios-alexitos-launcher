package com.premiosalexitos.lanzador;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Carpetas, ajustes guardados y bitácora del launcher. */
public final class Datos {
    public static final String VERSION = "1.2.1";
    /** Archivos de control (en la rama main del repositorio). */
    public static final String BASE = System.getProperty("premios.base", "https://raw.githubusercontent.com/alexis27yt/premios-alexitos-launcher/main/");
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");

    /** %APPDATA%\.premiosalexitos (Windows) o ~/.premiosalexitos */
    public static Path carpeta() {
        String a = System.getenv("APPDATA");
        Path base = WINDOWS && a != null ? Path.of(a) : Path.of(System.getProperty("user.home"));
        return base.resolve(".premiosalexitos");
    }

    public static Path juego() { return carpeta().resolve("juego"); }
    public static Path compartido() { return carpeta().resolve("compartido"); }   // librerías y assets de Minecraft

    // ------------------------------------------------------------------ ajustes
    public static final class Ajustes {
        public String usuario = "";
        public String clave = "";            // solo si marcó «recordarme»
        public boolean recordar = true;
        public int memoriaMb = 0;            // 0 = automático
        public boolean musica = true;
    }

    public static Ajustes ajustes() {
        try {
            Path f = carpeta().resolve("ajustes.json");
            if (Files.exists(f)) return GSON.fromJson(Files.readString(f), Ajustes.class);
        } catch (Exception ignored) {}
        return new Ajustes();
    }

    public static void guardar(Ajustes a) {
        try {
            Files.createDirectories(carpeta());
            Files.writeString(carpeta().resolve("ajustes.json"), GSON.toJson(a));
        } catch (IOException ignored) {}
    }

    /** Memoria para Minecraft: automático según la RAM de la compu (2–4 GB). */
    public static int memoria(Ajustes a) {
        if (a.memoriaMb > 0) return a.memoriaMb;
        long total = 0;
        try {
            var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            total = os.getTotalMemorySize() / (1024 * 1024);
        } catch (Throwable ignored) {}
        if (total <= 0) return 3072;
        if (total <= 6 * 1024) return 2048;
        if (total <= 10 * 1024) return 3072;
        return 4096;
    }

    // ------------------------------------------------------------------ bitácora
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static synchronized void log(String s) {
        String l = "[" + LocalDateTime.now().format(HORA) + "] " + s;
        System.out.println(l);
        try {
            Files.createDirectories(carpeta());
            Files.writeString(carpeta().resolve("launcher.log"), l + System.lineSeparator(), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }

    public static JsonObject json(String s) { return GSON.fromJson(s, JsonObject.class); }

    private Datos() {}
}
