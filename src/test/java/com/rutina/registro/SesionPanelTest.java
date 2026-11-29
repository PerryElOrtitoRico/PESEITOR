package com.rutina.registro;

import com.rutina.model.Aproximacion;
import com.rutina.model.Tipo;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SesionPanelTest {

    private static final long AHORA = 1_700_000_000_000L;

    private static PlanCelular plan() {
        var fila = new FilaPlan("80-85", 80, 85, Collections.nCopies(3, new SerieReal(5, 85)));
        var ej = new EjercicioPlan("1-1", "Press banca", Tipo.values()[0], Aproximacion.values()[0], 100.0, List.of(fila));
        return new PlanCelular(PlanCelular.FORMATO, PlanCelular.VERSION, "yo", 12, "2026-03-01", 4, 3,
                List.of(new SesionPlan(3, 1, List.of(ej))), List.of(), 7L, 2026, 2);
    }

    private static SesionRegistro sesion(Integer duracion, String fecha, EjercicioRegistro... ejs) {
        return new SesionRegistro(3, 1, fecha, 3, 4, List.of(ejs), duracion);
    }

    private static RegistroPanel convertir(PlanCelular p, SesionRegistro s) {
        return SesionPanel.convertir(p.perfilId(), p.macro(), p.meso(), "celu", p, s, AHORA);
    }

    @Test
    void clavesYCamposFijos() {
        RegistroPanel r = convertir(plan(), sesion(60, "2026-05-04"));
        assertEquals("esfuerzo", r.tipo());
        assertEquals("rutineitor", r.fuente());
        assertEquals("ses:7:12:3:1", r.idEnFuente());
        assertEquals("gimnasio", r.area());
        assertEquals("2026-05-04", r.fecha());
        assertEquals(60, r.duracionMin());
        assertEquals("Macro 2026 · Meso 2 · Micro 3 · Día 1", r.resumen());
        assertEquals(4, r.esfuerzo());
        assertEquals("celu", r.dispositivo());
        assertEquals(AHORA, r.actualizadoEn());
        assertFalse(r.borrado());
        assertTrue(r.detalleJson().contains("\"planificado\":\"3 × 5 @ 85 kg\""), r.detalleJson());
    }

    @Test
    void anotadoCambiaElDetalle() {
        var anotado = new EjercicioRegistro("1-1", 3, Map.of("80-85", "5.5"), null);
        RegistroPanel r = convertir(plan(), sesion(60, "2026-05-04", anotado));
        assertTrue(r.detalleJson().contains("\"aviso\":\"bajó series\""), r.detalleJson());
    }

    @Test
    void seOmiteSinDuracionFueraDelPlanOFechaInvalida() {
        assertNull(convertir(plan(), sesion(null, "2026-05-04")));
        assertNull(convertir(plan(), sesion(601, "2026-05-04")));
        assertNull(convertir(plan(), sesion(60, "2026-5-4")));
        assertNull(convertir(plan(), new SesionRegistro(9, 9, "2026-05-04", 3, 4, List.of(), 60)));
        assertEquals("sin duración", SesionPanel.convertirConMotivo(7, 2026, 2, "celu", plan(), sesion(null, "2026-05-04"), AHORA).omitida());
    }

    @Test
    void planViejoNoTraeDatosDelPanel() {
        PlanCelular p = plan();
        var viejo = new PlanCelular(p.formato(), p.version(), p.perfil(), p.mesocicloId(), p.inicio(), p.microciclos(),
                p.dias(), p.sesiones());
        assertFalse(viejo.tieneDatosDelPanel());
        assertTrue(p.tieneDatosDelPanel());
    }
}
