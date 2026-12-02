package com.rutina.app.ui;

import com.rutina.app.App;
import com.rutina.app.datos.SincronizacionPanel;
import com.rutina.app.red.PublicadorPanel;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manda al Panel las sesiones guardadas del plan activo y deja el registro en el buzón, en un hilo de fondo. Sin conexión configurada o con un plan
 * viejo no hace nada. Si se pide mientras corre, repite al terminar (para no perder un guardado hecho en el medio).
 */
final class SyncPanel {

    private static final AtomicBoolean corriendo = new AtomicBoolean();
    private static final AtomicBoolean otraVez = new AtomicBoolean();

    private SyncPanel() {}

    static void lanzar() {
        String url = App.almacen().panelUrl();
        String token = App.almacen().panelToken();
        if (url == null || token == null || url.isEmpty() || token.isEmpty()) return;
        otraVez.set(true);
        if (!corriendo.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                while (otraVez.getAndSet(false)) {
                    Long id = App.almacen().activo();
                    PlanCelular plan = id == null ? null : App.almacen().plan(id);
                    if (plan == null) continue;
                    SincronizacionPanel sinc = new SincronizacionPanel(App.almacen(), new PublicadorPanel(url, token));
                    RegistroCelular registro = App.almacen().registro(plan.mesocicloId());
                    sinc.publicarSesiones(plan, registro, System.currentTimeMillis());
                    sinc.subirRegistro(plan, registro);
                }
            } catch (RuntimeException e) {
                // los errores de red no se muestran: se reintenta la próxima vez
            } finally {
                corriendo.set(false);
            }
        }).start();
    }
}
