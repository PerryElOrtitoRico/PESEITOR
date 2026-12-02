package com.rutina.panel;

import com.rutina.registro.Buzon;
import com.rutina.registro.JsonRegistro;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;
import panel.cliente.ConexionPanel;

import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** Plan y registro por el buzón del Panel, en lugar de pasar archivos a mano. Hace red: no llamar desde Swing. */
public final class BuzonPanel {

    private BuzonPanel() {
    }

    /** Sube el plan como {@link Buzon#PLAN}; true si el Panel lo aceptó. */
    public static boolean subirPlan(ConexionPanel c, PlanCelular plan) {
        return subirPlan(c::subirArchivo, plan);
    }

    static boolean subirPlan(BiPredicate<String, String> subir, PlanCelular plan) {
        return subir.test(Buzon.PLAN, JsonRegistro.planAJson(plan));
    }

    /**
     * Registro del mesociclo que dejó el celular; vacío si no hay o no se pudo conectar.
     *
     * @throws IllegalArgumentException si lo que hay no es un registro válido
     */
    public static Optional<RegistroCelular> traerRegistro(ConexionPanel c, long mesocicloId) {
        return traerRegistro(c::bajarArchivo, mesocicloId);
    }

    static Optional<RegistroCelular> traerRegistro(Function<String, Optional<String>> bajar, long mesocicloId) {
        return bajar.apply(Buzon.registro(mesocicloId)).map(JsonRegistro::registroDeJson);
    }
}
