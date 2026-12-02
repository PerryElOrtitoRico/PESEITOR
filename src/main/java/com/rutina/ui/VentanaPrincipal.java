package com.rutina.ui;

import com.francos.ui.App;
import com.francos.ui.BarraHerramientas;
import com.francos.ui.BarraLateral;
import com.francos.ui.EstadoVacio;
import com.francos.ui.Glifo;
import com.francos.ui.Paleta;
import com.francos.ui.TemaFrancOS;
import com.rutina.model.Mesociclo;
import com.rutina.model.Perfil;
import com.rutina.panel.TextosPanel;
import com.rutina.service.Progreso;
import com.rutina.service.datos.Database;
import com.rutina.service.datos.PerfilRepo;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import panel.cliente.ConexionPanel;
import panel.cliente.PanelCompartido;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Ventana con barra lateral (Macrociclo, Mesociclo, Progreso, Ejercicios, Plantillas) y barra de herramientas. */
public final class VentanaPrincipal extends JFrame {

    /** Una sección: su contenido, la acción principal (o null) y, si puede quedar sin datos, cuándo y qué mostrar. */
    private record Seccion(JPanel cartas, JButton accion, BooleanSupplier vacia) {
    }

    private final Contexto ctx;
    private final CardLayout cartas = new CardLayout();
    private final JPanel centro = new JPanel(cartas);
    private final BarraHerramientas barra = new BarraHerramientas("Macrociclo");
    private final BarraLateral lateral;
    private final Map<String, Seccion> secciones = new LinkedHashMap<>();
    private final PanelMesociclo panelMesociclo;
    private final Timer vigiaPanel;
    private boolean cerrarBaseAlSalir = true;

