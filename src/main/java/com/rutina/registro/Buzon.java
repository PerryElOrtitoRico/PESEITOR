package com.rutina.registro;

/** Nombres de los archivos en el buzón del Panel ({@code /api/archivos}), compartidos entre la PC y el celular. */
public final class Buzon {

    /** El último plan que subió la PC. */
    public static final String PLAN = "peseitor-plan";

    private Buzon() {
    }

    /** El registro que sube el celular para un mesociclo. */
    public static String registro(long mesocicloId) {
        return "peseitor-registro-" + mesocicloId;
    }
}
