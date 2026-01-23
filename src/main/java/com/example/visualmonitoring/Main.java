package com.example.visualmonitoring;

import com.example.visualmonitoring.ui.CameraLiveView;
import com.example.visualmonitoring.ui.ImageRecognitionView2;
import com.example.visualmonitoring.ui.VideoProcessingView;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Launcher sencillo para probar las vistas UI creadas.
 * Pantalla de bienvenida con botones que abren cada vista.
 * No contiene lógica de procesamiento, sólo navegación entre escenas.
 */
public class Main extends Application {
    // Escenario principal de la aplicación
    private Stage escenarioPrincipal;
    // Escena de bienvenida reutilizable
    private Scene escenaBienvenida;

    @Override
    public void start(Stage primaryStage) {
        // Guardar referencia al Stage pasado por JavaFX
        this.escenarioPrincipal = primaryStage;
        escenarioPrincipal.setTitle("Aplicación de Monitoreo Visual - Demo UI");

        // Preparar la escena de bienvenida
        crearEscenaBienvenida();

        escenarioPrincipal.setScene(escenaBienvenida);
        escenarioPrincipal.setWidth(1000);
        escenarioPrincipal.setHeight(700);
        escenarioPrincipal.show();
    }

    /**
     * Crea la escena de bienvenida con botones para abrir las vistas.
     */
    private void crearEscenaBienvenida() {
        Label title = new Label("Bienvenido");
        title.getStyleClass().add("title-welcome");

        Button btnImage = new Button("Abrir Image Recognition");
        Button btnVideo = new Button("Abrir Video Processing");
        Button btnCamera = new Button("Abrir Camera Live");

        btnImage.setPrefWidth(260);
        btnVideo.setPrefWidth(260);
        btnCamera.setPrefWidth(260);

        btnImage.getStyleClass().add("primary-button");
        btnVideo.getStyleClass().add("secondary-button");
        btnCamera.getStyleClass().add("secondary-button");
        // Aplicar estilo moderno y más visible al botón de Camera Live
        btnCamera.getStyleClass().add("card-button");

        btnImage.setOnAction(e -> openImageRecognitionView());
        btnVideo.setOnAction(e -> openVideoProcessingView());
        btnCamera.setOnAction(e -> openCameraLiveView());

        HBox buttonsRow = new HBox(12, btnImage, btnVideo, btnCamera);
        buttonsRow.setAlignment(Pos.CENTER);

        VBox card = new VBox(14, buttonsRow);
        card.getStyleClass().add("card-container");

        VBox content = new VBox(20, title, card);
        content.setAlignment(Pos.CENTER);

        StackPane root = new StackPane();
        root.getStyleClass().add("app-root");
        root.getStyleClass().add("welcome-root");
        root.setPadding(new Insets(20));

        Region overlay = new Region();
        overlay.getStyleClass().add("welcome-overlay");

        // Botón de créditos en la esquina superior derecha
        Button btnCredits = new Button("CREDITOS");
        btnCredits.getStyleClass().addAll("card-button", "small");
        btnCredits.setOnAction(e -> showCreditsModal());

        // Crear la escena primero para poder vincular el overlay
        escenaBienvenida = new Scene(root, 1000, 700);
        // Bind overlay al tamaño de la escena
        overlay.prefWidthProperty().bind(escenaBienvenida.widthProperty());
        overlay.prefHeightProperty().bind(escenaBienvenida.heightProperty());

        root.getChildren().addAll(overlay, content, btnCredits);
        StackPane.setAlignment(btnCredits, Pos.TOP_RIGHT);
        StackPane.setMargin(btnCredits, new Insets(16));

        // Cargar hoja de estilos localizada en el proyecto (desarrollo)
        if (getClass().getResource("/styles.css") != null) {
            escenaBienvenida.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        } else {
            System.err.println("Advertencia: No se encontró styles.css en resources");
        }
    }

