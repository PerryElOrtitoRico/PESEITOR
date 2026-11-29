package com.rutina.registro;

/**
 * Un registro para el Panel, con los mismos campos y orden que {@code panel.core.Registro}. Gson lo serializa tal
 * cual al cuerpo del POST {@code /api/registros}; los nulos se omiten.
 */
public record RegistroPanel(String tipo, String fuente, String idEnFuente, String area, String fecha,
                            Integer duracionMin, String resumen, String detalleJson, Integer esfuerzo,
                            String metrica, Double valor, String dispositivo, long actualizadoEn, boolean borrado) {
}
