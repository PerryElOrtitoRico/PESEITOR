package com.rutina.panel;

import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroPanel;
import com.rutina.registro.SesionPanel;
import com.rutina.registro.SesionRegistro;
import panel.core.Registro;

import java.util.List;

/**
 * Adaptador de la PC: la conversión de una sesión anotada en el celular vive en {@link SesionPanel} (compartida con
 * la app) y acá solo se pasa a {@link Registro}. No lanza nunca.
 */
public final class SesionAPanel {

    private SesionAPanel() {
    }

    /** {@code mesocicloId} queda por compatibilidad: la clave usa el del plan. */
    public record Datos(long perfilId, long mesocicloId, int macro, int meso, String dispositivo) {
    }

    /** Exactamente uno de los dos es no nulo. */
    public record Resultado(Registro registro, String omitida) {
    }

    public static Resultado convertir(Datos datos, PlanCelular plan, SesionRegistro sesion, long ahoraMs) {
        try {
            var res = SesionPanel.convertirConMotivo(datos.perfilId(), datos.macro(), datos.meso(), datos.dispositivo(),
                    plan, sesion, ahoraMs);
            if (res.registro() == null) return new Resultado(null, res.omitida());
            Registro registro = aRegistro(res.registro());
            List<String> errores = registro.errores();
            if (!errores.isEmpty()) return new Resultado(null, String.join("; ", errores));
            return new Resultado(registro, null);
        } catch (RuntimeException e) {
            return new Resultado(null, "error inesperado");
        }
    }

    private static Registro aRegistro(RegistroPanel r) {
        return new Registro(r.tipo(), r.fuente(), r.idEnFuente(), r.area(), r.fecha(), r.duracionMin(), r.resumen(),
                r.detalleJson(), r.esfuerzo(), r.metrica(), r.valor(), r.dispositivo(), r.actualizadoEn(), r.borrado());
    }
}
