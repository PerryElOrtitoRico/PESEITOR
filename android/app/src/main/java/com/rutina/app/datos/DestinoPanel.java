package com.rutina.app.datos;

/** Dónde se manda cada registro: el Panel por HTTP, o uno falso en las pruebas. */
public interface DestinoPanel {

    /** Manda el cuerpo JSON de un registro; true si el Panel lo aceptó (2xx). No lanza. */
    boolean publicar(String json);
}
