package com.rutina.app.red;

import com.rutina.app.datos.DestinoPanel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Cliente chico del Panel ({@code POST /api/registros}). Timeouts de 10 s, sin seguir redirecciones, y el token nunca
 * se registra ni se muestra. Llamar fuera del hilo de la UI.
 */
public final class PublicadorPanel implements DestinoPanel {

    private static final int TIMEOUT_MS = 10_000;

    private final String url;
    private final String token;

    /** @param url la dirección del Panel, por ejemplo {@code http://server-franco:8080} (con o sin barra final) */
    public PublicadorPanel(String url, String token) {
        this.url = url.strip().replaceAll("/+$", "");
        this.token = token.strip();
    }

    @Override
    public boolean publicar(String json) {
        try {
            return pedir("POST", "/api/registros", json) / 100 == 2;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** GET {@code /api/dia/<fecha>}: lo que usa «Probar»; devuelve el código HTTP. */
    public int probar(String fecha) throws IOException {
        return pedir("GET", "/api/dia/" + URLEncoder.encode(fecha, "UTF-8"), null);
    }

    private int pedir(String metodo, String ruta, String cuerpo) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url + ruta).openConnection();
        try {
            con.setRequestMethod(metodo);
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(TIMEOUT_MS);
            con.setInstanceFollowRedirects(false);
            try {
                con.setRequestProperty("Authorization", "Bearer " + token);
            } catch (IllegalArgumentException e) {
                throw new IOException("El token tiene caracteres que no se pueden mandar.");
            }
            con.setRequestProperty("Accept", "application/json");
            if (cuerpo != null) {
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream salida = con.getOutputStream()) {
                    salida.write(cuerpo.getBytes(StandardCharsets.UTF_8));
                }
            }
            int estado = con.getResponseCode();
            vaciar(estado >= 400 ? con.getErrorStream() : con.getInputStream());
            return estado;
        } finally {
            con.disconnect();
        }
    }

    private static void vaciar(InputStream entrada) throws IOException {
        if (entrada == null) return;
        try (InputStream i = entrada) {
            byte[] buffer = new byte[8192];
            while (i.read(buffer) > 0) { /* no hace falta la respuesta */ }
        }
    }
}
