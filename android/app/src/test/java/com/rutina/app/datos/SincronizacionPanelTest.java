package com.rutina.app.datos;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rutina.model.Aproximacion;
import com.rutina.model.Tipo;
import com.rutina.registro.EjercicioPlan;
import com.rutina.registro.EjercicioRegistro;
import com.rutina.registro.FilaPlan;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;
import com.rutina.registro.RegistroPanel;
import com.rutina.registro.SerieReal;
import com.rutina.registro.SesionPlan;
import com.rutina.registro.SesionRegistro;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SincronizacionPanelTest {

    @TempDir
    Path dir;

    /** Un destino falso: guarda lo que le mandan y contesta lo que se le diga. */
    private static final class Falso implements DestinoPanel {
        final List<String> recibidos = new ArrayList<>();
        boolean acepta = true;

        @Override
        public boolean publicar(String json) {
            recibidos.add(json);
            return acepta;
        }

        final Map<String, String> buzon = new java.util.HashMap<>();
        int subidas;

        @Override
        public boolean subirArchivo(String nombre, String contenido) {
            subidas++;
            if (acepta) buzon.put(nombre, contenido);
            return acepta;
        }

        @Override
        public String bajarArchivo(String nombre) {
            return buzon.get(nombre);
        }
    }

    private static PlanCelular plan(boolean conPanel) {
        var fila = new FilaPlan("80-85", 80, 85, Collections.nCopies(3, new SerieReal(5, 85)));
        var ej = new EjercicioPlan("1-1", "Press banca", Tipo.values()[0], Aproximacion.values()[0], 100.0, List.of(fila));
        var sesiones = List.of(new SesionPlan(1, 1, List.of(ej)), new SesionPlan(1, 2, List.of(ej)));
        return conPanel
                ? new PlanCelular(PlanCelular.FORMATO, PlanCelular.VERSION, "yo", 12, "2026-03-01", 4, 3, sesiones, List.of(), 7L, 2026, 2)
                : new PlanCelular(PlanCelular.FORMATO, PlanCelular.VERSION, "yo", 12, "2026-03-01", 4, 3, sesiones);
    }

    private static SesionRegistro sesion(int dia, Integer duracion, String texto) {
        var anotado = texto == null ? List.<EjercicioRegistro>of()
                : List.of(new EjercicioRegistro("1-1", 3, Map.of("80-85", texto), null));
        return new SesionRegistro(1, dia, "2026-05-0" + (3 + dia), 3, 4, anotado, duracion);
    }

    private static RegistroCelular registro(SesionRegistro... s) {
        return new RegistroCelular(RegistroCelular.FORMATO, RegistroCelular.VERSION, "yo", 12, List.of(s));
    }

    private SincronizacionPanel sinc(Falso f) {
        return new SincronizacionPanel(new Almacen(dir), f);
    }

    private static String id(String json) {
        return JsonParser.parseString(json).getAsJsonObject().get("idEnFuente").getAsString();
    }

    // ---- huella ----

    private static RegistroPanel panel(long actualizadoEn, String resumen) {
        return new RegistroPanel("esfuerzo", "rutineitor", "ses:7:12:1:1", "gimnasio", "2026-05-04", 60, resumen, "{}",
                4, null, null, "celu", actualizadoEn, false);
    }

    @Test
    void huellaEsSha256HexDelJsonConActualizadoEnCero() throws Exception {
        Gson gson = new GsonBuilder().disableHtmlEscaping().create();
        byte[] h = MessageDigest.getInstance("SHA-256").digest(gson.toJson(panel(0, "a · b")).getBytes(StandardCharsets.UTF_8));
        StringBuilder esperado = new StringBuilder();
        for (byte b : h) esperado.append(String.format("%02x", b));
        assertEquals(esperado.toString(), SincronizacionPanel.huella(panel(1_700_000_000_000L, "a · b")));
        assertEquals(64, esperado.length());
    }

    @Test
    void huellaIgnoraActualizadoEnPeroNoElResto() {
        assertEquals(SincronizacionPanel.huella(panel(1, "x")), SincronizacionPanel.huella(panel(999, "x")));
        assertNotEquals(SincronizacionPanel.huella(panel(1, "x")), SincronizacionPanel.huella(panel(1, "y")));
    }

    // ---- publicarSesiones ----

    @Test
    void mandaLoNuevoConLaClaveDelPanel() {
        var f = new Falso();
        int n = sinc(f).publicarSesiones(plan(true), registro(sesion(1, 60, null), sesion(2, 45, null)), 1_700_000_000_000L);
        assertEquals(2, n);
        assertEquals(List.of("ses:7:12:1:1", "ses:7:12:1:2"), List.of(id(f.recibidos.get(0)), id(f.recibidos.get(1))));
        JsonObject o = JsonParser.parseString(f.recibidos.get(0)).getAsJsonObject();
        assertEquals("rutineitor", o.get("fuente").getAsString());
        assertEquals("celu", o.get("dispositivo").getAsString());
        assertEquals(1_700_000_000_000L, o.get("actualizadoEn").getAsLong());
        assertEquals(2, new Almacen(dir).huellasPanel().size());
    }

    @Test
    void noReenviaLoIgualAunqueCambieLaHora() {
        var f = new Falso();
        var reg = registro(sesion(1, 60, null));
        sinc(f).publicarSesiones(plan(true), reg, 1_700_000_000_000L);
        int n = sinc(f).publicarSesiones(plan(true), reg, 1_700_000_999_000L);
        assertEquals(0, n);
        assertEquals(1, f.recibidos.size());
    }

    @Test
    void reenviaLoCorregido() {
        var f = new Falso();
        sinc(f).publicarSesiones(plan(true), registro(sesion(1, 60, null), sesion(2, 45, null)), 1_700_000_000_000L);
        int n = sinc(f).publicarSesiones(plan(true), registro(sesion(1, 60, "5.5"), sesion(2, 45, null)), 1_700_000_100_000L);
        assertEquals(1, n);
        assertEquals(3, f.recibidos.size());
        assertEquals("ses:7:12:1:1", id(f.recibidos.get(2)));
    }

    @Test
    void siFallaNoGuardaLaHuellaYReintenta() {
        var f = new Falso();
        f.acepta = false;
        var reg = registro(sesion(1, 60, null));
        assertEquals(0, sinc(f).publicarSesiones(plan(true), reg, 1_700_000_000_000L));
        assertTrue(new Almacen(dir).huellasPanel().isEmpty());
        f.acepta = true;
        assertEquals(1, sinc(f).publicarSesiones(plan(true), reg, 1_700_000_050_000L));
        assertEquals(2, f.recibidos.size());
    }

    @Test
    void siFallaNoSigueConLasDemas() {
        var f = new Falso();
        f.acepta = false;
        sinc(f).publicarSesiones(plan(true), registro(sesion(1, 60, null), sesion(2, 45, null)), 1_700_000_000_000L);
        assertEquals(1, f.recibidos.size());
    }

    @Test
    void planViejoNoMandaNada() {
        var f = new Falso();
        assertEquals(0, sinc(f).publicarSesiones(plan(false), registro(sesion(1, 60, null)), 1_700_000_000_000L));
        assertTrue(f.recibidos.isEmpty());
    }

    @Test
    void saltaLasSesionesQueNoSeConvierten() {
        var f = new Falso();
        int n = sinc(f).publicarSesiones(plan(true), registro(sesion(1, null, null), sesion(2, 45, null)), 1_700_000_000_000L);
        assertEquals(1, n);
        assertEquals("ses:7:12:1:2", id(f.recibidos.get(0)));
    }

    @Test
    void sinRegistroNoHaceNada() {
        var f = new Falso();
        assertEquals(0, sinc(f).publicarSesiones(plan(true), null, 1_700_000_000_000L));
        assertEquals(0, sinc(f).publicarSesiones(null, registro(sesion(1, 60, null)), 1_700_000_000_000L));
    }

    // ---- subirRegistro ----

    @Test
    void subeElRegistroConElNombreDelMesociclo() {
        var f = new Falso();
        var reg = registro(sesion(1, 60, "5.5"));
        assertTrue(sinc(f).subirRegistro(plan(true), reg));
        assertEquals(reg.sesiones(), com.rutina.registro.JsonRegistro.registroDeJson(f.buzon.get("peseitor-registro-12")).sesiones());
    }

    @Test
    void noResubeElRegistroSiNoCambio() {
        var f = new Falso();
        sinc(f).subirRegistro(plan(true), registro(sesion(1, 60, null)));
        assertFalse(sinc(f).subirRegistro(plan(true), registro(sesion(1, 60, null))));
        assertEquals(1, f.subidas);
    }

    @Test
    void resubeElRegistroSiCambio() {
        var f = new Falso();
        sinc(f).subirRegistro(plan(true), registro(sesion(1, 60, null)));
        assertTrue(sinc(f).subirRegistro(plan(true), registro(sesion(1, 60, "5.5"))));
        assertEquals(2, f.subidas);
    }

    @Test
    void siFallaLaSubidaReintentaLaProximaVez() {
        var f = new Falso();
        f.acepta = false;
        assertFalse(sinc(f).subirRegistro(plan(true), registro(sesion(1, 60, null))));
        f.acepta = true;
        assertTrue(sinc(f).subirRegistro(plan(true), registro(sesion(1, 60, null))));
        assertEquals(2, f.subidas);
    }

    @Test
    void planViejoORegistroVacioNoSubeElRegistro() {
        var f = new Falso();
        assertFalse(sinc(f).subirRegistro(plan(false), registro(sesion(1, 60, null))));
        assertFalse(sinc(f).subirRegistro(plan(true), registro()));
        assertEquals(0, f.subidas);
    }
}
