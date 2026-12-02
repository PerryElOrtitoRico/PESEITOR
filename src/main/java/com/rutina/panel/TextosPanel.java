package com.rutina.panel;

import java.util.List;

/** Textos de la ventana de conexión que dependen de datos; nunca incluyen el token. */
public final class TextosPanel {

    private TextosPanel() {
    }

    /** Aviso tras mandar el historial de 1RM: distingue lo entregado de lo que quedó en cola. */
    public static String historialEnviado(int valores, int pendientes, List<String> advertencias) {
        StringBuilder sb = new StringBuilder(pendientes > 0
                ? "Se pusieron " + valores + " valores de 1RM en la cola; el panel no respondió, "
                  + "se mandarán cuando vuelva la conexión."
                : "Se mandaron " + valores + " valores de 1RM.");
        for (String a : advertencias) sb.append('\n').append(a);
        return sb.toString();
    }

    /** Píldora de la barra de herramientas: solo si hay conexión activa con envíos en cola; si no, null. */
    public static String avisoBarra(boolean activo, int pendientes) {
        if (!activo || pendientes <= 0) return null;
        return "Panel sin conexión · " + pendientes + (pendientes == 1 ? " envío esperando" : " envíos esperando");
    }
}
