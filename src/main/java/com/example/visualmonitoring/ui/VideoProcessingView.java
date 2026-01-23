package com.example.visualmonitoring.ui;

import com.example.visualmonitoring.api.ApiClient;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.FrameGrabber;
import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.javacv.FFmpegFrameGrabber;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;

/**
 * Visa de procesamiento de video Cliente-Servidor.
 * - Lee archivo de video local con JavaCV.
 * - Envía frames al servidor API remoto.
 * - Muestra frames detectados en tabla y video reproduciéndose en UI.
 */
public class VideoProcessingView extends BorderPane {
    private Button btnSelectVideo;
    private Button btnProcessVideo;
    private Label lblStatus;
    private TextField campoIp;
    private TextField campoPuerto;

    private TableView<FrameResult> table;
    private ObservableList<FrameResult> frameResults;
    private ImageView videoPreview;
    private Canvas overlayCanvas; // Para dibujar detecciones

    private File selectedVideoFile;
    private volatile boolean isProcessing = false;
    private ApiClient apiClient;



    private ComboBox<String> selectorClase;
    private volatile String currentTargetClass = null; // Thread-safe

    public VideoProcessingView() {
        apiClient = new ApiClient();
        frameResults = FXCollections.observableArrayList();
        initializeComponents();
        layoutComponents();
        
        // Listener
        selectorClase.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if ("Todas".equals(newV)) {
                currentTargetClass = null;
            } else {
                currentTargetClass = newV;
            }
        });
    }

    private void initializeComponents() {
        btnSelectVideo = new Button("Seleccionar video");
        btnSelectVideo.setOnAction(e -> seleccionarVideo());
        
        btnProcessVideo = new Button("Procesar video");
        btnProcessVideo.setOnAction(e -> procesarVideo());
        btnProcessVideo.setDisable(true);
        
        btnSelectVideo.getStyleClass().add("primary-button");
        btnProcessVideo.getStyleClass().add("secondary-button");

        lblStatus = new Label("Sin video seleccionado");

        campoIp = new TextField("127.0.0.1");
        campoIp.setPromptText("IP Servidor");
        campoIp.setPrefWidth(120);
        
        campoPuerto = new TextField("5000");
        campoPuerto.setPromptText("Puerto");
        campoPuerto.setPrefWidth(70);

        selectorClase = new ComboBox<>();
        selectorClase.setPrefWidth(150);
        selectorClase.getItems().add("Todas");
        selectorClase.getItems().addAll(
                "Persona", "Bicicleta", "Automóvil", "Motocicleta", "Avión",
                "Autobús", "Tren", "Camión", "Barco", "Semáforo", "Boca de incendio",
                "Street sign", "Señal de alto", "Parquímetro", "Banco",
                "Pájaro", "Gato", "Perro", "Caballo");
        selectorClase.getSelectionModel().selectFirst();

        table = new TableView<>(frameResults);
        table.getStyleClass().add("table-view");
        TableColumn<FrameResult, String> colFrame = new TableColumn<>("Frame");
        colFrame.setCellValueFactory(new PropertyValueFactory<>("frame"));

        TableColumn<FrameResult, String> colClase = new TableColumn<>("Clase");
        colClase.setCellValueFactory(new PropertyValueFactory<>("clase"));

        TableColumn<FrameResult, String> colPrecision = new TableColumn<>("Precisión");
        colPrecision.setCellValueFactory(new PropertyValueFactory<>("precision"));

        table.getColumns().addAll(colFrame, colClase, colPrecision);
        table.setPrefWidth(300);

        videoPreview = new ImageView();
        videoPreview.setPreserveRatio(true);
        videoPreview.setFitWidth(640);
        videoPreview.setFitHeight(480);
        videoPreview.getStyleClass().add("preview");

        overlayCanvas = new Canvas(640, 480);
    }

    private void layoutComponents() {
        VBox leftPane = new VBox(8, table);
        leftPane.setPadding(new Insets(10));
        leftPane.getStyleClass().add("side-panel");

        javafx.scene.layout.StackPane videoStack = new javafx.scene.layout.StackPane(videoPreview, overlayCanvas);

        VBox rightPane = new VBox(10, 
            new HBox(8, new Label("IP:"), campoIp, new Label("Puerto:"), campoPuerto),
            new HBox(8, new Label("Detectar:"), selectorClase),
            new VBox(8, btnSelectVideo, btnProcessVideo, lblStatus), 
            new Label("Vista Previa (Procesado en Servidor):"),
            videoStack);
        rightPane.setPadding(new Insets(10));
        rightPane.getStyleClass().add("side-panel");

        SplitPane split = new SplitPane(leftPane, rightPane);
        split.setDividerPositions(0.35);

        VBox card = new VBox(split);
        card.setPadding(new Insets(8));
        card.getStyleClass().add("card-container");

        this.setCenter(card);
        this.setPadding(new Insets(8));
        this.getStyleClass().add("app-root");
    }

    /**
     * Abre un diálogo para seleccionar el archivo de video a procesar.
     * Filtra por extensiones comunes mp4, avi, mkv, mov.
     */
    private void seleccionarVideo() {
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Seleccionar Video");
        fileChooser.getExtensionFilters().add(
            new javafx.stage.FileChooser.ExtensionFilter("Archivos de Video", "*.mp4", "*.avi", "*.mkv", "*.mov")
        );
        selectedVideoFile = fileChooser.showOpenDialog(getScene().getWindow());
        if (selectedVideoFile != null) {
            btnSelectVideo.setText("Video: " + selectedVideoFile.getName());
            btnProcessVideo.setDisable(false);
            lblStatus.setText("Video cargado. Presiona 'Procesar'");
            frameResults.clear();
        }
    }

    /**
     * Inicia el procesamiento del video seleccionado.
     * Lee frames localmente con JavaCV y los envía al servidor remoto.
     */
    private void procesarVideo() {
        if (selectedVideoFile == null) {
            lblStatus.setText("Error: No se ha seleccionado ningún video");
            return;
        }
        
        String ip = campoIp.getText().trim();
        String puerto = campoPuerto.getText().trim();
        if (ip.isEmpty() || puerto.isEmpty()) {
            lblStatus.setText("Error: Configura IP y Puerto");
            return;
        }

        apiClient.setBaseUrl("http://" + ip + ":" + puerto);
        frameResults.clear();
        isProcessing = true;
        btnProcessVideo.setDisable(true);
        lblStatus.setText("Procesando... (Esto puede tardar según la red)");

        new Thread(this::videoLoop).start();
    }

    private void videoLoop() {
        try (FFmpegFrameGrabber grabber = new FFmpegFrameGrabber(selectedVideoFile)) {
            grabber.start();
            Java2DFrameConverter converter = new Java2DFrameConverter();

            int frameNumber = 0;
            // Configurable: procesar solo 1 de cada 10 frames para no saturar
            // y permitir que el usuario vea avance rápido
            int PROCESS_EVERY_N_FRAMES = 5; 

            while (isProcessing) {
                Frame frame = grabber.grabImage(); // Solo frames de video, ignorar audio
                if (frame == null) break;

                frameNumber++;
                
                // Procesar solo algunos frames
                if (frameNumber % PROCESS_EVERY_N_FRAMES != 0) {
                    continue;
                }

                BufferedImage bufferedImage = converter.convert(frame);
                if (bufferedImage == null) continue;

                // Actualizar UI - mostrar video
                javafx.scene.image.Image fxImage = SwingFXUtils.toFXImage(bufferedImage, null);
                final int currentFrame = frameNumber;
                
                Platform.runLater(() -> {
                    videoPreview.setImage(fxImage);
                    overlayCanvas.setWidth(videoPreview.getBoundsInLocal().getWidth());
                    overlayCanvas.setHeight(videoPreview.getBoundsInLocal().getHeight());
                });

                // Enviar a servidor y dibujar
                processAndDraw(bufferedImage, fxImage.getWidth(), fxImage.getHeight(), currentFrame);
                
                // Pequeña pausa para no congelar la UI si va muy rápido
                try { Thread.sleep(50); } catch (InterruptedException e) {}
            }
            grabber.stop();
            Platform.runLater(() -> {
                lblStatus.setText("Procesamiento completado.");
                btnProcessVideo.setDisable(false);
            });
            
        } catch (Exception e) {
            e.printStackTrace();
            Platform.runLater(() -> lblStatus.setText("Error: " + e.getMessage()));
        }
    }

    private void processAndDraw(BufferedImage image, double displayW, double displayH, int frameNum) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            String base64Image = Base64.getEncoder().encodeToString(baos.toByteArray());

            // Umbral 0.6 para evitar ruido
            String target = currentTargetClass; 
            ApiClient.ResultadoDetecciones res = apiClient.detectar(base64Image, target, 0.6);

            Platform.runLater(() -> {
                drawOverlay(res, displayW, displayH, image.getWidth(), image.getHeight());
                updateTable(res, frameNum);
            });

        } catch (Exception e) {
            System.err.println("Error procesando frame " + frameNum + ": " + e.getMessage());
        }
    }

    private void drawOverlay(ApiClient.ResultadoDetecciones res, double displayW, double displayH, int originalW, int originalH) {
        GraphicsContext g = overlayCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, overlayCanvas.getWidth(), overlayCanvas.getHeight());

        if (res == null || !res.success) return;

        double scaleX = displayW / originalW;
        double scaleY = displayH / originalH;
        
        g.setLineWidth(2);
        g.setFont(new Font("Arial", 14));

        for (ApiClient.Deteccion d : res.detecciones) {
            double x = d.x * scaleX;
            double y = d.y * scaleY;
            double w = d.w * scaleX;
            double h = d.h * scaleY;

            g.setStroke(Color.RED);
            g.strokeRect(x, y, w, h);
            
            g.setFill(Color.RED);
            g.fillText(d.etiqueta, x, y - 5);
        }
    }

    private void updateTable(ApiClient.ResultadoDetecciones res, int frameNum) {
        if (res == null || !res.success) return;

        if (res.detecciones.isEmpty()) {
            // Opcional: llenar con "Ninguna" o simplemente no llenar
            // frameResults.add(new FrameResult("Frame " + frameNum, "Ninguna", "-"));
        } else {
            for (ApiClient.Deteccion d : res.detecciones) {
                FrameResult fr = new FrameResult();
                fr.setFrame("Frame " + frameNum);
                fr.setClase(d.etiqueta);
                fr.setPrecision(String.format("%.1f%%", d.puntuacion * 100));
                frameResults.add(0, fr); // Agregar al principio
            }
        }
        
        // Limitar tamaño tabla
        if (frameResults.size() > 100) {
            frameResults.subList(100, frameResults.size()).clear();
        }
    }

    // Modelo para la tabla
    public static class FrameResult {
        private String frame;
        private String clase;
        private String precision;

        public FrameResult() {
            this.frame = "";
            this.clase = "";
            this.precision = "";
        }

        public String getFrame() { return frame; }
        public void setFrame(String frame) { this.frame = frame; }

        public String getClase() { return clase; }
        public void setClase(String clase) { this.clase = clase; }

        public String getPrecision() { return precision; }
        public void setPrecision(String precision) { this.precision = precision; }
    }
}