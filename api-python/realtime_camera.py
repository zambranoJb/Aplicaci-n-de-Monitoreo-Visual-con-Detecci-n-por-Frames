
import cv2
import time
from practica_2_deteccion_de_personas import PersonDetector

def main():
    print("Inicializando detector...")
    detector = PersonDetector()
    
    # 0 suele ser la webcam integrada
    cap = cv2.VideoCapture(0)
    
    if not cap.isOpened():
        print("No se pudo abrir la cámara.")
        return

    print("Cámara iniciada. Presiona 'q' para salir.")
    
    fps_start_time = time.time()
    frame_count = 0
    fps = 0

    while True:
        ret, frame = cap.read()
        if not ret:
            break

        # Detectar (sin target_class_id muestra todo lo que reconozca el modelo)
        detections = detector.detect(frame, threshold=0.5)
        
        # Anotar
        annotated_frame = detector.annotate(frame, detections)

        # Calcular FPS
        frame_count += 1
        elapsed_time = time.time() - fps_start_time
        if elapsed_time > 1.0:
            fps = frame_count / elapsed_time
            frame_count = 0
            fps_start_time = time.time()

        # Dibujar info
        cv2.putText(annotated_frame, f"FPS: {fps:.1f}", (10, 30), 
                    cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)
        cv2.putText(annotated_frame, f"Personas: {len(detections)}", (10, 60), 
                    cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)

        cv2.imshow('Deteccion de Personas en Tiempo Real', annotated_frame)

        if cv2.waitKey(1) & 0xFF == ord('q'):
            break

    cap.release()
    cv2.destroyAllWindows()

if __name__ == "__main__":
    main()
