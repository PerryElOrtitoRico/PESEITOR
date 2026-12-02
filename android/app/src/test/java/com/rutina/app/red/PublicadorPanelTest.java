package com.rutina.app.red;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PublicadorPanelTest {

    @Test
    void contenidoDeSacaElTextoDelBuzon() {
        assertEquals("{\"a\":1}", PublicadorPanel.contenidoDe(
                "{\"nombre\":\"peseitor-plan\",\"contenido\":\"{\\\"a\\\":1}\",\"actualizadoEn\":5,\"dispositivo\":\"pc\"}"));
    }

    @Test
    void contenidoDeDevuelveNullSiNoHay() {
        assertNull(PublicadorPanel.contenidoDe("{\"error\":\"no existe\"}"));
        assertNull(PublicadorPanel.contenidoDe("{\"contenido\":3}"));
        assertNull(PublicadorPanel.contenidoDe("no es json"));
    }
}
