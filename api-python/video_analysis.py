import cv2
import argparse
from pathlib import Path
import time
import json
import os
from practica_2_deteccion_de_personas import PersonDetector

def main():
    parser = argparse.ArgumentParser(description="Procesar archivo de video.")
    parser.add_argument("video_path", type=str, help="Ruta al archivo de video")
    parser.add_argument("--threshold", type=float, default=0.5, help="Umbral de confianza")
    parser.add_argument("--output-json", type=str, default="video_detections.json", help="Archivo de salida JSON")
    args = parser.parse_args()

    video_path = Path(args.video_path)
    if not video_path.exists():
        print(f"Error: El archivo no existe: {video_path}")
        return

    # Preparar archivo de salida JSON
    output_file = Path(args.output_json)
    detections_data = {"frames": []}
    
    # Escribir archivo vacío inicial
    with open(output_file, 'w') as f:
        json.dump(detections_data, f)

    print("Cargando modelo...")
    detector = PersonDetector()
    
    cap = cv2.VideoCapture(str(video_path))
    if not cap.isOpened():
        print("Error al abrir el video.")
        return

    print("Procesando video... Presiona 'q' para salir.")
    
    fps_start_time = time.time()
    frame_count = 0
    fps = 0
    frame_number = 0

    while True:
        ret, frame = cap.read()
        if not ret:
            print("Fin del video.")
            break

        frame_number += 1

        # Detect (multiclase automática según configuración interna o defecto)
        detections = detector.detect(frame, threshold=args.threshold)
        annotated_frame = detector.annotate(frame, detections)

        # Guardar detecciones en archivo JSON
        frame_data = {
            "frame_number": frame_number,
            "detections": []
        }
        
        for det in detections:
            frame_data["detections"].append({
                "class_name": det.class_name,
                "score": det.score,
                "box": {
                    "x": det.box[0],
                    "y": det.box[1],
                    "width": det.box[2],
                    "height": det.box[3]
                }
            })
        
        detections_data["frames"].append(frame_data)
        
        # Escribir archivo JSON actualizado
        with open(output_file, 'w') as f:
            json.dump(detections_data, f, indent=2)

        # FPS calculation
        frame_count += 1
        elapsed_time = time.time() - fps_start_time
        if elapsed_time > 1.0:
            fps = frame_count / elapsed_time
            frame_count = 0
            fps_start_time = time.time()

        cv2.putText(annotated_frame, f"FPS: {fps:.1f}", (10, 30), 
                    cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)
        cv2.putText(annotated_frame, f"Detecciones: {len(detections)}", (10, 60), 
                    cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)

        cv2.imshow('Analisis de Video', annotated_frame)

        if cv2.waitKey(1) & 0xFF == ord('q'):
            break

    cap.release()
    cv2.destroyAllWindows()
    print(f"Detecciones guardadas en: {output_file.absolute()}")

if __name__ == "__main__":
    main()
