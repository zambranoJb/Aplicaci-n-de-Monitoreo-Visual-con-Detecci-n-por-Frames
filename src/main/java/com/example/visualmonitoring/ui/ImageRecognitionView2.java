package com.example.visualmonitoring.ui;

import com.example.visualmonitoring.api.ApiClient;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;

import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.FileChooser;

public class ImageRecognitionView2 extends BorderPane {
    private final Button btnLoadImage;
    private final Button btnSendToApi;
    private final ImageView imageView;
    private final Label lblClassDetected;
    private final Label lblConfidence;
    private final Canvas boundingCanvas;
    private File selectedFile;
    private final TextField campoIp;
    private final TextField campoPuerto;
    private final ComboBox<String> selectorClase;
    private final ApiClient clienteApi;

    public ImageRecognitionView2() {
        btnLoadImage = new Button("Cargar imagen");
        btnSendToApi = new Button("Enviar a API");

        imageView = new ImageView();
        imageView.setPreserveRatio(true);
        imageView.setFitWidth(700);
        imageView.setFitHeight(450);

        lblClassDetected = new Label("Clase detectada:");
        lblConfidence = new Label("Precisión:");

        boundingCanvas = new Canvas(700, 450);

        // Mantener el canvas sincronizado con el tamaño del ImageView
        boundingCanvas.widthProperty().bind(imageView.fitWidthProperty());
        boundingCanvas.heightProperty().bind(imageView.fitHeightProperty());

        campoIp = new TextField("127.0.0.1");
        campoIp.setPrefWidth(120);
        campoPuerto = new TextField("5000");
        campoPuerto.setPrefWidth(70);

        selectorClase = new ComboBox<>();
        selectorClase.setPrefWidth(180);
        selectorClase.getItems().addAll(
                "Persona", "Bicicleta", "Automóvil", "Motocicleta", "Avión",
                "Autobús", "Tren", "Camión", "Barco", "Semáforo", "Boca de incendio",
                "Street sign", "Señal de alto", "Parquímetro", "Banco",
                "Pájaro", "Gato", "Perro", "Caballo");
        selectorClase.getSelectionModel().selectFirst();

        // Cliente HTTP hacia el backend (ApiClient) - usado para enviar imágenes
        clienteApi = new ApiClient();

        HBox topBar = new HBox(10, btnLoadImage, btnSendToApi, campoIp, campoPuerto, selectorClase);
        topBar.setPadding(new Insets(10));
        topBar.getStyleClass().add("top-bar");

        btnLoadImage.getStyleClass().add("primary-button");
        btnSendToApi.getStyleClass().add("secondary-button");

        VBox rightBox = new VBox(8, lblClassDetected, lblConfidence);
        rightBox.setPadding(new Insets(10));
        rightBox.setPrefWidth(220);
        rightBox.getStyleClass().add("side-panel");
        lblClassDetected.getStyleClass().add("info-label");
        lblConfidence.getStyleClass().add("info-label");

        StackPane imageStack = new StackPane(imageView, boundingCanvas);
        imageStack.getStyleClass().add("preview");
        ScrollPane centerScroll = new ScrollPane(imageStack);
        centerScroll.setFitToWidth(true);
        centerScroll.setFitToHeight(true);

        HBox centerCombined = new HBox(12, centerScroll, rightBox);
        centerCombined.setPadding(new Insets(8));
        centerCombined.getStyleClass().add("card-container");

        this.setTop(topBar);
        this.setCenter(centerCombined);
        this.setPadding(new Insets(8));
        this.getStyleClass().add("app-root");

        wireEvents();
    }

    private void wireEvents() {
        btnLoadImage.setOnAction(e -> cargarImagen());
        btnSendToApi.setOnAction(e -> enviarAApi());
    }

    /**
     * Abre un FileChooser para seleccionar una imagen y la dibuja en el canvas.
     * También escribe información de depuración en consola.
     */
    /**
     * Abre un FileChooser para seleccionar una imagen (png/jpg).
     * Carga la imagen en el ImageView y prepara el Canvas para dibujar detecciones.
     */
    public void cargarImagen() {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg"));
        File f = fc.showOpenDialog(this.getScene() != null ? this.getScene().getWindow() : null);
        if (f == null)
            return;
        selectedFile = f;
        // Cargar sin background loading para obtener dimensiones inmediatamente
        Image img = new Image(f.toURI().toString(), false);
        imageView.setImage(img);

        // Mostrar confirmación en la UI para que el usuario sepa que la imagen se cargó
        lblClassDetected.setText("Imagen cargada: " + f.getName());
        // Mostrar ruta completa para depuración
        System.out.println("Cargando imagen: " + f.getAbsolutePath());
        System.out.println("Image error: " + img.isError());
        if (img.isError() && img.getException() != null)
            img.getException().printStackTrace();
        System.out.println("Image w/h: " + img.getWidth() + " x " + img.getHeight());
        System.out.println("Canvas w/h: " + boundingCanvas.getWidth() + " x " + boundingCanvas.getHeight());

        GraphicsContext g = boundingCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, boundingCanvas.getWidth(), boundingCanvas.getHeight());

