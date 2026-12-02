package com.rutina;

import com.francos.ui.App;
import com.francos.ui.TemaFrancOS;
import com.rutina.ui.VentanaPrincipal;

import javax.swing.SwingUtilities;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        TemaFrancOS.instalar(App.PESEITOR);
        SwingUtilities.invokeLater(VentanaPrincipal::iniciar);
    }
}
