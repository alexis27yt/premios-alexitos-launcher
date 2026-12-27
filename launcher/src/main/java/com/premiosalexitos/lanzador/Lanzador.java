package com.premiosalexitos.lanzador;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.*;
import java.util.ArrayList;
import java.util.List;

/** La ventana del launcher: negro y dorado, cuenta regresiva, noticias, usuario y JUGAR (sin claves). */
public final class Lanzador extends JFrame {
    static final Color ORO = new Color(226, 180, 58), ORO_CLARO = new Color(255, 226, 130), NEGRO = new Color(10, 9, 12),
            PANEL = new Color(14, 12, 16, 215), TEXTO = new Color(236, 232, 222), GRIS = new Color(150, 146, 140), ROJO = new Color(235, 90, 80);
    static final ZonedDateTime GALA = ZonedDateTime.of(2026, 12, 27, 16, 0, 0, 0, ZoneId.of("America/Mexico_City"));

    private final Datos.Ajustes aj = Datos.ajustes();
    private Font cinzel;
    private BufferedImage fondo, logo;
    private final JTextField usuario = new JTextField();
    private final Boton jugar = new Boton("JUGAR");
    private final JLabel estado = new JLabel(" ");
    private double avance = -1;
    private final List<String[]> noticias = new ArrayList<>();
    private Clip musica;
    private Point arrastre;
    private boolean ocupado;

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        Datos.log("Launcher " + Datos.VERSION + " · Java " + System.getProperty("java.version") + " · " + System.getProperty("os.name"));
        SwingUtilities.invokeLater(() -> new Lanzador().setVisible(true));
    }

    Lanzador() {
        super("Premios Alexitos 2026");
        setUndecorated(true);
        setSize(1100, 660);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setShape(new RoundRectangle2D.Double(0, 0, 1100, 660, 18, 18));
        try {
            cinzel = Font.createFont(Font.TRUETYPE_FONT, getClass().getResourceAsStream("/lanzador/cinzel.ttf"));
            fondo = ImageIO.read(getClass().getResource("/lanzador/fondo.jpg"));
            logo = ImageIO.read(getClass().getResource("/lanzador/logo.png"));
            setIconImage(logo);
        } catch (Exception e) { cinzel = new Font(Font.SERIF, Font.BOLD, 12); }
        Lienzo l = new Lienzo();
        l.setLayout(null);
        setContentPane(l);
        armar(l);
        cargarNoticias();
        if (aj.musica) musica(true);
        new Timer(1000, e -> repaint()).start();
    }

    // ------------------------------------------------------------------ controles
    private void armar(JPanel l) {
        // barra de título propia
        Boton min = new Boton("–"), cerrar = new Boton("✕"), sonido = new Boton(aj.musica ? "♪" : "♪̸");
        for (Boton b : new Boton[]{min, cerrar, sonido}) b.chico = true;
        cerrar.setBounds(1056, 10, 34, 28); min.setBounds(1018, 10, 34, 28); sonido.setBounds(980, 10, 34, 28);
        cerrar.addActionListener(e -> System.exit(0));
        min.addActionListener(e -> setState(Frame.ICONIFIED));
        sonido.addActionListener(e -> { aj.musica = !aj.musica; Datos.guardar(aj); musica(aj.musica); sonido.setText(aj.musica ? "♪" : "♪̸"); });
        l.add(cerrar); l.add(min); l.add(sonido);
        MouseAdapter mover = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { arrastre = e.getPoint(); }
            @Override public void mouseDragged(MouseEvent e) { if (arrastre != null && e.getY() < 60 || arrastre != null && arrastre.y < 60) { Point p = getLocation(); setLocation(p.x + e.getX() - arrastre.x, p.y + e.getY() - arrastre.y); } }
        };
        l.addMouseListener(mover); l.addMouseMotionListener(mover);

        // formulario (abajo)
        int y = 548;
        JLabel lu = etiqueta("TU USUARIO DE MINECRAFT"), lc = new JLabel("<html>Usa siempre el mismo y desde esta compu: queda apartado para ti.<br>Para que nadie se haga pasar por otro, el server guarda tu conexión.</html>");
        lc.setForeground(GRIS); lc.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        lu.setBounds(40, y - 22, 220, 18); lc.setBounds(40, y + 46, 420, 34);
        estilo(usuario);
        usuario.setBounds(40, y, 300, 42);
        usuario.setText(aj.usuario);
        Boton opciones = new Boton("Opciones");
        opciones.chico = true;
        opciones.setBounds(356, y + 7, 110, 28);
        opciones.addActionListener(e -> opciones());
        jugar.setBounds(830, y - 14, 230, 70);
        jugar.addActionListener(e -> jugar());
        estado.setForeground(TEXTO);
        estado.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        estado.setBounds(560, y + 4, 260, 40);
        for (JComponent c : new JComponent[]{lu, lc, usuario, opciones, jugar, estado}) l.add(c);
        // solo a quien le toca el modo súper ligero: se le confirma arriba de su usuario
        JLabel ligero = new JLabel("★ Modo súper ligero: ACTIVADO");
        ligero.setForeground(new Color(124, 252, 124)); ligero.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        ligero.setBounds(40, y - 54, 300, 20); ligero.setVisible(SuperLigero.es(aj.usuario)); l.add(ligero);
        usuario.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void ve() { ligero.setVisible(SuperLigero.es(usuario.getText())); }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { ve(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { ve(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { ve(); }
        });
        getRootPane().setDefaultButton(null);
        KeyAdapter enter = new KeyAdapter() { @Override public void keyPressed(KeyEvent e) { if (e.getKeyCode() == KeyEvent.VK_ENTER) jugar(); } };
        usuario.addKeyListener(enter);
    }

    private JLabel etiqueta(String s) {
        JLabel j = new JLabel(s);
        j.setForeground(ORO);
        j.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        return j;
    }

    private void estilo(JTextField f) {
        f.setBackground(new Color(20, 18, 22));
        f.setForeground(TEXTO);
        f.setCaretColor(ORO_CLARO);
        f.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
        f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(120, 96, 36), 1), new EmptyBorder(6, 12, 6, 12)));
    }

    // ------------------------------------------------------------------ noticias
    private void cargarNoticias() {
        new Thread(() -> {
            try {
                JsonArray a = Datos.GSON.fromJson(Red.texto(Datos.BASE + "noticias.json"), JsonObject.class).getAsJsonArray("noticias");
                synchronized (noticias) {
                    noticias.clear();
                    for (JsonElement e : a) {
                        JsonObject o = e.getAsJsonObject();
                        noticias.add(new String[]{o.get("titulo").getAsString(), o.get("texto").getAsString(), o.has("fecha") ? o.get("fecha").getAsString() : ""});
                    }
                }
            } catch (Exception e) {
                synchronized (noticias) { noticias.clear(); noticias.add(new String[]{"Sin conexión", "No se pudieron cargar las noticias. Revisa tu internet.", ""}); }
            }
            repaint();
        }, "noticias").start();
    }

    // ------------------------------------------------------------------ música
    private void musica(boolean si) {
        try {
            if (!si) { if (musica != null) musica.stop(); return; }
            if (musica == null) {
                AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(getClass().getResourceAsStream("/lanzador/musica.wav")));
                musica = AudioSystem.getClip();
                musica.open(in);
                FloatControl vol = (FloatControl) musica.getControl(FloatControl.Type.MASTER_GAIN);
                vol.setValue(-14f);
            }
            musica.loop(Clip.LOOP_CONTINUOUSLY);
        } catch (Exception e) { Datos.log("música: " + e); }
    }

    // ------------------------------------------------------------------ opciones
    private void opciones() {
        JPanel p = new JPanel(new GridLayout(0, 1, 6, 6));
        int[] valores = {0, 2048, 3072, 4096, 6144};
        String[] nombres = {"Automático (" + Datos.memoria(new Datos.Ajustes()) / 1024 + " GB)", "2 GB", "3 GB", "4 GB", "6 GB"};
        JComboBox<String> mem = new JComboBox<>(nombres);
        for (int i = 0; i < valores.length; i++) if (valores[i] == aj.memoriaMb) mem.setSelectedIndex(i);
        p.add(new JLabel("Memoria para Minecraft:"));
        p.add(mem);
        JButton carpeta = new JButton("Abrir la carpeta del juego"), reparar = new JButton("Reparar instalación (vuelve a revisar todo)");
        carpeta.addActionListener(e -> { try { Files.createDirectories(Datos.juego()); Desktop.getDesktop().open(Datos.juego().toFile()); } catch (Exception ignored) {} });
        reparar.addActionListener(e -> {
            try { Files.deleteIfExists(Datos.compartido().resolve("versions").resolve("fabric-" + Instalador.MC).resolve("perfil.json")); } catch (Exception ignored) {}
            estado.setText("Se revisará todo al darle JUGAR.");
        });
        p.add(carpeta); p.add(reparar);
        p.add(new JLabel("Launcher " + Datos.VERSION + " · Minecraft " + Instalador.MC + " + Fabric"));
        if (JOptionPane.showConfirmDialog(this, p, "Opciones", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            aj.memoriaMb = valores[mem.getSelectedIndex()];
            Datos.guardar(aj);
        }
    }

    // ------------------------------------------------------------------ JUGAR
    private void jugar() {
        if (ocupado) return;
        String u = usuario.getText().trim();
        ocupado = true;
        jugar.setEnabled(false);
        usuario.setEnabled(false);
        estado.setForeground(TEXTO);
        new Thread(() -> {
            try {
                avisar("Conectando con la gala…", 0.01);
                Acceso.Resultado r = Acceso.revisar(u);
                if (!r.ok()) { error(r.mensaje()); return; }
                aj.usuario = u; aj.clave = "";
                Datos.guardar(aj);
                Instalador.Perfil perfil = Instalador.instalar(this::avisar);
                Evento.Resultado ev = Evento.preparar(this::avisar, r.servidor(), r.puerto());
                if (ev.launcherNuevo() != null && actualizarLauncher(ev.launcherNuevo())) return;
                boolean ligero = SuperLigero.pon(u, Datos.juego());
                avisar(ligero ? "★ Modo súper ligero PUESTO. ¡Abriendo Minecraft!" : "¡Abriendo Minecraft! Bienvenido, " + u + ".", 1);
                Process pr = Juego.arrancar(perfil, u, Datos.memoria(aj), r.servidor(), r.puerto());
                long t0 = System.currentTimeMillis();
                SwingUtilities.invokeLater(() -> { if (musica != null) musica.stop(); setState(Frame.ICONIFIED); });
                Thread.sleep(8000);
                SwingUtilities.invokeLater(() -> setVisible(false));
                int codigo = pr.waitFor();
                SwingUtilities.invokeLater(() -> { setVisible(true); setState(Frame.NORMAL); toFront(); if (aj.musica) musica(true); });
                if (codigo != 0 && System.currentTimeMillis() - t0 < 60_000)
                    error("Minecraft se cerró al abrir (código " + codigo + "). Revisa minecraft.log en Opciones → Abrir la carpeta.");
                else listo("¡Gracias por venir! Puedes volver a entrar cuando quieras.");
            } catch (Exception e) {
                Datos.log("Error: " + e);
                for (StackTraceElement s : e.getStackTrace()) Datos.log("   " + s);
                error("Algo falló: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()) + ". Intenta otra vez.");
            }
        }, "jugar").start();
    }

    /** Si hay launcher nuevo: lo baja junto a este y se reinicia con el arranque. */
    private boolean actualizarLauncher(String dato) {
        String app = System.getProperty("premios.app");
        if (app == null) return false;   // en pruebas sin arranque
        try {
            String[] d = dato.split("\\|");
            avisar("Actualizando el launcher…", 0.97);
            Path nuevo = Path.of(app, "launcher-nuevo.jar");
            Red.bajar(new Red.Archivo(d[0], nuevo, d[1], Long.parseLong(d[2])), null);
            String java = Path.of(System.getProperty("java.home"), "bin", Datos.WINDOWS ? "javaw.exe" : "java").toString();
            List<String> cmd = new ArrayList<>(List.of(java));
            for (String k : new String[]{"premios.base", "user.home"}) if (System.getProperty(k) != null && (!k.equals("user.home") || System.getProperty("premios.base") != null)) cmd.add("-D" + k + "=" + System.getProperty(k));
            cmd.add("-jar"); cmd.add(Path.of(app, "arranque.jar").toString());
            SwingUtilities.invokeAndWait(() -> { if (musica != null) { musica.stop(); musica.close(); } setVisible(false); });   // que al otro no le estorbe este
            new ProcessBuilder(cmd).start();
            Runtime.getRuntime().halt(0);   // de golpe: así suelta launcher.jar antes de que el otro lo cambie
            return true;
        } catch (Exception e) { Datos.log("actualizar: " + e); return false; }
    }

    private void avisar(String s, double a) { SwingUtilities.invokeLater(() -> { estado.setText("<html>" + s + "</html>"); avance = a; repaint(); }); }

    private void error(String s) {
        SwingUtilities.invokeLater(() -> {
            estado.setForeground(ROJO);
            estado.setText("<html>" + s + "</html>");
            avance = -1; ocupado = false;
            jugar.setEnabled(true); usuario.setEnabled(true);
            repaint();
        });
    }

    private void listo(String s) {
        SwingUtilities.invokeLater(() -> {
            estado.setForeground(TEXTO); estado.setText("<html>" + s + "</html>");
            avance = -1; ocupado = false;
            jugar.setEnabled(true); usuario.setEnabled(true);
            repaint();
        });
    }

    // ------------------------------------------------------------------ dibujo
    private final class Lienzo extends JPanel {
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = getWidth(), h = getHeight();
            if (fondo != null) g.drawImage(fondo, 0, 0, w, h, null); else { g.setColor(NEGRO); g.fillRect(0, 0, w, h); }
            // velo oscuro: más fuerte a la izquierda y abajo
            g.setPaint(new GradientPaint(0, 0, new Color(6, 5, 8, 235), 620, 0, new Color(6, 5, 8, 120)));
            g.fillRect(0, 0, w, h);
            g.setPaint(new GradientPaint(0, h - 220, new Color(6, 5, 8, 0), 0, h - 110, new Color(6, 5, 8, 245)));
            g.fillRect(0, h - 220, w, 220);
            // marco dorado
            g.setColor(new Color(150, 118, 40));
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(1, 1, w - 3, h - 3, 18, 18);
            // logo y título
            if (logo != null) g.drawImage(logo, 36, 50, 130, 130, null);
            g.setFont(cinzel.deriveFont(Font.BOLD, 46f));
            sombra(g, "PREMIOS ALEXITOS", 182, 112, ORO);
            g.setFont(cinzel.deriveFont(Font.BOLD, 22f));
            sombra(g, "2026  ·  LA GALA", 186, 148, ORO_CLARO);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            g.setColor(GRIS);
            g.drawString("Domingo 27 de diciembre · 4:00 PM (hora de México)", 188, 174);
            cuenta(g);
            noticias(g, w);
            // línea y progreso
            g.setColor(new Color(120, 96, 36, 160));
            g.fillRect(40, h - 140, w - 80, 1);
            if (avance >= 0) {
                int bw = w - 80;
                g.setColor(new Color(40, 34, 24));
                g.fillRoundRect(40, h - 28, bw, 8, 8, 8);
                g.setPaint(new GradientPaint(40, 0, ORO, 40 + bw, 0, ORO_CLARO));
                g.fillRoundRect(40, h - 28, (int) (bw * Math.min(1, avance)), 8, 8, 8);
            }
        }

        private void cuenta(Graphics2D g) {
            Duration d = Duration.between(ZonedDateTime.now(), GALA);
            int x = 40, y = 250;
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            g.setColor(ORO);
            if (d.isNegative()) {
                boolean hoy = Duration.between(GALA, ZonedDateTime.now()).toHours() < 5;
                g.drawString(hoy ? "EN VIVO" : "GRACIAS POR VENIR", x, y);
                g.setFont(cinzel.deriveFont(Font.BOLD, 40f));
                sombra(g, hoy ? "¡La gala está en curso!" : "Nos vemos en 2027", x, y + 54, TEXTO);
                return;
            }
            g.drawString("FALTAN PARA LA GALA", x, y);
            long[] v = {d.toDays(), d.toHoursPart(), d.toMinutesPart(), d.toSecondsPart()};
            String[] n = {"DÍAS", "HORAS", "MIN", "SEG"};
            for (int i = 0; i < 4; i++) {
                int cx = x + i * 118;
                g.setColor(new Color(20, 17, 14, 200));
                g.fillRoundRect(cx, y + 14, 104, 84, 12, 12);
                g.setColor(new Color(150, 118, 40));
                g.drawRoundRect(cx, y + 14, 104, 84, 12, 12);
                g.setFont(cinzel.deriveFont(Font.BOLD, 40f));
                String s = String.format("%02d", v[i]);
                int sw = g.getFontMetrics().stringWidth(s);
                sombra(g, s, cx + (104 - sw) / 2, y + 66, ORO_CLARO);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                g.setColor(GRIS);
                int nw = g.getFontMetrics().stringWidth(n[i]);
                g.drawString(n[i], cx + (104 - nw) / 2, y + 88);
            }
        }

        private void noticias(Graphics2D g, int w) {
            int x = w - 380, y = 60, ancho = 340, alto = 360;
            g.setColor(PANEL);
            g.fillRoundRect(x, y, ancho, alto, 14, 14);
            g.setColor(new Color(150, 118, 40));
            g.drawRoundRect(x, y, ancho, alto, 14, 14);
            g.setFont(cinzel.deriveFont(Font.BOLD, 18f));
            g.setColor(ORO);
            g.drawString("NOTICIAS", x + 20, y + 34);
            int yy = y + 62;
            synchronized (noticias) {
                if (noticias.isEmpty()) { g.setColor(GRIS); g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13)); g.drawString("Cargando…", x + 20, yy); }
                for (String[] nt : noticias) {
                    if (yy > y + alto - 30) break;
                    g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
                    g.setColor(ORO_CLARO);
                    g.drawString(nt[0], x + 20, yy);
                    if (!nt[2].isEmpty()) { g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11)); g.setColor(GRIS); g.drawString(nt[2], x + ancho - 20 - g.getFontMetrics().stringWidth(nt[2]), yy); }
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
                    g.setColor(TEXTO);
                    yy = parrafo(g, nt[1], x + 20, yy + 20, ancho - 40, y + alto - 14) + 16;
                }
            }
        }

        private int parrafo(Graphics2D g, String s, int x, int y, int ancho, int tope) {
            FontMetrics fm = g.getFontMetrics();
            StringBuilder l = new StringBuilder();
            for (String p : s.split(" ")) {
                if (fm.stringWidth(l + p) > ancho && l.length() > 0) {
                    if (y > tope) return y;
                    g.drawString(l.toString().trim(), x, y); y += 18; l = new StringBuilder();
                }
                l.append(p).append(' ');
            }
            if (l.length() > 0 && y <= tope) { g.drawString(l.toString().trim(), x, y); y += 18; }
            return y;
        }

        private void sombra(Graphics2D g, String s, int x, int y, Color c) {
            g.setColor(new Color(0, 0, 0, 170));
            g.drawString(s, x + 2, y + 2);
            g.setColor(c);
            g.drawString(s, x, y);
        }
    }

    /** Botón dorado. */
    final class Boton extends JButton {
        boolean chico;
        Boton(String t) {
            super(t);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setForeground(NEGRO);
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            boolean sobre = getModel().isRollover(), apretado = getModel().isPressed();
            int w = getWidth(), h = getHeight();
            if (chico) {
                g.setColor(sobre ? new Color(60, 50, 30, 220) : new Color(30, 26, 20, 180));
                g.fillRoundRect(0, 0, w, h, 10, 10);
                g.setColor(new Color(150, 118, 40));
                g.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
                g.setColor(ORO_CLARO);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            } else {
                Color a = isEnabled() ? (sobre ? ORO_CLARO : ORO) : new Color(110, 96, 70), b = isEnabled() ? new Color(176, 128, 30) : new Color(80, 70, 52);
                g.setPaint(new GradientPaint(0, 0, a, 0, h, b));
                g.fillRoundRect(0, apretado ? 2 : 0, w, h - 2, 14, 14);
                g.setColor(new Color(255, 240, 190, 120));
                g.drawRoundRect(1, (apretado ? 2 : 0) + 1, w - 3, h - 5, 12, 12);
                g.setColor(NEGRO);
                g.setFont(cinzel.deriveFont(Font.BOLD, 30f));
            }
            FontMetrics fm = g.getFontMetrics();
            String t = getText();
            g.drawString(t, (w - fm.stringWidth(t)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent() + (apretado ? 1 : -1));
            g.dispose();
        }
    }
}