    private VentanaPrincipal(Contexto ctx) {
        super("PESEITOR — " + ctx.perfil.nombre());
        this.ctx = ctx;
        setIconImages(iconos());
        PanelMacrociclo macro = new PanelMacrociclo(ctx, this::abrirMesociclo);
        panelMesociclo = new PanelMesociclo(ctx);
        PanelPlantillas plantillas = new PanelPlantillas(ctx);
        BooleanSupplier sinMesociclos = () -> mesociclos(false);
        BooleanSupplier sinArmados = () -> mesociclos(true);
        agregar("Macrociclo", macro, boton("Nuevo mesociclo", macro::nuevoMesociclo), null, null);
        agregar("Mesociclo", panelMesociclo, boton("Exportar PDF", panelMesociclo::exportar), sinMesociclos,
                new EstadoVacio("Todavía no hay mesociclos",
                        "Un mesociclo son 3 a 6 semanas de entrenamiento con sus ejercicios, series y kilos. "
                                + "Se crea en el Macrociclo, eligiendo la semana en que empieza.",
                        "Crear el primero", macro::nuevoMesociclo));
        agregar("Progreso", new PanelProgreso(ctx), null, sinArmados,
                new EstadoVacio("Todavía no hay progreso para mostrar",
                        "Acá vas a ver la evolución del 1RM, el volumen y el tonelaje de cada mesociclo. "
                                + "Aparece cuando armes el primero.",
                        "Ir al Macrociclo", () -> lateral().elegir("Macrociclo")));
        agregar("Ejercicios", new PanelEjercicios(ctx), null, null, null);
        agregar("Plantillas", plantillas, boton("Guardar", plantillas::guardar), null, null);

        Color rojo = Paleta.vivo(App.PESEITOR, TemaFrancOS.oscuro());
        lateral = new BarraLateral().grupo("PESEITOR")
                .seccion("Macrociclo", Glifo.CALENDARIO, rojo)
                .seccion("Mesociclo", Glifo.PLAN, Color.decode("#FF6961"))
                .seccion("Progreso", Glifo.PROGRESO, Color.decode("#AF52DE"))
                .seccion("Ejercicios", Glifo.REGISTRO, Color.decode("#FF9F0A"))
                .seccion("Plantillas", Glifo.LIBRO, Color.decode("#8E8E93"));
        lateral.alElegir(this::mostrar);
        barra.setContexto("Perfil " + ctx.perfil.nombre());

        JPanel derecha = new JPanel(new BorderLayout());
        derecha.add(barra, BorderLayout.NORTH);
        derecha.add(centro, BorderLayout.CENTER);
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(lateral, BorderLayout.WEST);
        raiz.add(derecha, BorderLayout.CENTER);
        setContentPane(raiz);
        ctx.alCambiar(() -> mostrar(lateral.elegida()));
        mostrar("Macrociclo");

        JMenuBar menus = new JMenuBar();
        JMenu menu = new JMenu("Perfil");
        JMenuItem cambiar = new JMenuItem("Cambiar de perfil…");
        cambiar.addActionListener(e -> cambiarPerfil(ctx));
        menu.add(cambiar);
        menus.add(menu);
        JMenu menuPanel = new JMenu("Panel");
        JMenuItem conexion = new JMenuItem("Conexión con el panel…");
        conexion.addActionListener(e -> {
            DialogoPanel.mostrar(this, ctx);
            revisarPanel();
        });
        menuPanel.add(conexion);
        menus.add(menuPanel);
        setJMenuBar(menus);

        vigiaPanel = new Timer(15_000, e -> revisarPanel());
        vigiaPanel.setInitialDelay(0);
        vigiaPanel.start();

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                vigiaPanel.stop();
                if (!cerrarBaseAlSalir) return;
                try {
                    ctx.panel().close(); // primero: así el hilo de envío no sobrevive a un fallo al cerrar la base
                } catch (Exception ignored) {
                    // se está cerrando el programa
                }
                try {
                    ctx.db.close();
                } catch (Exception ignored) {
                    // se está cerrando el programa
                }
            }
        });
        setSize(1280, 820);
        setLocationRelativeTo(null);
    }

    private BarraLateral lateral() {
        return lateral;
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton b = TemaFrancOS.botonPrincipal(texto);
        b.addActionListener(e -> accion.run());
        return b;
    }

    private void agregar(String nombre, JComponent panel, JButton accion, BooleanSupplier vacia, EstadoVacio vacio) {
        JPanel tarjetas = new JPanel(new CardLayout());
        tarjetas.add(panel, "datos");
        if (vacio != null) tarjetas.add(vacio, "vacio");
        centro.add(tarjetas, nombre);
        secciones.put(nombre, new Seccion(tarjetas, accion, vacia));
    }

    /** Muestra la sección, con su estado vacío si no tiene datos, y pone su título y acción en la barra. */
    private void mostrar(String nombre) {
        Seccion s = secciones.get(nombre);
        if (s == null) return;
        boolean vacia = s.vacia() != null && s.vacia().getAsBoolean();
        ((CardLayout) s.cartas().getLayout()).show(s.cartas(), vacia ? "vacio" : "datos");
        cartas.show(centro, nombre);
        barra.setTitulo(nombre);
        barra.setExtra(vacia ? null : s.accion());
    }

    private boolean mesociclos(boolean soloArmados) {
        try {
            return ctx.mesociclos.listar(ctx.perfil.id()).stream().noneMatch(m -> !soloArmados || Progreso.armado(m));
        } catch (Exception e) {
            return false; // ante la duda se muestra la sección; su propio error aparece al cargarla
        }
    }

    /** Píldora ámbar si el Panel tiene envíos esperando; se consulta fuera del hilo de Swing (la cola lee disco). */
    private void revisarPanel() {
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                ConexionPanel c = ctx.panel().get();
                return c == null ? null : TextosPanel.avisoBarra(c.activo(), c.pendientes());
            }

            @Override
            protected void done() {
                try {
                    barra.setAviso(get());
                } catch (Exception ignored) {
                    barra.setAviso(null); // el panel es opcional
                }
            }
        }.execute();
    }

    private void abrirMesociclo(Mesociclo m) {
        panelMesociclo.mostrar(m.id());
        lateral.elegir("Mesociclo");
        mostrar("Mesociclo");
    }

    private void cambiarPerfil(Contexto ctx) {
        try {
            Perfil p = SelectorPerfil.elegir(new PerfilRepo(ctx.db), true);
            if (p == null || p.id() == ctx.perfil.id()) return;
            new VentanaPrincipal(new Contexto(ctx.db, p, ctx.panel())).setVisible(true);
            cerrarBaseAlSalir = false; // la base sigue abierta: la usa la ventana nueva
            dispose();
        } catch (Exception e) {
            Contexto.error(this, e);
        }
    }

    /** El ícono en varios tamaños (barra de tareas, alt+tab, título); si falta alguno, se omite. */
    static java.util.List<java.awt.Image> iconos() {
        java.util.List<java.awt.Image> res = new java.util.ArrayList<>();
        for (int s : new int[]{16, 32, 48, 64, 128, 256}) {
            java.net.URL url = VentanaPrincipal.class.getResource("/icono/rutineitor-" + s + ".png");
            if (url != null) res.add(new javax.swing.ImageIcon(url).getImage());
        }
        return res;
    }

    /** Abre la base, elige el perfil y muestra la ventana. */
    public static void iniciar() {
        try {
            Database db = Database.abrir(Database.rutaPorDefecto());
            if (db.seRestauro()) {
                JOptionPane.showMessageDialog(null, "El archivo de datos estaba dañado: se guardó una copia como "
                                + Database.rutaPorDefecto().getFileName() + ".bak-… y se empezó uno nuevo.",
                        "Aviso", JOptionPane.WARNING_MESSAGE);
            }
            Perfil p = SelectorPerfil.elegir(new PerfilRepo(db), false);
            if (p == null) {
                db.close();
                return;
            }
            PanelCompartido panel = new PanelCompartido(ConexionPanel.abrir(Database.rutaPorDefecto().getParent()));
            try {
                new VentanaPrincipal(new Contexto(db, p, panel)).setVisible(true);
            } catch (Exception e) {
                panel.close();
                throw e;
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "No se pudo abrir la base de datos en " + Database.rutaPorDefecto()
                    + ":\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
