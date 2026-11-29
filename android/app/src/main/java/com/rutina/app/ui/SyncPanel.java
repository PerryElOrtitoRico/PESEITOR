package com.rutina.app.ui;

import com.rutina.app.App;
import com.rutina.app.datos.SincronizacionPanel;
import com.rutina.app.red.PublicadorPanel;
import com.rutina.registro.PlanCelular;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manda al Panel las sesiones guardadas del plan activo, en un hilo de fondo. Sin conexión configurada o con un plan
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
                    new SincronizacionPanel(App.almacen(), new PublicadorPanel(url, token))
                            .publicarSesiones(plan, App.almacen().registro(plan.mesocicloId()), System.currentTimeMillis());
                }
            } catch (RuntimeException e) {
                // los errores de red no se muestran: se reintenta la próxima vez
            } finally {
                corriendo.set(false);
            }
        }).start();
    }
}
