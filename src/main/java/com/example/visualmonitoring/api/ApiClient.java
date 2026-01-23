package com.example.visualmonitoring.api;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente HTTP simple para consumir la API de detección.
 * No usa librerías externas; hace un POST JSON a /detect con imagen en base64.
 */
public class ApiClient {
    // Cliente HTTP reutilizable para realizar peticiones
    private final HttpClient cliente;
    // URL base del servicio (ajustable desde la UI)
    private String urlBase = "http://127.0.0.1:5000"; // Ajustable

    /**
     * Constructor: configura el cliente HTTP con un timeout razonable.
     */
    public ApiClient() {
        this.cliente = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * Establece la URL base del servicio REST (p. ej. http://127.0.0.1:5104)
     */
    public void setBaseUrl(String urlBase) {
        this.urlBase = urlBase;
    }

    /** Resultado mínimo de detección (primera detección) */
    /**
     * Representa una detección del backend.
     */
    public static class Deteccion {
        public String etiqueta; // nombre de la clase detectada
        public double puntuacion; // confianza (0..1)
        public int x, y, w, h; // caja en coordenadas del origen
    }

    /**
     * Resultado retornado por la llamada `detectar`.
     */
    public static class ResultadoDetecciones {
        public boolean success;
        public List<Deteccion> detecciones = new ArrayList<>();
        public String cruda; // respuesta cruda del servidor (para depuración)
        public String error; // mensaje de error si ocurre
    }

    /**
     * Envía imagen en base64 a /detect con targetClass. threshold opcional (0..1)
     */
    /**
     * Envía la imagen (en base64) al endpoint /detect indicando la clase objetivo y
     * umbral.
     * Devuelve un objeto con las detecciones parseadas o información de error.
     */
    public ResultadoDetecciones detectar(String base64Image, String claseObjetivo, double threshold) {
        String json = "{\"image_base64\":\"" + escaparJson(base64Image) + "\",\"target_class\":\""
                + escaparJson(claseObjetivo) + "\",\"threshold\":" + threshold + "}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + "/detect"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        ResultadoDetecciones r = new ResultadoDetecciones();
        try {
            HttpResponse<String> resp = cliente.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            r.cruda = resp.body();
            // Debug: mostrar petición/respuesta para diagnóstico
            System.out.println("[ApiClient] POST " + req.uri());
            System.out.println("[ApiClient] Request JSON: " + json.substring(0, Math.min(200, json.length()))
                    + (json.length() > 200 ? "..." : ""));
            System.out.println("[ApiClient] Response status: " + resp.statusCode());
            System.out.println("[ApiClient] Response body: " + r.cruda);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                parsearDetecciones(r, resp.body());
                r.success = !r.detecciones.isEmpty();
            } else {
                r.success = false;
                r.error = "HTTP " + resp.statusCode() + ": " + resp.body();
            }
        } catch (IOException | InterruptedException e) {
            r.success = false;
            r.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return r;
    }

    /**
     * Parsea el JSON de respuesta buscando objetos con campos label/score/x/y/w/h.
     * Nota: este parser es simple y basado en regex para el mock; si prefieres usar
     * una biblioteca JSON, puedo cambiarlo.
     */
    private void parsearDetecciones(ResultadoDetecciones r, String body) {
        r.detecciones.clear();
        // Regex para capturar objetos detección con la estructura nueva:
        // class_name, score, y el objeto box anidado {x, y, width, height}
        // Nota: Asumimos un formato de JSON relativamente limpio como el de Flask
        
        // Buscamos patrones: "class_name": "...", "score": ..., "box": { "x": ..., "y": ..., "width": ..., "height": ... }
        // La regex busca los valores clave independientemente de un poco de ruido intermedio, pero asume el orden general dado por el servidor Python
        Pattern p = Pattern.compile(
            "\"class_name\"\\s*:\\s*\"([^\"]+)\".*?\"score\"\\s*:\\s*([0-9.]+).*?\"box\"\\s*:\\s*\\{\\s*\"x\"\\s*:\\s*([0-9]+).*?\"y\"\\s*:\\s*([0-9]+).*?\"width\"\\s*:\\s*([0-9]+).*?\"height\"\\s*:\\s*([0-9]+)",
            Pattern.DOTALL
        );
        
        Matcher m = p.matcher(body);
        while (m.find()) {
            Deteccion d = new Deteccion();
            d.etiqueta = m.group(1);
            try { d.puntuacion = Double.parseDouble(m.group(2)); } catch (Exception e) { d.puntuacion = 0; }
            try { d.x = Integer.parseInt(m.group(3)); } catch (Exception e) { d.x = 0; }
            try { d.y = Integer.parseInt(m.group(4)); } catch (Exception e) { d.y = 0; }
            try { d.w = Integer.parseInt(m.group(5)); } catch (Exception e) { d.w = 0; }
            try { d.h = Integer.parseInt(m.group(6)); } catch (Exception e) { d.h = 0; }
            r.detecciones.add(d);
        }
    }

    // Busca el primer grupo capturado por una regex (utilidad interna)
    private Optional<String> encontrarPrimerGrupo(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (m.find())
            return Optional.ofNullable(m.group(1));
        return Optional.empty();
    }

    // Escapa caracteres críticos para insertar texto en un JSON simple
    private String escaparJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
