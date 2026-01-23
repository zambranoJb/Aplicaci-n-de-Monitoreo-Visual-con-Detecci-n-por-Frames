package com.example.visualmonitoring.ui;

import com.example.visualmonitoring.api.ApiClient;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.FrameGrabber;
import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.javacv.OpenCVFrameGrabber;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;

/**
 * Vista de cámara en vivo real Cliente-Servidor.
 * - Captura webcam localmente usando JavaCV.
 * - Envía frames al servidor API (Python) remoto.
 * - Dibuja detecciones recibidas sobre el video.
 */
public class CameraLiveView extends BorderPane {
    private Button btnTurnOn;
    private Button btnTurnOff;
    private TextField campoIp;
    private TextField campoPuerto;

    private ImageView videoPreview;
    private Canvas overlayCanvas; // Para dibujar los rectángulos
    
    private Label lblClassDetected;
    private Label lblConfidence;
    private Label lblFps;

    private volatile boolean isRunning = false;
    private ApiClient apiClient;

    private ComboBox<String> selectorClase;

    private volatile String currentTargetClass = null; // Para compartir entre hilos seguro

    public CameraLiveView() {
        apiClient = new ApiClient();
        initializeComponents();
        layoutComponents();
        
        // Listener para actualizar la variable volátil cuando cambia el combo
        selectorClase.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if ("Todas".equals(newV)) {
                currentTargetClass = null;
            } else {
                currentTargetClass = newV;
            }
        });
    }

    private void initializeComponents() {
        btnTurnOn = new Button("Encender cámara");
        btnTurnOn.setOnAction(e -> encenderCamara());
        
        btnTurnOff = new Button("Apagar cámara");
        btnTurnOff.setOnAction(e -> apagarCamara());
        btnTurnOff.setDisable(true);

        campoIp = new TextField("127.0.0.1");
        campoIp.setPromptText("IP Servidor");
        campoIp.setPrefWidth(120);
        
        campoPuerto = new TextField("5000");
        campoPuerto.setPromptText("Puerto");
        campoPuerto.setPrefWidth(70);

        selectorClase = new ComboBox<>();
        selectorClase.setPrefWidth(150);
        selectorClase.getItems().add("Todas"); // Opción para detectar todo
        selectorClase.getItems().addAll(
                "Persona", "Bicicleta", "Automóvil", "Motocicleta", "Avión",
                "Autobús", "Tren", "Camión", "Barco", "Semáforo", "Boca de incendio",
                "Street sign", "Señal de alto", "Parquímetro", "Banco",
                "Pájaro", "Gato", "Perro", "Caballo");
        selectorClase.getSelectionModel().selectFirst();

        // Preview de video
        videoPreview = new ImageView();
        videoPreview.setPreserveRatio(true);
        videoPreview.setFitWidth(960);
        videoPreview.setFitHeight(540);

        // Canvas transparente encima del video para dibujar
        overlayCanvas = new Canvas(960, 540);

        lblClassDetected = new Label("Clase detectada: -");
        lblConfidence = new Label("Precisión: -");
        lblFps = new Label("FPS: -");
    }

    private void layoutComponents() {
        HBox topBar = new HBox(10, new Label("IP:"), campoIp, new Label("Puerto:"), campoPuerto, new Label("Detectar:"), selectorClase, btnTurnOn, btnTurnOff);
        topBar.setPadding(new Insets(10));
        topBar.getStyleClass().add("top-bar");

        btnTurnOn.getStyleClass().add("primary-button");
        btnTurnOff.getStyleClass().add("secondary-button");

        // StackPane apila el Canvas encima del ImageView
        StackPane previewContainer = new StackPane(videoPreview, overlayCanvas);
        previewContainer.getStyleClass().add("preview");
        previewContainer.setPadding(new Insets(8));

        HBox bottomBar = new HBox(20, lblClassDetected, lblConfidence, lblFps);
        bottomBar.setPadding(new Insets(10));
        lblClassDetected.getStyleClass().add("info-label");
        lblConfidence.getStyleClass().add("info-label");
        lblFps.getStyleClass().add("info-label");

        VBox centerBox = new VBox(8, previewContainer);
        VBox.setVgrow(previewContainer, Priority.ALWAYS);
        centerBox.setPadding(new Insets(8));

        VBox card = new VBox(centerBox);
        card.setPadding(new Insets(6));
        card.getStyleClass().add("card-container");

        this.setTop(topBar);
        this.setCenter(card);
        this.setBottom(bottomBar);
        this.setPadding(new Insets(6));
        this.getStyleClass().add("app-root");
    }

    private void encenderCamara() {
        if (isRunning) return;
        
        String ip = campoIp.getText().trim();
        String puerto = campoPuerto.getText().trim();
        if (ip.isEmpty() || puerto.isEmpty()) {
            lblClassDetected.setText("Error: Configura IP y Puerto");
            return;
        }

        apiClient.setBaseUrl("http://" + ip + ":" + puerto);
        isRunning = true;
        btnTurnOn.setDisable(true);
        btnTurnOff.setDisable(false);
        campoIp.setDisable(true);
        campoPuerto.setDisable(true);

        // Iniciar hilo de captura
        new Thread(this::captureLoop).start();
    }

    private void captureLoop() {
        try (OpenCVFrameGrabber grabber = new OpenCVFrameGrabber(0)) { // 0 = Webcam default
            grabber.start();
            Java2DFrameConverter converter = new Java2DFrameConverter();

            long lastTime = System.nanoTime();
            int frameCount = 0;
            
            // Frame skipping: procesar 1 de cada 4 frames para no saturar la red
            int skipCounter = 0; 
            int PROCESAR_CADA_X_FRAMES = 4; // Ajustable según velocidad de red

            while (isRunning) {
                Frame frame = grabber.grab();
                if (frame == null) break;

                BufferedImage bufferedImage = converter.convert(frame);
                if (bufferedImage == null) continue;

                // Actualizar preview local (siempre fluida)
                Image fxImage = SwingFXUtils.toFXImage(bufferedImage, null);
                
                // Actualizar UI en hilo FX
                Platform.runLater(() -> {
                    videoPreview.setImage(fxImage);
                    // Ajustar tamaño del canvas al del video real
                    overlayCanvas.setWidth(videoPreview.getBoundsInLocal().getWidth());
                    overlayCanvas.setHeight(videoPreview.getBoundsInLocal().getHeight());
                });

                // Enviar a API (Frame Skipping)
                if (skipCounter++ % PROCESAR_CADA_X_FRAMES == 0) {
                    processFrame(bufferedImage, fxImage.getWidth(), fxImage.getHeight());
                }

                // FPS Calc (Local)
                frameCount++;
                if (System.nanoTime() - lastTime > 1_000_000_000) {
                    double fps = frameCount;
                    Platform.runLater(() -> lblFps.setText(String.format("FPS (Local): %.1f", fps)));
                    frameCount = 0;
                    lastTime = System.nanoTime();
                }
            }
            grabber.stop();
        } catch (Exception e) {
            e.printStackTrace();
            Platform.runLater(() -> lblClassDetected.setText("Error cámara: " + e.getMessage()));
        } finally {
            Platform.runLater(this::resetUI);
        }
    }

    private void processFrame(BufferedImage image, double displayW, double displayH) {
        try {
            // Comprimir y convertir a Base64
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            String base64Image = Base64.getEncoder().encodeToString(baos.toByteArray());

            // Obtener clase seleccionada desde UI (Thread Safe)
            final String[] selectedClassWrapper = new String[1];
            Platform.runLater(() -> {
                String selected = selectorClase.getValue();
                if ("Todas".equals(selected)) selected = null;
                selectedClassWrapper[0] = selected;
            });
            
            // Pequeña espera para asegurar que leemos el valor UI (hack rápido, idealmente usar variable volatile)
            // pero dado que es un dropdown que cambia poco, podemos leer una variable de instancia volátil
            // Mejor enfoque: leer variable de instancia actualizada por listener.
            // Para simplificar: usaremos una lectura directa bloqueante o simplemente pasar "Todas" si no podemos leer.
            
            // Enfoque simplificado: Leer de una variable atómica actualizada en el hilo UI
            String targetClass = currentTargetClass; 

            // Llamada síncrona a la API
            // Usamos umbral 0.6 para reducir falsos positivos
            ApiClient.ResultadoDetecciones res = apiClient.detectar(base64Image, targetClass, 0.6);

            Platform.runLater(() -> drawDetections(res, displayW, displayH, image.getWidth(), image.getHeight()));
            
        } catch (Exception e) {
            System.err.println("Error enviando frame: " + e.getMessage());
        }
    }

    private void drawDetections(ApiClient.ResultadoDetecciones res, double displayW, double displayH, int originalW, int originalH) {
        GraphicsContext g = overlayCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, overlayCanvas.getWidth(), overlayCanvas.getHeight());

        if (res == null || !res.success || res.detecciones.isEmpty()) {
            return;
        }

        g.setLineWidth(3);
        g.setFont(new Font("Arial", 16));

        // Escalas para ajustar coordenadas de la imagen original al tamaño en pantalla
        double scaleX = displayW / originalW;
        double scaleY = displayH / originalH;

        for (ApiClient.Deteccion d : res.detecciones) {
            double x = d.x * scaleX;
            double y = d.y * scaleY;
            double w = d.w * scaleX;
            double h = d.h * scaleY;

            // Dibujar rectángulo
            g.setStroke(Color.LIMEGREEN);
            g.strokeRect(x, y, w, h);

            // Etiqueta
            String text = d.etiqueta + " " + Math.round(d.puntuacion * 100) + "%";
            
            // Fondo texto
            g.setFill(Color.LIMEGREEN);
            g.fillRect(x, y - 20, text.length() * 9, 20);
            
            // Texto
            g.setFill(Color.WHITE);
            g.fillText(text, x + 5, y - 5);
            
            // Actualizar labels inferiores con la última detección
            lblClassDetected.setText("Clase: " + d.etiqueta);
            lblConfidence.setText(String.format("Precisión: %.1f%%", d.puntuacion * 100));
        }
    }

    private void apagarCamara() {
        isRunning = false;
    }

    private void resetUI() {
        isRunning = false;
        btnTurnOn.setDisable(false);
        btnTurnOff.setDisable(true);
        campoIp.setDisable(false);
        campoPuerto.setDisable(false);
        GraphicsContext g = overlayCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, overlayCanvas.getWidth(), overlayCanvas.getHeight());
    }
}