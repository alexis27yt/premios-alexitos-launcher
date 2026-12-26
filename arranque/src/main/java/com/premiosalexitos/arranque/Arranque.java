package com.premiosalexitos.arranque;

import javax.swing.JOptionPane;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.zip.ZipFile;

/**
 * Arranque mínimo: si el launcher dejó una versión nueva (launcher-nuevo.jar) la pone en su lugar,
 * guarda la anterior como respaldo y abre launcher.jar. Nunca cambia, así el instalador no se vuelve a bajar.
 */
public final class Arranque {
    public static void main(String[] args) throws Exception {
        Path app = Path.of(Arranque.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        Path actual = app.resolve("launcher.jar"), nuevo = app.resolve("launcher-nuevo.jar"), viejo = app.resolve("launcher-anterior.jar");
        if (Files.exists(nuevo)) {
            if (valido(nuevo)) {
                // el launcher viejo tarda un momento en cerrarse y Windows no deja cambiar su archivo mientras: se insiste
                for (int i = 0; i < 60; i++) {
                    try {
                        if (Files.exists(actual)) Files.copy(actual, viejo, StandardCopyOption.REPLACE_EXISTING);
                        Files.move(nuevo, actual, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                        break;
                    } catch (java.io.IOException e) { Thread.sleep(250); }   // si nunca se puede, abre el que hay y se cambia la próxima vez
                }
            } else Files.deleteIfExists(nuevo);
        }
        if (!valido(actual) && valido(viejo)) Files.copy(viejo, actual, StandardCopyOption.REPLACE_EXISTING);
        if (!valido(actual)) {
            JOptionPane.showMessageDialog(null, "Falta el launcher. Vuelve a instalar Premios Alexitos 2026.", "Premios Alexitos", JOptionPane.ERROR_MESSAGE);
            return;
        }
        System.setProperty("premios.app", app.toString());
        URLClassLoader cl = new URLClassLoader(new URL[]{actual.toUri().toURL()}, Arranque.class.getClassLoader().getParent());
        Thread.currentThread().setContextClassLoader(cl);
        Method m = cl.loadClass("com.premiosalexitos.lanzador.Lanzador").getMethod("main", String[].class);
        m.invoke(null, (Object) args);
    }

    private static boolean valido(Path f) {
        if (!Files.isRegularFile(f)) return false;
        try (ZipFile z = new ZipFile(new File(f.toString()))) {
            return z.getEntry("com/premiosalexitos/lanzador/Lanzador.class") != null;
        } catch (Exception e) { return false; }
    }
}
