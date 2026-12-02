package com.rutina.app.red;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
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
 * Cliente chico del Panel ({@code POST /api/registros} y el buzón {@code /api/archivos}). Timeouts de 10 s, sin seguir redirecciones, y el token nunca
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
            return pedir("POST", "/api/registros", json).estado / 100 == 2;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public boolean subirArchivo(String nombre, String contenido) {
        try {
            return pedir("PUT", "/api/archivos/" + URLEncoder.encode(nombre, "UTF-8"), contenido).estado / 100 == 2;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public String bajarArchivo(String nombre) {
        try {
            Respuesta r = pedir("GET", "/api/archivos/" + URLEncoder.encode(nombre, "UTF-8"), null);
            return r.estado == 200 ? contenidoDe(r.cuerpo) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** El campo {@code contenido} de la respuesta del buzón; null si no está o no es texto. */
    static String contenidoDe(String json) {
        try {
            JsonElement c = JsonParser.parseString(json).getAsJsonObject().get("contenido");
            return c != null && c.isJsonPrimitive() && c.getAsJsonPrimitive().isString() ? c.getAsString() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** GET {@code /api/dia/<fecha>}: lo que usa «Probar»; devuelve el código HTTP. */
    public int probar(String fecha) throws IOException {
        return pedir("GET", "/api/dia/" + URLEncoder.encode(fecha, "UTF-8"), null).estado;
    }

    private static final class Respuesta {
        final int estado;
        final String cuerpo;

        Respuesta(int estado, String cuerpo) {
            this.estado = estado;
            this.cuerpo = cuerpo;
        }
    }

    private Respuesta pedir(String metodo, String ruta, String cuerpo) throws IOException {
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
            return new Respuesta(estado, leer(estado >= 400 ? con.getErrorStream() : con.getInputStream()));
        } finally {
            con.disconnect();
        }
    }

    private static String leer(InputStream entrada) throws IOException {
        if (entrada == null) return "";
        try (InputStream i = entrada) {
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = i.read(buffer)) > 0) salida.write(buffer, 0, n);
            return salida.toString("UTF-8");
        }
    }
}
