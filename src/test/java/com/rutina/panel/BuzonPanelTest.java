package com.rutina.panel;

import static org.junit.jupiter.api.Assertions.*;

import com.rutina.registro.Buzon;
import com.rutina.registro.JsonRegistro;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;
import com.rutina.registro.SesionRegistro;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class BuzonPanelTest {

    private static final String PATRON_DEL_SERVIDOR = "^[a-z0-9-]{1,64}$";

    @Test
    void subeElPlanConSuNombre() {
        Map<String, String> subidos = new HashMap<>();
        var plan = new PlanCelular(PlanCelular.FORMATO, PlanCelular.VERSION, "yo", 12, "2026-03-01", 4, 3, List.of());
        assertTrue(BuzonPanel.subirPlan((n, c) -> subidos.put(n, c) == null, plan));
        assertEquals(plan, JsonRegistro.planDeJson(subidos.get(Buzon.PLAN)));
    }

    @Test
    void traeElRegistroDelMesocicloPedido() {
        var r = new RegistroCelular(RegistroCelular.FORMATO, RegistroCelular.VERSION, "yo", 12,
                List.of(new SesionRegistro(1, 1, "2026-05-01", 3, 3, List.of(), 60)));
        Map<String, String> buzon = Map.of(Buzon.registro(12), JsonRegistro.registroAJson(r));
        Optional<RegistroCelular> traido = BuzonPanel.traerRegistro(n -> Optional.ofNullable(buzon.get(n)), 12);
        assertEquals(12, traido.orElseThrow().mesocicloId());
        assertEquals(1, traido.get().sesiones().size());
        assertTrue(BuzonPanel.traerRegistro(n -> Optional.ofNullable(buzon.get(n)), 13).isEmpty());
    }

    @Test
    void unRegistroInvalidoLanza() {
        assertThrows(IllegalArgumentException.class, () -> BuzonPanel.traerRegistro(n -> Optional.of("{}"), 1));
    }

    @Test
    void losNombresCumplenElPatronDelServidor() {
        assertTrue(Buzon.PLAN.matches(PATRON_DEL_SERVIDOR));
        assertTrue(Buzon.registro(Long.MAX_VALUE).matches(PATRON_DEL_SERVIDOR));
    }
}
