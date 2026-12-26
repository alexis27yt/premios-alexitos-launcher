package com.premiosalexitos.lanzador;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** Descargas con verificación (sha1), reintentos y varias a la vez. */
public final class Red {
    public record Archivo(String url, Path destino, String sha1, long tam) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public static String texto(String url) throws IOException, InterruptedException {
        HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(25))
                .header("User-Agent", "PremiosAlexitosLauncher/" + Datos.VERSION).header("Cache-Control", "no-cache").build();
        HttpResponse<String> res = HTTP.send(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode() + " en " + url);
        return res.body();
    }

    public static String post(String url, String json) throws IOException, InterruptedException {
        HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .header("User-Agent", "PremiosAlexitosLauncher/" + Datos.VERSION)
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return HTTP.send(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
    }

    public static String sha1(Path f) throws IOException {
        try (InputStream in = Files.newInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] b = new byte[1 << 16];
            int n;
            while ((n = in.read(b)) > 0) md.update(b, 0, n);
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    /** ¿Ya está bien descargado? */
    public static boolean listo(Archivo a) {
        try {
            if (!Files.isRegularFile(a.destino())) return false;
            if (a.tam() > 0 && Files.size(a.destino()) != a.tam()) return false;
            return a.sha1() == null || a.sha1().isEmpty() || a.sha1().equalsIgnoreCase(sha1(a.destino()));
        } catch (IOException e) { return false; }
    }

    /** Baja uno (con 3 intentos). {@code avance} recibe bytes nuevos. */
    public static void bajar(Archivo a, Consumer<Long> avance) throws IOException, InterruptedException {
        IOException ultimo = null;
        for (int intento = 0; intento < 3; intento++) {
            Path tmp = a.destino().resolveSibling(a.destino().getFileName() + ".parte");
            try {
                Files.createDirectories(a.destino().getParent());
                HttpRequest r = HttpRequest.newBuilder(URI.create(a.url())).timeout(Duration.ofMinutes(10))
                        .header("User-Agent", "PremiosAlexitosLauncher/" + Datos.VERSION).build();
                HttpResponse<InputStream> res = HTTP.send(r, HttpResponse.BodyHandlers.ofInputStream());
                if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode() + " en " + a.url());
                try (InputStream in = res.body(); OutputStream out = Files.newOutputStream(tmp)) {
                    byte[] b = new byte[1 << 16];
                    int n;
                    while ((n = in.read(b)) > 0) { out.write(b, 0, n); if (avance != null) avance.accept((long) n); }
                }
                if (a.sha1() != null && !a.sha1().isEmpty() && !a.sha1().equalsIgnoreCase(sha1(tmp)))
                    throw new IOException("El archivo llegó dañado: " + a.destino().getFileName());
                Files.move(tmp, a.destino(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (IOException e) {
                ultimo = e;
                Files.deleteIfExists(tmp);
                Thread.sleep(1500L * (intento + 1));
            }
        }
        throw ultimo;
    }

    /** Baja todos los que falten, 8 a la vez. {@code progreso} recibe (bytes hechos, bytes totales). */
    public static void bajarTodos(List<Archivo> lista, java.util.function.BiConsumer<Long, Long> progreso) throws IOException, InterruptedException {
        List<Archivo> faltan = lista.stream().filter(a -> !listo(a)).toList();
        if (faltan.isEmpty()) return;
        long total = faltan.stream().mapToLong(a -> Math.max(a.tam(), 1)).sum();
        AtomicLong hecho = new AtomicLong();
        ExecutorService ex = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> fs = new java.util.ArrayList<>();
            for (Archivo a : faltan) fs.add(ex.submit(() -> { bajar(a, n -> progreso.accept(hecho.addAndGet(n), total)); return null; }));
            for (Future<?> f : fs) {
                try { f.get(); }
                catch (ExecutionException e) { throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause()); }
            }
        } finally { ex.shutdownNow(); }
    }

    private Red() {}
}
