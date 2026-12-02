package com.rutina.panel;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TextosPanelTest {

    @Test
    void historialEntregado() {
        assertEquals("Se mandaron 4 valores de 1RM.\naviso 1\naviso 2",
                TextosPanel.historialEnviado(4, 0, List.of("aviso 1", "aviso 2")));
    }

    @Test
    void historialQueSoloQuedoEnCola() {
        assertEquals("Se pusieron 4 valores de 1RM en la cola; el panel no respondió, "
                        + "se mandarán cuando vuelva la conexión.",
                TextosPanel.historialEnviado(4, 4, List.of()));
    }

    @Test
    void avisoDeLaBarraSoloConEnviosEsperando() {
        assertNull(TextosPanel.avisoBarra(false, 3));
        assertNull(TextosPanel.avisoBarra(true, 0));
        assertEquals("Panel sin conexión · 1 envío esperando", TextosPanel.avisoBarra(true, 1));
        assertEquals("Panel sin conexión · 2 envíos esperando", TextosPanel.avisoBarra(true, 2));
    }
}