    /**
     * Abre la vista de Reconocimiento de Imágenes.
     * Esta vista permite cargar una imagen estática y detectar objetos en ella.
     */
    private void openImageRecognitionView() {
        ImageRecognitionView2 view = new ImageRecognitionView2();
        Button btnBack = new Button("Volver");
        btnBack.setOnAction(e -> escenarioPrincipal.setScene(escenaBienvenida));
        btnBack.getStyleClass().add("secondary-button");

        // Añadimos un pequeño HBox superior para el botón volver
        HBox top = new HBox(btnBack);
        top.setPadding(new Insets(8));
        top.getStyleClass().add("top-bar");

        // Reutilizamos el BorderPane que ya tiene la vista; envolvemos en VBox
        VBox container = new VBox(top, view);
        container.getStyleClass().add("app-root");
        Scene scene = new Scene(container, 1000, 700);
        
        if (getClass().getResource("/styles.css") != null) {
            scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        }
        
        escenarioPrincipal.setScene(scene);
    }

    /**
     * Abre la vista de Procesamiento de Video.
     * Permite seleccionar un video mp4/avi, lo reproduce en una ventana externa
     * y muestra los resultados de detección en una tabla en tiempo real.
     */
    private void openVideoProcessingView() {
        VideoProcessingView view = new VideoProcessingView();
        Button btnBack = new Button("Volver");
        btnBack.setOnAction(e -> escenarioPrincipal.setScene(escenaBienvenida));
        btnBack.getStyleClass().add("secondary-button");

        HBox top = new HBox(btnBack);
        top.setPadding(new Insets(8));
        top.getStyleClass().add("top-bar");

        VBox container = new VBox(top, view);
        container.getStyleClass().add("app-root");
        Scene scene = new Scene(container, 1000, 700);
        
        if (getClass().getResource("/styles.css") != null) {
            scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        }
        
        escenarioPrincipal.setScene(scene);
    }

    /**
     * Abre la vista de Cámara en Vivo.
     * Inicia el script de Python para detección en tiempo real usando la webcam.
     */
    private void openCameraLiveView() {
        CameraLiveView view = new CameraLiveView();
        Button btnBack = new Button("Volver");
        btnBack.setOnAction(e -> escenarioPrincipal.setScene(escenaBienvenida));
        btnBack.getStyleClass().add("secondary-button");

        HBox top = new HBox(btnBack);
        top.setPadding(new Insets(8));
        top.getStyleClass().add("top-bar");

        VBox container = new VBox(top, view);
        container.getStyleClass().add("app-root");
        Scene scene = new Scene(container, 1000, 700);
        
        if (getClass().getResource("/styles.css") != null) {
            scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        }
        
        escenarioPrincipal.setScene(scene);
    }

    // Métodos vacíos o de ayuda (si necesitas personalizar comportamiento)
    /**
     * Vuelve a la escena de bienvenida.
     */
    public void showWelcome() {
        escenarioPrincipal.setScene(escenaBienvenida);
    }

    private void showCreditsModal() {
        Stage dialog = new Stage();
        dialog.initOwner(escenarioPrincipal);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Créditos");

        Label lbl = new Label(
        "Créditos:\n" +
        "Equipo 1 - Proyecto de Monitoreo Visual:\n\n" +
        "Hernández Rodríguez Carlos Iván\n" +
        "Hernández Vargaz Alexsandro\n" +
        "Fragoso Romero León Yair\n" +
        "Zambrano Florencio Jonathan Brayan\n" +
        "De la Rosa López Justin Obed\n" +
        "Florentino Ramos Carol Daniela\n" +
        "Valdez Rivera Ángel Guadalupe\n" +
        "Hernández Gutiérrez Daniela\n" +
        "Ramales Mendoza Jesús David\n" +
        "Arrellano González Humberto Irving"
);

        lbl.setWrapText(true);
        Button btnClose = new Button("Cerrar");
        btnClose.setOnAction(e -> dialog.close());

        VBox box = new VBox(10, lbl, btnClose);
        box.setPadding(new Insets(12));
        box.setAlignment(Pos.CENTER);

        Scene scene = new Scene(box, 360, 140);
        
        if (getClass().getResource("/styles.css") != null) {
            scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        }
        
        dialog.setScene(scene);
        dialog.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}