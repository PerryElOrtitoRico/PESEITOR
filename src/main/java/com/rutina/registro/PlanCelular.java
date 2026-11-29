package com.rutina.registro;

import java.util.List;

/**
 * El plan que se exporta al celular (sección 5 de la especificación). Los nombres de los componentes son las claves del JSON.
 * {@code pliometria} es opcional: los planes viejos no la traen y quedan con la lista vacía. {@code perfilId},
 * {@code macro} y {@code meso} también (null en un plan viejo): son los datos con los que el celular arma la clave
 * del registro para el Panel.
 */
public record PlanCelular(String formato, int version, String perfil, long mesocicloId, String inicio,
                          int microciclos, int dias, List<SesionPlan> sesiones, List<PlanPlio> pliometria,
                          Long perfilId, Integer macro, Integer meso) {
    public static final String FORMATO = "rutineitor-plan";
    public static final int VERSION = 1;

    public PlanCelular {
        pliometria = pliometria == null ? List.of() : List.copyOf(pliometria);
    }

    /** Plan sin pliometría ni datos del Panel. */
    public PlanCelular(String formato, int version, String perfil, long mesocicloId, String inicio,
                       int microciclos, int dias, List<SesionPlan> sesiones) {
        this(formato, version, perfil, mesocicloId, inicio, microciclos, dias, sesiones, List.of());
    }

    /** Plan sin datos del Panel. */
    public PlanCelular(String formato, int version, String perfil, long mesocicloId, String inicio,
                       int microciclos, int dias, List<SesionPlan> sesiones, List<PlanPlio> pliometria) {
        this(formato, version, perfil, mesocicloId, inicio, microciclos, dias, sesiones, pliometria, null, null, null);
    }

    /** Si trae todo lo que hace falta para mandar sesiones al Panel (un plan viejo no lo trae). */
    public boolean tieneDatosDelPanel() {
        return perfilId != null && macro != null && meso != null;
    }

    /** Nunca null: Gson en Android arma el objeto sin pasar por el constructor, y un JSON viejo no trae el campo. */
    @Override
    public List<PlanPlio> pliometria() {
        return pliometria == null ? List.of() : pliometria;
    }
}
