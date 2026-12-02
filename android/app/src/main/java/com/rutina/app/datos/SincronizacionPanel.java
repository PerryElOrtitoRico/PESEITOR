package com.rutina.app.datos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.rutina.registro.Buzon;
import com.rutina.registro.JsonRegistro;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;
import com.rutina.registro.RegistroPanel;
import com.rutina.registro.SesionPanel;
import com.rutina.registro.SesionRegistro;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;

/**
 * Manda al Panel cada sesión guardada que cambió desde el último envío. Corre en un hilo, nunca en el de la UI; lo que
 * falla se reintenta la próxima vez.
 */
public final class SincronizacionPanel {

    static final String DISPOSITIVO = "celu";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final Almacen almacen;
    private final DestinoPanel destino;

    public SincronizacionPanel(Almacen almacen, DestinoPanel destino) {
        this.almacen = almacen;
        this.destino = destino;
    }

    /** SHA-256 en hexadecimal minúscula del JSON del registro con {@code actualizadoEn} en 0. */
    static String huella(RegistroPanel r) {
        RegistroPanel base = new RegistroPanel(r.tipo(), r.fuente(), r.idEnFuente(), r.area(), r.fecha(), r.duracionMin(), r.resumen(), r.detalleJson(), r.esfuerzo(), r.metrica(), r.valor(), r.dispositivo(), 0L, r.borrado());
        return sha256(GSON.toJson(base));
    }

    private static String sha256(String json) {
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        byte[] bytes = md.digest(json.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    /**
     * Manda las sesiones del registro que cambiaron y devuelve cuántas mandó. Un plan sin datos del Panel (viejo) no
     * manda nada.
     */
    public int publicarSesiones(PlanCelular plan, RegistroCelular registro, long ahoraMs) {
        if (plan == null || registro == null || registro.sesiones() == null || !plan.tieneDatosDelPanel()) return 0;
        Map<String, String> huellas = almacen.huellasPanel();
        int mandadas = 0;
        for (SesionRegistro sesion : registro.sesiones()) {
            RegistroPanel r = SesionPanel.convertir(plan.perfilId(), plan.macro(), plan.meso(), DISPOSITIVO, plan, sesion, ahoraMs);
            if (r == null) continue;
            String h = huella(r);
            if (h.equals(huellas.get(r.idEnFuente()))) continue;
            if (!destino.publicar(GSON.toJson(r))) break;
            huellas.put(r.idEnFuente(), h);
            mandadas++;
        }
        if (mandadas > 0) { try { almacen.huellasPanel(huellas); } catch (IOException e) { /* se reintenta la próxima vez */ } }
        return mandadas;
    }

    /**
     * Deja el registro completo en el buzón del Panel para que la PC lo traiga, solo si cambió desde la última subida
     * que salió bien. Un plan sin datos del Panel (viejo) no sube nada. Devuelve true si lo subió.
     */
    public boolean subirRegistro(PlanCelular plan, RegistroCelular registro) {
        if (plan == null || registro == null || registro.sesiones() == null || registro.sesiones().isEmpty()
                || !plan.tieneDatosDelPanel()) return false;
        String nombre = Buzon.registro(registro.mesocicloId());
        String json = JsonRegistro.registroAJson(registro);
        String h = sha256(json);
        Map<String, String> huellas = almacen.huellasPanel();
        String clave = "buzon:" + nombre;
        if (h.equals(huellas.get(clave)) || !destino.subirArchivo(nombre, json)) return false;
        huellas.put(clave, h);
        try { almacen.huellasPanel(huellas); } catch (IOException e) { /* se vuelve a subir la próxima vez */ }
        return true;
    }
}
