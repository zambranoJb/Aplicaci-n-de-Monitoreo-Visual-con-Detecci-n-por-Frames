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
    private final HttpClient client;
    private String baseUrl = "http://127.0.0.1:5000"; // Ajustable

    public ApiClient() {
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** Resultado mínimo de detección (primera detección) */
    public static class Detection {
        public String label;
        public double score;
        public int x, y, w, h;
    }

    public static class DetectionResult {
        public boolean success;
        public List<Detection> detections = new ArrayList<>();
        public String raw; // respuesta cruda por depuración
        public String error;
    }

    /**
     * Envía imagen en base64 a /detect con targetClass. threshold opcional (0..1)
     */
    public DetectionResult detect(String base64Image, String targetClass, double threshold) {
        String json = "{\"image_base64\":\"" + escapeJson(base64Image) + "\",\"target_class\":\""
                + escapeJson(targetClass) + "\",\"threshold\":" + threshold + "}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/detect"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        DetectionResult r = new DetectionResult();
        try {
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            r.raw = resp.body();
            // Debug: mostrar petición/respuesta para diagnóstico
            System.out.println("[ApiClient] POST " + req.uri());
            System.out.println("[ApiClient] Request JSON: " + json.substring(0, Math.min(200, json.length()))
                    + (json.length() > 200 ? "..." : ""));
            System.out.println("[ApiClient] Response status: " + resp.statusCode());
            System.out.println("[ApiClient] Response body: " + r.raw);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                parseDetections(r, resp.body());
                r.success = !r.detections.isEmpty();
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

    private void parseDetections(DetectionResult r, String body) {
        r.detections.clear();
        // Buscar objetos {"label":...,"score":...,"x":...,"y":...,"w":...,"h":...}
        Pattern p = Pattern.compile(
                "\\{\\s*\\\"label\\\"\\s*:\\s*\\\"([^\\\"]+)\\\".*?\\\"score\\\"\\s*:\\s*([0-9.]+).*?\\\"x\\\"\\s*:\\s*([0-9]+).*?\\\"y\\\"\\s*:\\s*([0-9]+).*?\\\"w\\\"\\s*:\\s*([0-9]+).*?\\\"h\\\"\\s*:\\s*([0-9]+).*?\\}",
                Pattern.DOTALL);
        Matcher m = p.matcher(body);
        while (m.find()) {
            Detection d = new Detection();
            d.label = m.group(1);
            try {
                d.score = Double.parseDouble(m.group(2));
            } catch (Exception ex) {
                d.score = 0.0;
            }
            try {
                d.x = Integer.parseInt(m.group(3));
            } catch (Exception ex) {
                d.x = 0;
            }
            try {
                d.y = Integer.parseInt(m.group(4));
            } catch (Exception ex) {
                d.y = 0;
            }
            try {
                d.w = Integer.parseInt(m.group(5));
            } catch (Exception ex) {
                d.w = 0;
            }
            try {
                d.h = Integer.parseInt(m.group(6));
            } catch (Exception ex) {
                d.h = 0;
            }
            r.detections.add(d);
        }
    }

    private Optional<String> findFirstGroup(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (m.find())
            return Optional.ofNullable(m.group(1));
        return Optional.empty();
    }

    private String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
