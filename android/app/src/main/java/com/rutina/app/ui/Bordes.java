package com.rutina.app.ui;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/** Pantalla de borde a borde: la app dibuja detrás de las barras del sistema y corre su contenido con los insets. */
final class Bordes {

    private Bordes() {
    }

    /**
     * Aplica los insets a la vista raíz de la actividad. Con {@code barraAbajo} la barra de navegación de la app se
     * encarga del inset de abajo (la pinta con su color hasta el borde); sin ella, la raíz deja ese espacio libre.
     */
    static void aplicar(Activity actividad, boolean barraAbajo) {
        WindowCompat.setDecorFitsSystemWindows(actividad.getWindow(), false);
        View raiz = actividad.findViewById(com.rutina.app.R.id.raiz);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int teclado = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int abajo = barraAbajo ? teclado : Math.max(barras.bottom, teclado);
            v.setPadding(barras.left, barras.top, barras.right, abajo);
            // Con el teclado abierto la barra de abajo queda tapada: no le pasamos el inset para que no sume espacio.
            return barraAbajo && teclado == 0 ? insets : WindowInsetsCompat.CONSUMED;
        });
    }
}
