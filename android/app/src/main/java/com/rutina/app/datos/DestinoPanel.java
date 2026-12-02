package com.rutina.app.datos;

/** Dónde se manda cada registro: el Panel por HTTP, o uno falso en las pruebas. */
public interface DestinoPanel {

    /** Manda el cuerpo JSON de un registro; true si el Panel lo aceptó (2xx). No lanza. */
    boolean publicar(String json);

    /** Deja un archivo de texto en el buzón del Panel ({@code PUT /api/archivos/<nombre>}); true si salió bien. No lanza. */
    boolean subirArchivo(String nombre, String contenido);

    /** Contenido de un archivo del buzón; null si no existe o falla la red. No lanza. */
    String bajarArchivo(String nombre);
}
