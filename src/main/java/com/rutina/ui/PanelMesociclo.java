package com.rutina.ui;

import com.francos.ui.Paleta;
import com.francos.ui.TemaFrancOS;

import com.rutina.panel.BuzonPanel;
import com.rutina.panel.EnvioRegistro;
import com.rutina.panel.NumeracionMeso;
import com.rutina.model.Aproximacion;
import com.rutina.model.Bloque;
import com.rutina.model.Ejercicio;
import com.rutina.model.Mesociclo;
import com.rutina.model.Tipo;
import com.rutina.model.Zona;
import com.rutina.pdf.ExportadorPdf;
import com.rutina.registro.AnalisisRegistro;
import com.rutina.registro.ArmadorPlan;
import com.rutina.registro.ComparacionTipo;
import com.rutina.registro.EscalaDescanso;
import com.rutina.registro.EscalaFinal;
import com.rutina.registro.JsonRegistro;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;
import com.rutina.registro.ResumenSesion;
import com.rutina.registro.SesionPlan;
import com.rutina.registro.SesionRegistro;
import com.rutina.registro.TextosRegistro;
import com.rutina.service.Armado;
import com.rutina.service.calculo.CalculadoraMesociclo;
import com.rutina.service.calculo.GeneradorSeries;
import com.rutina.service.calculo.ParametrosInvalidosException;
import com.rutina.service.calculo.Redondeo;
import com.rutina.service.calculo.ResultadoMesociclo;
import com.rutina.service.calculo.ResultadoMesociclo.ResultadoBloque;
import com.rutina.service.calculo.ResultadoMesociclo.SemanaBloque;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import panel.cliente.ConexionPanel;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.File;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Pestaña Mesociclo: grilla de días y ejercicios arriba; gráfico, registro y exportación. */
final class PanelMesociclo extends JPanel {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Contexto ctx;
    private final JComboBox<String> selector = new JComboBox<>();
    private final JComboBox<String> variante = new JComboBox<>();
    private final JComboBox<String> dias = new JComboBox<>(new String[]{"—", "3", "4", "5"});
    private final JPanel grilla = new JPanel();
    private final JPanel grafico = new JPanel(new BorderLayout());
    /** Planilla (lo planificado) contra Entrenado (lo anotado en el celular), una fila por sesión y tipo. */
    private final DefaultTableModel registro = new DefaultTableModel(
            new Object[]{"Micro", "Día", "Fecha", "Descanso", "Final", "Duración", "Esfuerzo", "Tipo", "Vol planilla",
                    "Vol entrenado", "IMR planilla", "IMR entrenado", "Notas"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JPanel pliometria = new JPanel();
    private final JTextArea calentamiento = new JTextArea(3, 30);
    private final JTextArea auxiliares = new JTextArea(3, 30);
    private final JLabel avisos = new JLabel(" ");

    private List<Mesociclo> lista = List.of();
    private Mesociclo actual;
    private Map<Long, Ejercicio> ejs = Map.of();
    private ResultadoMesociclo resultado;
    private boolean cargando;

    PanelMesociclo(Contexto ctx) {
        super(new BorderLayout());
        this.ctx = ctx;

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT));
        arriba.add(new JLabel("Mesociclo:"));
        arriba.add(selector);
        arriba.add(new JLabel("  Variante:"));
        arriba.add(variante);
        arriba.add(new JLabel("  Días por microciclo:"));
        arriba.add(dias);
        JButton rearmar = new JButton("Rearmar plan");
        rearmar.setToolTipText("Vuelve a calcular el plan con las tablas guardadas en Plantillas y los ejercicios actuales");
        rearmar.addActionListener(e -> rearmar());
        JButton recalcular = new JButton("Recalcular con 1RM actuales");
        recalcular.addActionListener(e -> recalcularRm());
        JButton alCelular = new JButton("Plan al celular");
        alCelular.setToolTipText("Sube el plan al Panel (o lo guarda en un .json) para cargarlo en la app del celular");
        alCelular.addActionListener(e -> planAlCelular());
        JButton importar = new JButton("Importar registro");
        importar.setToolTipText("Lee el registro exportado desde el celular y lo compara con la planilla");
        importar.addActionListener(e -> importarRegistro());
        JButton traer = new JButton("Traer del Panel");
        traer.setToolTipText("Baja del Panel el registro que subió el celular y lo importa");
        traer.addActionListener(e -> traerRegistro());
        // los botones en su propia fila: con la barra lateral no entran al lado de los selectores a 1280 px
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT));
        acciones.add(rearmar);
        acciones.add(alCelular);
        acciones.add(importar);
        acciones.add(traer);
        acciones.add(recalcular);
        JPanel filas = new JPanel(new GridLayout(2, 1));
        filas.add(arriba);
        filas.add(acciones);
        add(filas, BorderLayout.NORTH);

        selector.addActionListener(e -> {
            if (!cargando) elegir(selector.getSelectedIndex());
        });
        variante.addActionListener(e -> {
            if (!cargando) cambiarVariante();
        });
        dias.addActionListener(e -> {
            if (!cargando) cambiarDias();
        });

        JTabbedPane abajo = new JTabbedPane();
        abajo.addTab("Gráfico", grafico);
        JTable tablaRegistro = new JTable(registro);
        tablaRegistro.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tablaRegistro.getColumnModel().getColumn(3).setPreferredWidth(220);
        tablaRegistro.getColumnModel().getColumn(4).setPreferredWidth(110);
        tablaRegistro.getColumnModel().getColumn(2).setPreferredWidth(90);
        tablaRegistro.getColumnModel().getColumn(12).setPreferredWidth(420);
        abajo.addTab("Registro", new JScrollPane(tablaRegistro));
        pliometria.setLayout(new BoxLayout(pliometria, BoxLayout.Y_AXIS));
        JPanel envolturaPlio = new JPanel(new BorderLayout());
        envolturaPlio.add(pliometria, BorderLayout.NORTH);
        abajo.addTab("Pliometría", new JScrollPane(envolturaPlio));
        JPanel textos = new JPanel(new GridLayout(2, 1, 4, 4));
        textos.add(conTitulo(calentamiento, "Calentamiento"));
        textos.add(conTitulo(auxiliares, "Auxiliares"));
        abajo.addTab("Calentamiento y auxiliares", textos);
        FocusAdapter guardarTextos = new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                // solo si cambió, y no por pérdidas temporales de foco (otra ventana, un diálogo) ni al cerrar
                if (actual == null || e.isTemporary() || !isShowing()) return;
                if (calentamiento.getText().equals(actual.calentamiento()) && auxiliares.getText().equals(actual.auxiliares())) return;
                guardar(con(actual.bloques(), actual.aproximaciones()));
            }
        };
        calentamiento.addFocusListener(guardarTextos);
        auxiliares.addFocusListener(guardarTextos);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(grilla), abajo);
        split.setResizeWeight(0.6);
        add(split, BorderLayout.CENTER);
        avisos.setForeground(TemaFrancOS.color(Paleta.Estado.AVISO_TEXTO));
        add(avisos, BorderLayout.SOUTH);

        ctx.alCambiar(this::recargar);
        recargar();
    }

    private static JScrollPane conTitulo(JTextArea t, String titulo) {
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(BorderFactory.createTitledBorder(titulo));
        return sp;
    }

    /** Muestra un mesociclo por id (desde el Macrociclo). */
    void mostrar(long id) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).id() == id) {
                selector.setSelectedIndex(i);
                return;
            }
        }
    }

    private void recargar() {
        try {
            lista = ctx.mesociclos.listar(ctx.perfil.id());
            ejs = ctx.mapaEjercicios();
        } catch (Exception e) {
            Contexto.error(this, e);
            return;
        }
        long idActual = actual == null ? -1 : actual.id();
        cargando = true;
        selector.removeAllItems();
        int sel = lista.isEmpty() ? -1 : 0;
        for (int i = 0; i < lista.size(); i++) {
            Mesociclo m = lista.get(i);
            String nombre = com.rutina.service.NombreMeso.etiqueta(m);
            selector.addItem((nombre != null ? nombre + " · desde " : "Desde ") + m.inicio().format(FECHA) + " · " + m.microciclos() + " microciclos");
            if (m.id() == idActual) sel = i;
        }
        cargando = false;
        if (sel >= 0) selector.setSelectedIndex(sel);
        elegir(sel);
    }

    private void elegir(int i) {
        actual = i < 0 || i >= lista.size() ? null : lista.get(i);
        cargando = true;
        variante.removeAllItems();
        variante.addItem("—");
        if (actual != null) {
            for (char v : new char[]{'A', 'B', 'C'}) {
                if (ctx.metodologia().variantes().containsKey("" + actual.microciclos() + v)) variante.addItem(String.valueOf(v));
            }
            variante.setSelectedItem(actual.variante() == null ? "—" : String.valueOf(actual.variante()));
            dias.setSelectedItem(actual.dias() == null ? "—" : String.valueOf(actual.dias()));
            calentamiento.setText(actual.calentamiento());
            auxiliares.setText(actual.auxiliares());
        } else {
            calentamiento.setText("");
            auxiliares.setText("");
        }
        cargando = false;
        recalcular();
    }

    // ---- cálculo y dibujo ----------------------------------------------------------------------------------

    private void recalcular() {
        resultado = null;
        grafico.removeAll();
        if (actual == null) {
            avisos.setText(" Creá un mesociclo en la pestaña Macrociclo.");
        } else if (actual.variante() == null || actual.dias() == null) {
            avisos.setText(" Elegí la variante y los días por microciclo.");
        } else {
            try {
                resultado = CalculadoraMesociclo.calcular(ctx.metodologia(), actual, ejs);
                avisos.setText(resultado.avisos().isEmpty() ? " " : " ⚠ " + String.join("   ⚠ ", resultado.avisos()));
                grafico.add(Graficos.volumenIntensidad(resultado.planificado(), resultado.real(), "Micro "));
            } catch (ParametrosInvalidosException e) {
                avisos.setText(" ⚠ " + e.getMessage());
            }
        }
        grafico.revalidate();
        grafico.repaint();
        llenarRegistro();
        dibujarPliometria();
        dibujarGrilla();
    }

    /** Planilla vs entrenado del último registro importado; si el registro no cuadra con el plan, el motivo va a avisos. */
    private void llenarRegistro() {
        registro.setRowCount(0);
        if (actual == null || resultado == null) return;
        try {
            Optional<RegistroCelular> guardado = ctx.registros.cargar(actual.id());
            if (guardado.isEmpty()) return;
            var plan = ArmadorPlan.armar(ctx.perfil.nombre(), actual, resultado, ctx.metodologia());
            for (ResumenSesion s : AnalisisRegistro.analizar(plan, guardado.get())) {
                SesionRegistro anotada = guardado.get().sesiones().stream()
                        .filter(x -> x.microciclo() == s.microciclo() && x.dia() == s.dia()).findFirst().orElseThrow();
                SesionPlan planificada = plan.sesiones().stream()
                        .filter(x -> x.microciclo() == s.microciclo() && x.dia() == s.dia()).findFirst().orElseThrow();
                String duracion = TextosRegistro.duracion(anotada.duracionMin());
                String notas = TextosRegistro.notas(planificada, anotada);
                for (ComparacionTipo c : s.porTipo()) {
                    registro.addRow(new Object[]{s.microciclo(), s.dia(), s.fecha(),
                            s.descanso() == null ? "" : s.descanso() + " · " + EscalaDescanso.deValor(s.descanso()).texto(),
                            s.sensacionFinal() == null ? "" : s.sensacionFinal() + " · " + EscalaFinal.deValor(s.sensacionFinal()).texto(),
                            duracion, decimal(s.esfuerzoPromedio()), PanelEjercicios.titulo(c.tipo()), c.volumenPlan(), c.volumenReal(),
                            decimal(c.imrPlan()), decimal(c.imrReal()), notas});
                }
            }
        } catch (Exception e) {
            registro.setRowCount(0);
            avisos.setText(" ⚠ Registro: " + e.getMessage());
        }
    }

    /** Un decimal con coma; null = celda vacía. */
    private static String decimal(Double v) {
        return v == null ? "" : String.format("%.1f", v).replace('.', ',');
    }

    /** Planes de pliometría que caen en las fechas del mesociclo (se planifican en Macrociclo). */
    private void dibujarPliometria() {
        pliometria.removeAll();
        if (actual != null) {
            try {
                var planes = Armado.planesDelMesociclo(ctx.metodologia(), actual, ctx.planes.listar(ctx.perfil.id()),
                        ctx.ejercicios.listar(ctx.perfil.id()));
                if (planes.isEmpty()) {
                    pliometria.add(new JLabel("<html>No hay pliometría en las fechas de este mesociclo.<br>"
                            + "Los planes se crean, editan y borran en la pestaña <b>Macrociclo</b>.</html>"));
                }
                for (var pc : planes) pliometria.add(tablaPlio(pc));
            } catch (Exception e) {
                pliometria.add(new JLabel("No se pudo cargar la pliometría: " + e.getMessage()));
            }
        }
        pliometria.revalidate();
        pliometria.repaint();
    }

    private JPanel tablaPlio(com.rutina.pdf.PlanConDias pc) {
        int semanas = pc.semanas().size();
        Object[] cols = new Object[semanas + 2];
        cols[0] = "Día";
        cols[1] = "Ejercicio";
        for (int w = 1; w <= semanas; w++) {
            cols[w + 1] = "S" + w + (pc.semanasDentroDelMesociclo().contains(w) ? "" : " (fuera)");
        }
        DefaultTableModel m = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        int dias = pc.semanas().get(0).size();
        for (int d = 0; d < dias; d++) {
            List<String> ejercicios = pc.semanas().get(0).get(d).ejercicios();
            if (ejercicios.isEmpty()) {
                Object[] fila = new Object[semanas + 2];
                fila[0] = d + 1;
                fila[1] = "(sin ejercicios: cargalos en Ejercicios → Pliometría)";
                m.addRow(fila);
            }
            for (int k = 0; k < ejercicios.size(); k++) {
                Object[] fila = new Object[semanas + 2];
                fila[0] = k == 0 ? d + 1 : "";
                fila[1] = ejercicios.get(k);
                for (int w = 0; w < semanas; w++) {
                    fila[w + 2] = pc.semanas().get(w).get(d).series() + " x " + com.rutina.service.calculo.Pliometria.SALTOS_POR_SERIE;
                }
                m.addRow(fila);
            }
        }
        JTable t = new JTable(m);
        t.getColumnModel().getColumn(0).setMaxWidth(40);
        t.getColumnModel().getColumn(1).setPreferredWidth(260);
        t.setPreferredScrollableViewportSize(t.getPreferredSize());
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder("Nivel " + pc.plan().nivel() + " · desde "
                + pc.plan().inicio().format(FECHA)));
        p.add(t.getTableHeader(), BorderLayout.NORTH);
        p.add(t, BorderLayout.CENTER);
        return p;
    }

    private void dibujarGrilla() {
        grilla.removeAll();
        if (actual == null || actual.dias() == null) {
            grilla.revalidate();
            grilla.repaint();
            return;
        }
        int n = actual.dias();
        grilla.setLayout(new GridLayout(1, n, 6, 0));
        for (int d = 1; d <= n; d++) {
            JPanel col = new JPanel();
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            col.setBorder(BorderFactory.createTitledBorder("DÍA " + d));
            final int dia = d;
            actual.bloques().stream().filter(b -> b.dia() == dia)
                    .sorted((a, b) -> Integer.compare(a.posicion(), b.posicion()))
                    .forEach(b -> col.add(panelBloque(b)));
            JButton agregar = new JButton("+ Agregar ejercicio");
            agregar.addActionListener(e -> agregar(dia));
            col.add(agregar);
            col.add(Box.createVerticalGlue());
            JPanel envoltura = new JPanel(new BorderLayout());
            envoltura.add(col, BorderLayout.NORTH);
            grilla.add(envoltura);
        }
        grilla.revalidate();
        grilla.repaint();
    }

    private JPanel panelBloque(Bloque b) {
        Ejercicio e = ejs.get(b.ejercicioId());
        JPanel p = new JPanel(new BorderLayout());
        String nombre = e == null ? "(ejercicio borrado)" : e.nombre();
        boolean compleja = Armado.esCompleja(e, actual);
        String modo = e == null ? "" : e.tipo() == Tipo.FUERZA ? (compleja ? "fuerza compleja" : "fuerza básica")
                : PanelEjercicios.titulo(e.tipo()).toLowerCase();
        p.setBorder(BorderFactory.createTitledBorder("E" + b.posicion() + " · " + nombre + " (" + modo + ")"));

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        if (compleja) {
            JSpinner pct = new JSpinner(new SpinnerNumberModel(Math.round(b.pctBolsa() * 10) / 10.0, 0.0, 100.0, 5.0));
            pct.setPreferredSize(new Dimension(70, pct.getPreferredSize().height));
            // se guarda medio segundo después del último cambio (mantener apretada la flecha no guarda en cada paso)
            Timer espera = new Timer(500, ev -> cambiarPct(b.dia(), b.posicion(), (Double) pct.getValue()));
            espera.setRepeats(false);
            pct.addChangeListener(ev -> espera.restart());
            acciones.add(new JLabel("% de la bolsa:"));
            acciones.add(pct);
        }
        if (e != null && e.tipo() == Tipo.FUERZA) {
            JButton aprox = new JButton(compleja ? "Pasar a básica" : "Pasar a compleja");
            aprox.addActionListener(ev -> cambiarAproximacion(e, compleja ? Aproximacion.BASICA : Aproximacion.COMPLEJA));
            acciones.add(aprox);
        }
        JButton subir = new JButton("↑");
        subir.setToolTipText("Subir en el día");
        subir.addActionListener(ev -> mover(b, -1));
        JButton bajar = new JButton("↓");
        bajar.setToolTipText("Bajar en el día");
        bajar.addActionListener(ev -> mover(b, +1));
        acciones.add(subir);
        acciones.add(bajar);
        JButton quitar = new JButton("Quitar");
        quitar.addActionListener(ev -> quitar(b));
        acciones.add(quitar);
        p.add(acciones, BorderLayout.NORTH);

        ResultadoBloque rb = resultado == null ? null : resultado.bloques().stream()
                .filter(x -> x.bloque().equals(b)).findFirst().orElse(null);
        if (rb != null) p.add(tablaSeries(rb), BorderLayout.CENTER);
        return p;
    }

    private JTable tablaSeries(ResultadoBloque rb) {
        int semanas = rb.semanas().size();
        Object[] cols = new Object[semanas + 1];
        cols[0] = "Zona";
        for (int w = 1; w <= semanas; w++) cols[w] = "S" + w;
        DefaultTableModel m = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        Object[] vol = new Object[semanas + 1];
        vol[0] = "Volumen";
        for (int w = 0; w < semanas; w++) vol[w + 1] = rb.semanas().get(w).volumen();
        m.addRow(vol);
        Double rm = actual.rmUsados().getOrDefault(rb.ejercicio().id(), rb.ejercicio().rm());
        boolean plantilla = rb.semanas().stream().anyMatch(s -> s.celda() != null);
        if (plantilla) {
            Object[] fila = new Object[semanas + 1];
            fila[0] = "Series";
            for (int w = 0; w < semanas; w++) {
                SemanaBloque s = rb.semanas().get(w);
                fila[w + 1] = s.celda() == null ? "" : s.celda().texto();
            }
            m.addRow(fila);
        } else {
            for (Zona z : Zona.values()) {
                Object[] fila = new Object[semanas + 1];
                boolean alguna = false;
                for (int w = 0; w < semanas; w++) {
                    List<List<Integer>> l = rb.semanas().get(w).seriesPorZona().get(z);
                    String t = l == null || l.isEmpty() ? "" : GeneradorSeries.notacion(l.get(0));
                    alguna |= !t.isEmpty();
                    fila[w + 1] = t;
                }
                if (!alguna) continue;
                fila[0] = z.pct() + "%" + (rm == null ? "" : " · " + fmt(Redondeo.kg(rm, z.pct(), ctx.metodologia().incrementoKg())));
                m.addRow(fila);
            }
        }
        JTable t = new JTable(m);
        t.getColumnModel().getColumn(0).setPreferredWidth(110);
        t.setPreferredScrollableViewportSize(t.getPreferredSize());
        return t;
    }

    private static String fmt(double v) {
        return v % 1 == 0 ? String.valueOf((long) v) : String.valueOf(v).replace('.', ',');
    }

    // ---- cambios -------------------------------------------------------------------------------------------

    private Mesociclo con(List<Bloque> bloques, Map<Long, Aproximacion> aprox) {
        return new Mesociclo(actual.id(), actual.perfilId(), actual.inicio(), actual.microciclos(), actual.potencia(),
                actual.fuerza(), actual.variante(), actual.dias(), aprox, bloques, calentamiento.getText(),
                auxiliares.getText(), actual.rmUsados(), actual.objetivo(), actual.macroId());
    }

    private void guardar(Mesociclo m) {
        try {
            actual = ctx.mesociclos.guardar(m);
            // se redibuja después: si se hiciera acá, se destruiría el componente cuyo evento se está atendiendo
            SwingUtilities.invokeLater(ctx::cambio);
        } catch (Exception e) {
            Contexto.error(this, e);
        }
    }

    private void cambiarVariante() {
        if (actual == null) return;
        String v = (String) variante.getSelectedItem();
        Character c = v == null || v.equals("—") ? null : v.charAt(0);
        guardar(new Mesociclo(actual.id(), actual.perfilId(), actual.inicio(), actual.microciclos(), actual.potencia(),
                actual.fuerza(), c, actual.dias(), actual.aproximaciones(), actual.bloques(), actual.calentamiento(),
                actual.auxiliares(), actual.rmUsados(), actual.objetivo(), actual.macroId()));
    }

    private void cambiarDias() {
        if (actual == null) return;
        String v = (String) dias.getSelectedItem();
        Integer n = v == null || v.equals("—") ? null : Integer.parseInt(v);
        List<Bloque> bloques = actual.bloques();
        if (n != null) {
            List<Bloque> quedan = bloques.stream().filter(b -> b.dia() <= n).toList();
            if (quedan.size() < bloques.size() && JOptionPane.showConfirmDialog(this,
                    "Se van a quitar los ejercicios de los días que sobran. ¿Seguir?", "Días",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                elegir(selector.getSelectedIndex());
                return;
            }
            bloques = quedan;
        }
        Mesociclo m = new Mesociclo(actual.id(), actual.perfilId(), actual.inicio(), actual.microciclos(),
                actual.potencia(), actual.fuerza(), actual.variante(), n, actual.aproximaciones(), bloques,
                actual.calentamiento(), actual.auxiliares(), actual.rmUsados(), actual.objetivo(), actual.macroId());
        guardar(new Mesociclo(m.id(), m.perfilId(), m.inicio(), m.microciclos(), m.potencia(), m.fuerza(), m.variante(),
                m.dias(), m.aproximaciones(), Armado.pctIguales(m, ejs), m.calentamiento(), m.auxiliares(), m.rmUsados(), m.objetivo(), m.macroId()));
    }

    private void agregar(int dia) {
        Ejercicio e = DialogoElegirEjercicio.elegir(this, new ArrayList<>(ejs.values()));
        if (e == null) return;
        Map<Long, Aproximacion> aprox = new HashMap<>(actual.aproximaciones());
        if (e.tipo() == Tipo.FUERZA && !aprox.containsKey(e.id())) {
            Object[] opciones = {"Compleja (tabla cubana)", "Básica (plantilla)"};
            int r = JOptionPane.showOptionDialog(this, "¿Cómo se calcula " + e.nombre() + " en este mesociclo?\n"
                            + "(vale para todos los días donde aparezca)", "Aproximación", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
            if (r < 0) return;
            aprox.put(e.id(), r == 0 ? Aproximacion.COMPLEJA : Aproximacion.BASICA);
        }
        int pos = actual.bloques().stream().filter(b -> b.dia() == dia).mapToInt(Bloque::posicion).max().orElse(0) + 1;
        List<Bloque> bloques = new ArrayList<>(actual.bloques());
        bloques.add(new Bloque(dia, pos, e.id(), 100));
        Mesociclo m = con(bloques, aprox);
        guardar(con(Armado.pctIguales(m, ejs), aprox));
    }

    private void quitar(Bloque b) {
        List<Bloque> bloques = new ArrayList<>();
        for (Bloque x : actual.bloques()) {
            if (x.equals(b)) continue;
            int pos = x.dia() == b.dia() && x.posicion() > b.posicion() ? x.posicion() - 1 : x.posicion();
            bloques.add(new Bloque(x.dia(), pos, x.ejercicioId(), x.pctBolsa()));
        }
        Map<Long, Aproximacion> aprox = new LinkedHashMap<>(actual.aproximaciones());
        if (bloques.stream().noneMatch(x -> x.ejercicioId() == b.ejercicioId())) aprox.remove(b.ejercicioId());
        Mesociclo m = con(bloques, aprox);
        guardar(con(Armado.pctIguales(m, ejs), aprox));
    }

    private void cambiarPct(int dia, int posicion, double pct) {
        if (actual == null) return;
        List<Bloque> bloques = new ArrayList<>();
        for (Bloque x : actual.bloques()) {
            bloques.add(x.dia() == dia && x.posicion() == posicion ? new Bloque(dia, posicion, x.ejercicioId(), pct) : x);
        }
        guardar(con(bloques, actual.aproximaciones()));
    }

    private void mover(Bloque b, int delta) {
        guardar(con(Armado.mover(actual.bloques(), b.dia(), b.posicion(), delta), actual.aproximaciones()));
    }

    private void cambiarAproximacion(Ejercicio e, Aproximacion a) {
        Map<Long, Aproximacion> aprox = new HashMap<>(actual.aproximaciones());
        aprox.put(e.id(), a);
        Mesociclo m = con(actual.bloques(), aprox);
        guardar(con(Armado.pctIguales(m, ejs), aprox));
    }

    // ---- exportación ---------------------------------------------------------------------------------------

    /** Acción principal de la sección (va en la barra de herramientas). */
    void exportar() {
        if (resultado == null) {
            JOptionPane.showMessageDialog(this, "El mesociclo todavía no se puede calcular: " + avisos.getText().trim());
            return;
        }
        Map<Long, Double> rms = new HashMap<>(actual.rmUsados());
        if (rms.isEmpty()) {
            for (Bloque b : actual.bloques()) {
                Ejercicio e = ejs.get(b.ejercicioId());
                if (e != null && e.rm() != null) rms.put(e.id(), e.rm());
            }
        }
        JFileChooser fc = new JFileChooser();
        File documentos = new File(System.getProperty("user.home"), "Documentos");
        fc.setCurrentDirectory(documentos.isDirectory() ? documentos : new File(System.getProperty("user.home")));
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), nombreArchivo("", "pdf")));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destino = fc.getSelectedFile().toPath();
        if (!destino.toString().toLowerCase().endsWith(".pdf")) destino = Path.of(destino + ".pdf");
        try {
            Mesociclo m = new Mesociclo(actual.id(), actual.perfilId(), actual.inicio(), actual.microciclos(),
                    actual.potencia(), actual.fuerza(), actual.variante(), actual.dias(), actual.aproximaciones(),
                    actual.bloques(), calentamiento.getText(), auxiliares.getText(), Map.copyOf(rms), actual.objetivo(), actual.macroId());
            var planes = Armado.planesDelMesociclo(ctx.metodologia(), m, ctx.planes.listar(ctx.perfil.id()),
                    ctx.ejercicios.listar(ctx.perfil.id()));
            ExportadorPdf.exportar(destino, ctx.perfil.nombre(), m, resultado, planes, ctx.metodologia());
            guardar(m);
            if (Desktop.isDesktopSupported() && JOptionPane.showConfirmDialog(this, "PDF guardado en " + destino
                    + "\n¿Abrirlo?", "Exportado", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                Desktop.getDesktop().open(destino.toFile());
            }
        } catch (Exception e) {
            Contexto.error(this, e);
        }
    }

    /** Nombre estándar: AAAA-MM-DD_Macro_Objetivo_4s3d.ext (el plan lleva además el perfil adelante). */
    private String nombreArchivo(String prefijo, String extension) {
        String macro = "";
        try {
            macro = ctx.macros.listar(ctx.perfil.id()).stream()
                    .filter(x -> actual.macroId() != null && x.id() == actual.macroId())
                    .map(x -> x.objetivo().isBlank() ? x.nombre() : x.objetivo()).findFirst().orElse("");
        } catch (Exception ignorada) {
            // sin macro en el nombre; el archivo se puede renombrar en el diálogo
        }
        return com.rutina.service.NombreMeso.archivo(prefijo, actual, macro, extension);
    }

    /** Carpeta donde arrancan los diálogos de archivos: ~/Documentos si existe, si no la carpeta personal. */
    private static File carpetaInicial() {
        File documentos = new File(System.getProperty("user.home"), "Documentos");
        return documentos.isDirectory() ? documentos : new File(System.getProperty("user.home"));
    }

    private void planAlCelular() {
        if (resultado == null) {
            JOptionPane.showMessageDialog(this, "El mesociclo todavía no se puede calcular");
            return;
        }
        PlanCelular plan;
        try {
            var plio = Armado.planesDelMesociclo(ctx.metodologia(), actual, ctx.planes.listar(ctx.perfil.id()),
                    ctx.ejercicios.listar(ctx.perfil.id()));
            plan = ArmadorPlan.armar(ctx.perfil.nombre(), actual, resultado, ctx.metodologia(), plio,
                    ctx.mesociclos.listar(ctx.perfil.id()));
        } catch (Exception e) {
            Contexto.error(this, e);
            return;
        }
        ConexionPanel conexion = conexionBuzon();
        if (conexion == null) {
            guardarPlanEnArchivo(plan);
            return;
        }
        enFondo(() -> BuzonPanel.subirPlan(conexion, plan), ok -> {
            if (ok) {
                JOptionPane.showMessageDialog(this, "Plan subido al Panel.\nEn el celular: Planes → Traer del Panel.");
            } else if (JOptionPane.showConfirmDialog(this, "No se pudo subir al Panel. ¿Guardarlo como archivo?",
                    "Plan al celular", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                guardarPlanEnArchivo(plan);
            }
        });
    }

    private void guardarPlanEnArchivo(PlanCelular plan) {
        JFileChooser fc = new JFileChooser();
        fc.setCurrentDirectory(carpetaInicial());
        String perfil = ctx.perfil.nombre().replaceAll("[\\\\/:*?\"<>|]", "_");
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), nombreArchivo(perfil, "json")));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destino = fc.getSelectedFile().toPath();
        if (!destino.toString().toLowerCase().endsWith(".json")) destino = Path.of(destino + ".json");
        try {
            JsonRegistro.escribirPlan(destino, plan);
            JOptionPane.showMessageDialog(this, "Plan guardado en " + destino
                    + "\nPasalo al celular y cargalo en la app (Planes → Cargar archivo).");
        } catch (Exception e) {
            Contexto.error(this, e);
        }
    }

    /** La conexión si este perfil puede usar el buzón del Panel (el primero, con la conexión activa); si no, null. */
    private ConexionPanel conexionBuzon() {
        ConexionPanel c = ctx.panel().get();
        return ctx.esPerfilDelPanel() && c != null && c.activo() ? c : null;
    }

    /** Corre {@code tarea} fuera del hilo de Swing (hace red) y pasa el resultado a {@code despues}, ya en Swing. */
    private <T> void enFondo(Supplier<T> tarea, Consumer<T> despues) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return tarea.get();
            }

            @Override
            protected void done() {
                try {
                    despues.accept(get());
                } catch (ExecutionException e) {
                    Contexto.error(PanelMesociclo.this, e.getCause() instanceof Exception x ? x : e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void traerRegistro() {
        if (actual == null) {
            JOptionPane.showMessageDialog(this, "Elegí primero el mesociclo del registro.");
            return;
        }
        ConexionPanel conexion = conexionBuzon();
        if (conexion == null) {
            JOptionPane.showMessageDialog(this, "Traer del Panel funciona con el primer perfil y la conexión activa (menú Panel).");
            return;
        }
        long id = actual.id();
        enFondo(() -> BuzonPanel.traerRegistro(conexion, id), r -> {
            if (r.isPresent()) importar(r.get());
            else JOptionPane.showMessageDialog(this, "No hay registro de este mesociclo en el Panel, o no se pudo conectar.");
        });
    }

    private void importarRegistro() {
        if (actual == null) {
            JOptionPane.showMessageDialog(this, "Elegí primero el mesociclo del registro.");
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setCurrentDirectory(carpetaInicial());
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            importar(JsonRegistro.leerRegistro(fc.getSelectedFile().toPath()));
        } catch (Exception e) {
            Contexto.error(this, e);
        }
    }

    /** Guarda el registro del mesociclo elegido (preguntando si pierde sesiones) y lo manda al Panel. */
    private void importar(RegistroCelular r) {
        if (actual == null) return;
        try {
            if (r.mesocicloId() != actual.id()) {
                JOptionPane.showMessageDialog(this, "El registro es de otro mesociclo (id " + r.mesocicloId()
                                + "; el elegido es el " + actual.id() + "). No se guardó.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            int faltan = ctx.registros.cargar(actual.id()).map(g -> g.sesionesQueFaltanEn(r)).orElse(0);
            if (faltan > 0 && JOptionPane.showConfirmDialog(this, "El registro guardado tiene " + faltan
                            + (faltan == 1 ? " sesión que este registro no tiene" : " sesiones que este registro no tiene")
                            + ". Si lo importás, se pierden.\n¿Reemplazar igual?", "Reemplazar registro",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
            ctx.registros.guardar(r);
            // se redibuja después, como en guardar(): no se destruyen componentes en medio de su evento
            SwingUtilities.invokeLater(this::recalcular);
            enviarAlPanel(r);
        } catch (Exception e) {
            Contexto.error(this, e);
        }
    }

    /** Manda las sesiones importadas al panel. El registro ya está guardado: cualquier fallo se ignora. */
    private void enviarAlPanel(RegistroCelular r) {
        try {
            ConexionPanel conexion = ctx.panel().get();
            if (!ctx.esPerfilDelPanel() || conexion == null || !conexion.activo()) return;
            if (resultado == null) {
                JOptionPane.showMessageDialog(this, "No se pudo armar el plan: no se mandó nada al panel.");
                return;
            }
            var plan = ArmadorPlan.armar(ctx.perfil.nombre(), actual, resultado, ctx.metodologia());
            int[] numeracion = NumeracionMeso.de(ctx.mesociclos.listar(ctx.perfil.id()), actual);
            var resumen = EnvioRegistro.enviar(conexion, ctx.perfil.id(), plan, r,
                    numeracion[0], numeracion[1], System.currentTimeMillis());
            String mensaje = EnvioRegistro.mensaje(resumen);
            if (mensaje != null) JOptionPane.showMessageDialog(this, mensaje);
        } catch (Exception ignorada) {
            // la importación ya salió bien
        }
    }

    /** Relee de la base las tablas del método y los ejercicios, y vuelve a calcular todas las pestañas. */
    private void rearmar() {
        try {
            ctx.recargarMetodologia();
        } catch (Exception e) {
            Contexto.error(this, e);
            return;
        }
        ctx.cambio();
    }

    private void recalcularRm() {
        if (actual == null) return;
        guardar(new Mesociclo(actual.id(), actual.perfilId(), actual.inicio(), actual.microciclos(), actual.potencia(),
                actual.fuerza(), actual.variante(), actual.dias(), actual.aproximaciones(), actual.bloques(),
                calentamiento.getText(), auxiliares.getText(), Map.of(), actual.objetivo(), actual.macroId()));
        JOptionPane.showMessageDialog(this, "Listo: los kg se calculan con los 1RM actuales de cada ejercicio.");
    }
}