        // Dibujar la imagen directamente en el canvas como respaldo (asegura
        // visibilidad)
        Runnable drawImageToCanvas = () -> {
            try {
                double w = boundingCanvas.getWidth();
                double h = boundingCanvas.getHeight();
                if (w > 0 && h > 0) {
                    g.drawImage(img, 0, 0, w, h);
                    // Dibujo de prueba para confirmar que el canvas se actualiza
                    g.setStroke(Color.RED);
                    g.setLineWidth(3);
                    g.strokeRect(10, 10, 40, 40);
                    g.setFill(Color.RED);
                    g.fillText("TEST", 60, 30);
                }
            } catch (Exception ex) {
                // no bloquear la carga si falla el dibujo
            }
        };

        if (img.getWidth() > 0 && img.getHeight() > 0) {
            drawImageToCanvas.run();
        } else {
            img.widthProperty().addListener((obs, oldV, newV) -> {
                if (newV.doubleValue() > 0)
                    drawImageToCanvas.run();
            });
            img.heightProperty().addListener((obs, oldV, newV) -> {
                if (newV.doubleValue() > 0)
                    drawImageToCanvas.run();
            });
        }
    }

    /**
     * Envía la imagen cargada al servidor API (Python) para su análisis.
     * 1. Convierte imagen a Base64.
     * 2. Envía petición POST.
     * 3. Recibe coordenadas de detección.
     * 4. Dibuja rectángulos azules y porcentajes de confianza en el Canvas.
     */
    public void enviarAApi() {
        if (selectedFile == null) {
            lblClassDetected.setText("Clase detectada: selecciona una imagen");
            return;
        }
        lblClassDetected.setText("Enviando: " + selectedFile.getName());
        lblConfidence.setText("Precisión: n/d");

        // Convertir a base64
        String base64;
        try {
            byte[] bytes = Files.readAllBytes(selectedFile.toPath());
            base64 = Base64.getEncoder().encodeToString(bytes);
        } catch (IOException ex) {
            lblClassDetected.setText("Error leyendo imagen: " + ex.getMessage());
            return;
        }

        // Construir la URL base a partir de los campos IP/puerto
        String ip = campoIp.getText().trim();
        String port = campoPuerto.getText().trim();
        String baseUrl = "http://" + ip + ":" + port;
        clienteApi.setBaseUrl(baseUrl);

        // Clase objetivo seleccionada por el usuario
        String targetClass = selectorClase.getSelectionModel().getSelectedItem();

        Image img = imageView.getImage();

        // Llamada al backend (ApiClient) - nueva firma: detectar(...)
        ApiClient.ResultadoDetecciones res = clienteApi.detectar(base64, targetClass, 0.5);
        GraphicsContext g = boundingCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, boundingCanvas.getWidth(), boundingCanvas.getHeight());
        g.setLineWidth(2.0);
        g.setFont(new Font(14));

        if (!res.success) {
            lblClassDetected.setText("No se recibieron detecciones");
            lblConfidence.setText(res.error != null ? res.error : "n/d");
            return;
        }

        if (res.detecciones.isEmpty()) {
            lblClassDetected.setText("No se detectó la clase seleccionada");
            lblConfidence.setText("0%");
            return;
        }

        // Dibujar todas las detecciones en AZUL con texto "Clase NN%"
        g.setStroke(Color.BLUE);
        for (ApiClient.Deteccion d : res.detecciones) {
            double imgW = img != null ? img.getWidth() : boundingCanvas.getWidth();
            double imgH = img != null ? img.getHeight() : boundingCanvas.getHeight();
            double scaleX = boundingCanvas.getWidth() / imgW;
            double scaleY = boundingCanvas.getHeight() / imgH;
            double x = d.x * scaleX;
            double y = d.y * scaleY;
            double w = d.w * scaleX;
            double h = d.h * scaleY;

            g.setStroke(Color.BLUE);
            g.strokeRect(x, y, w, h);

            String label = d.etiqueta + " " + Math.round(d.puntuacion * 100) + "%";
            double textWidth = Math.max(40, label.length() * 7);
            double textX = x;
            double textY = Math.max(0, y - 4);
            double rectY = Math.max(0, y - 18);

            g.setFill(Color.BLUE);
            g.fillRect(textX, rectY, textWidth + 8, 18);
            g.setFill(Color.WHITE);
            g.fillText(label, textX + 4, rectY + 13);

            // Actualizar etiquetas laterales con la primera detección
            lblClassDetected.setText("Clase detectada: " + d.etiqueta);
            lblConfidence.setText("Precisión: " + Math.round(d.puntuacion * 100) + "%");
        }
    }
}
