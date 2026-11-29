package com.rutina.panel;

import com.rutina.model.Aproximacion;
import com.rutina.model.Tipo;
import com.rutina.registro.*;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** La PC y el celular mandan lo mismo: misma clave, resumen y detalle. */
class SesionAPanelIgualASesionPanelTest {

    @Test
    void mismoRegistroDesdeLaPcYDesdeElCelular() {
        var fila = new FilaPlan("80-85", 80, 85, Collections.nCopies(3, new SerieReal(5, 85)));
        var ej = new EjercicioPlan("1-1", "Press banca", Tipo.values()[0], Aproximacion.values()[0], 100.0, List.of(fila));
        var plan = new PlanCelular(PlanCelular.FORMATO, PlanCelular.VERSION, "yo", 12, "2026-03-01", 4, 3,
                List.of(new SesionPlan(3, 1, List.of(ej))));
        var sesion = new SesionRegistro(3, 1, "2026-05-04", 3, 4,
                List.of(new EjercicioRegistro("1-1", 3, Map.of("80-85", "5.5.3"), null)), 60);
        var pc = SesionAPanel.convertir(new SesionAPanel.Datos(7, 12, 2026, 2, "celu"), plan, sesion, 1_700_000_000_000L).registro();
        var celu = SesionPanel.convertir(7, 2026, 2, "celu", plan, sesion, 1_700_000_000_000L);
        assertEquals(pc.fuente(), celu.fuente());
        assertEquals(pc.idEnFuente(), celu.idEnFuente());
        assertEquals(pc.resumen(), celu.resumen());
        assertEquals(pc.detalleJson(), celu.detalleJson());
        assertEquals(pc.esfuerzo(), celu.esfuerzo());
        assertEquals(pc.duracionMin(), celu.duracionMin());
    }
}
