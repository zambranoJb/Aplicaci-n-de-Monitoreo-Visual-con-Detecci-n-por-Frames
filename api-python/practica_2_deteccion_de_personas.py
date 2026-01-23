"""Utilities for performing person detection using MobileNet SSD locally."""

from __future__ import annotations

import argparse
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterable, List, Sequence, Tuple

import cv2
import numpy as np

import config


PERSON_CLASS_ID = 1


@dataclass
class Detection:
    """Represents a single detection returned by the neural network."""

    class_id: int
    class_name: str
    score: float
    box: Tuple[int, int, int, int]

    def to_dict(self) -> Dict[str, object]:
        x, y, width, height = self.box
        return {
            "class_id": self.class_id,
            "class_name": self.class_name,
            "score": self.score,
            "box": {
                "x": x,
                "y": y,
                "width": width,
                "height": height,
            },
        }


class PersonDetector:
    """Encapsulates the MobileNet SSD model used for person detection."""

    def __init__(
        self,
        *,
        model_path: Path | None = None,
        config_path: Path | None = None,
        classes_path: Path | None = None,
        input_size: int | None = None,
        confidence_threshold: float | None = None,
    ) -> None:
        config.validate_paths()

        self.model_path = Path(model_path or config.MODEL_PATH)
        self.config_path = Path(config_path or config.CONFIG_PATH)
        self.classes_path = Path(classes_path or config.CLASSES_PATH)
        self.input_size = int(input_size or config.INPUT_SIZE)
        self.confidence_threshold = float(confidence_threshold or config.CONFIDENCE_THRESHOLD)
        self.target_class_name = config.TARGET_CLASS_NAME

        # Cargar modelo desde memoria para evitar problemas con rutas que tienen caracteres especiales (tildes, espacios)
        with self.model_path.open("rb") as f:
            model_bytes = f.read()
        with self.config_path.open("rb") as f:
            config_bytes = f.read()
        
        model_buffer = np.frombuffer(model_bytes, dtype=np.uint8)
        config_buffer = np.frombuffer(config_bytes, dtype=np.uint8)

        self.net = cv2.dnn.readNetFromTensorflow(model_buffer, config_buffer)
        self.class_names = self._load_class_names(self.classes_path)
        # Crear mapa inverso para buscar ID por nombre
        self.class_ids = {name.lower(): id for id, name in self.class_names.items()}
        # Mapeos adicionales (Español)
        self.class_ids["persona"] = 1
        self.class_ids["bicicleta"] = 2
        self.class_ids["automóvil"] = 3
        self.class_ids["coche"] = 3
        self.class_ids["moto"] = 4
        self.class_ids["motocicleta"] = 4
        self.class_ids["colectivo"] = 6
        self.class_ids["autobus"] = 6
        self.class_ids["perro"] = 18
        self.class_ids["gato"] = 17
        self.class_ids["botella"] = 44
        self.class_ids["silla"] = 62

    def get_class_id(self, class_name: str) -> int | None:
        return self.class_ids.get(class_name.lower())

    def detect(self, image_bgr: np.ndarray, threshold: float | None = None, target_class_id: int | None = None) -> List[Detection]:
        """Detect objects in a BGR image.
        
        Args:
            image_bgr: The input image.
            threshold: Confidence threshold (0.0 - 1.0).
            target_class_id: Additional filter. If set, only return detections of this class ID.
        """

        if image_bgr is None or image_bgr.size == 0:
            raise ValueError("La imagen suministrada está vacía o es inválida.")

        confidence_threshold = self._resolve_threshold(threshold)

        blob = cv2.dnn.blobFromImage(
            image_bgr,
            scalefactor=1.0,
            size=(self.input_size, self.input_size),
            mean=(0.0, 0.0, 0.0),
            swapRB=True,
            crop=False,
        )

        self.net.setInput(blob)
        raw_detections = self.net.forward()

        height, width = image_bgr.shape[:2]
        results: List[Detection] = []

        total_detections = raw_detections.shape[2] if raw_detections.ndim == 4 else 0
        for idx in range(total_detections):
            class_id = int(raw_detections[0, 0, idx, 1])
            score = float(raw_detections[0, 0, idx, 2])

            # Filtro de confianza
            if score < confidence_threshold:
                continue
                
            # Debug simple en consola
            # print(f"DEBUG: Found class {class_id} score {score:.2f}")

            # Filtro de clase (si se especificó uno)
            if target_class_id is not None and class_id != target_class_id:
                continue

            # WHITE LIST: Solo permitir las primeras 19 clases (del proyecto)
            # 1=person ... 19=horse. Ignorar 20=sheep, 22=elephant, etc.
            if not (1 <= class_id <= 19):
                continue

            x_min = int(raw_detections[0, 0, idx, 3] * width)
            y_min = int(raw_detections[0, 0, idx, 4] * height)
            x_max = int(raw_detections[0, 0, idx, 5] * width)
            y_max = int(raw_detections[0, 0, idx, 6] * height)

            x_min = int(raw_detections[0, 0, idx, 3] * width)
            y_min = int(raw_detections[0, 0, idx, 4] * height)
            x_max = int(raw_detections[0, 0, idx, 5] * width)
            y_max = int(raw_detections[0, 0, idx, 6] * height)

            x_min, y_min = self._clip_point(x_min, y_min, width, height)
            x_max, y_max = self._clip_point(x_max, y_max, width, height)

            # --- HEURISTICA ANTI FALSOS POSITIVOS ---
            # Las motos/autos suelen ser horizontales (ancho > alto).
            # Las personas suelen ser verticales (alto > ancho).
            # Si detectamos "Persona" (ID 1) pero la caja es muy horizontal, lo ignoramos.
            box_w = x_max - x_min
            box_h = y_max - y_min
            
            # Si es Persona y el ancho es mayor que la altura (con un margen del 10%)
            # Probablemente sea una moto, coche o perro
            if class_id == 1 and box_w > (box_h * 1.1):
                # print(f"DEBUG: Ignorando Persona horizontal (Falso positivo?). W={box_w} H={box_h}")
                continue
            # ----------------------------------------

            results.append(
                Detection(
                    class_id=class_id,
                    class_name=self.class_names.get(class_id, str(class_id)),
                    score=score,
                    box=(x_min, y_min, max(0, x_max - x_min), max(0, y_max - y_min)),
                )
            )

        return results

    def annotate(
        self,
        image_bgr: np.ndarray,
        detections: Sequence[Detection],
        *,
        color: Tuple[int, int, int] | None = None,
        thickness: int = 2,
    ) -> np.ndarray:
        """Return a copy of the image with detection boxes and labels drawn."""

        annotated = image_bgr.copy()
        for detection in detections:
            # Usar color verde (0, 255, 0) por defecto si no se especifica
            draw_color = color if color else (0, 255, 0)
            
            x, y, width, height = detection.box
            cv2.rectangle(annotated, (x, y), (x + width, y + height), draw_color, thickness)
            label = f"{detection.score * 100:.1f}% {detection.class_name}"
            self._draw_label(annotated, label, x, y, draw_color)

        return annotated

    def detect_from_path(
        self,
        image_path: Path | str,
        *,
        threshold: float | None = None,
        annotate: bool = False,
    ) -> Tuple[List[Detection], np.ndarray | None]:
        """Load an image from disk and optionally return an annotated copy."""

        path = Path(image_path)
        image = cv2.imread(str(path))
        if image is None:
            raise FileNotFoundError(f"No se pudo cargar la imagen en la ruta: {path}")

        detections = self.detect(image, threshold)
        annotated = self.annotate(image, detections) if annotate else None
        return detections, annotated

    def _load_class_names(self, classes_path: Path) -> Dict[int, str]:
        if not classes_path.exists():
            return {}

        class_names: Dict[int, str] = {}
        with classes_path.open("r", encoding="utf-8") as class_file:
            for index, raw_line in enumerate(class_file):
                name = raw_line.strip()
                if name:
                    class_names[index + 1] = name
        return class_names

    def _resolve_threshold(self, threshold: float | None) -> float:
        if threshold is None:
            return self.confidence_threshold
        if not 0.0 <= threshold <= 1.0:
            raise ValueError("El umbral de confianza debe estar entre 0.0 y 1.0")
        return threshold

    @staticmethod
    def _clip_point(x: int, y: int, max_width: int, max_height: int) -> Tuple[int, int]:
        return max(0, min(x, max_width - 1)), max(0, min(y, max_height - 1))

    @staticmethod
    def _draw_label(image: np.ndarray, text: str, x: int, y: int, color: Tuple[int, int, int]) -> None:
        font_face = cv2.FONT_HERSHEY_SIMPLEX
        font_scale = 0.5
        thickness = 1

        text_size, baseline = cv2.getTextSize(text, font_face, font_scale, thickness)
        width, height = text_size

        cv2.rectangle(
            image,
            (x, y - height - baseline),
            (x + width, y + baseline),
            color,
            cv2.FILLED,
        )
        cv2.putText(
            image,
            text,
            (x, y - 4),
            font_face,
            font_scale,
            (0, 0, 0),
            thickness,
            cv2.LINE_AA,
        )


def _build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Detectar personas en una imagen local.")
    parser.add_argument("image", type=str, help="Ruta a la imagen a analizar")
    parser.add_argument(
        "--threshold",
        type=float,
        default=None,
        help="Umbral de confianza entre 0.0 y 1.0 (por defecto el configurado).",
    )
    parser.add_argument(
        "--output",
        type=str,
        default=None,
        help="Ruta opcional para guardar la imagen anotada.",
    )
    return parser


def _main_from_cli(args: Sequence[str] | None = None) -> int:
    parser = _build_arg_parser()
    parsed = parser.parse_args(args)

    detector = PersonDetector()
    detections, annotated = detector.detect_from_path(
        parsed.image,
        threshold=parsed.threshold,
        annotate=parsed.output is not None,
    )

    if not detections:
        print("No se detectaron personas en la imagen proporcionada.")
    else:
        for detection in detections:
            x, y, width, height = detection.box
            print(
                f"Persona detectada: score={detection.score * 100:.1f}% "
                f"bbox=({x}, {y}, {width}, {height})"
            )

    if annotated is not None and parsed.output:
        output_path = Path(parsed.output)
        output_path.parent.mkdir(parents=True, exist_ok=True)
        cv2.imwrite(str(output_path), annotated)
        print(f"Imagen anotada guardada en: {output_path}")

    return 0


if __name__ == "__main__":
    raise SystemExit(_main_from_cli())

