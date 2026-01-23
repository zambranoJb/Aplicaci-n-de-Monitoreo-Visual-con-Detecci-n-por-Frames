"""Flask API that expone el detector de personas basado en MobileNet SSD."""

from __future__ import annotations

import base64
import binascii
import os
from pathlib import Path
from typing import Any, Dict, Optional

import cv2
import numpy as np
from flask import Flask, jsonify, request
from werkzeug.exceptions import HTTPException

from practica_2_deteccion_de_personas import PersonDetector


detector = PersonDetector()


def create_app() -> Flask:
    app = Flask(__name__)
    app.json.sort_keys = False

    @app.get("/health")
    def health() -> Any:
        return jsonify(
            {
                "status": "ok",
                "model_path": str(detector.model_path),
                "config_path": str(detector.config_path),
                "classes_path": str(detector.classes_path),
                "input_size": detector.input_size,
                "confidence_threshold": detector.confidence_threshold,
                "target_class": detector.target_class_name,
            }
        )

    @app.post("/detect")
    def detect() -> Any:
        payload = request.get_json(silent=True) if request.is_json else None

        try:
            image = _load_image(payload)
            threshold = _extract_float(payload, "threshold")
            annotate = _extract_bool(payload, "annotate", default=False)
            annotation_format = _extract_str(payload, "annotation_format", default="jpg")
            target_class_name = _extract_str(payload, "target_class")
        except ValueError as exc:
            return jsonify({"error": str(exc)}), 400
        except FileNotFoundError as exc:
            return jsonify({"error": str(exc)}), 404

        target_class_id = None
        if target_class_name:
            target_class_id = detector.get_class_id(target_class_name)
            # Si el usuario mandó una clase y no la reconocemos, ¿deberíamos seguir?
            # Por ahora, si no la encuentra, target_class_id será None y detectará TODO.
            # Opcionalmente podríamos loguear advertencia.

        detections = detector.detect(image, threshold=threshold, target_class_id=target_class_id)

        response: Dict[str, Any] = {
            "detections": [item.to_dict() for item in detections],
            "count": len(detections),
        }

        if annotate:
            # Color dinámico si quisieras, por ahora verde default
            annotated = detector.annotate(image, detections)
            try:
                response.update(_encode_image(annotated, annotation_format))
            except ValueError as exc:
                return jsonify({"error": str(exc)}), 400

        return jsonify(response)

    @app.errorhandler(Exception)
    def handle_unexpected_error(error: Exception):  # type: ignore[override]
        if isinstance(error, HTTPException):
            return error
        app.logger.exception("Unexpected error")
        return jsonify({"error": "Error interno en el servidor."}), 500

    return app


def _load_image(payload: Optional[Dict[str, Any]]) -> np.ndarray:
    if "image" in request.files:
        storage = request.files["image"]
        if storage.filename == "":
            raise ValueError("No se proporcionó un archivo en el campo 'image'.")

        image_bytes = storage.read()
        if not image_bytes:
            raise ValueError("El archivo enviado está vacío.")
        return _decode_image_bytes(image_bytes)

    if payload:
        if "image_base64" in payload:
            encoded = payload["image_base64"]
            if not isinstance(encoded, str):
                raise ValueError("El campo 'image_base64' debe ser una cadena base64.")
            try:
                image_bytes = base64.b64decode(encoded, validate=True)
            except (binascii.Error, ValueError) as exc:
                raise ValueError("La imagen codificada en base64 es inválida.") from exc
            return _decode_image_bytes(image_bytes)

        if "image_path" in payload:
            image_path = Path(str(payload["image_path"]))
            if not image_path.exists():
                raise FileNotFoundError(f"La ruta especificada no existe: {image_path}")
            image = cv2.imread(str(image_path))
            if image is None:
                raise FileNotFoundError(
                    f"No se pudo cargar la imagen desde la ruta proporcionada: {image_path}"
                )
            return image

    raise ValueError(
        "Proporciona la imagen a evaluar a través de 'image' (multipart/form-data),"
        " 'image_base64' o 'image_path'."
    )


def _decode_image_bytes(image_bytes: bytes) -> np.ndarray:
    array = np.frombuffer(image_bytes, dtype=np.uint8)
    image = cv2.imdecode(array, cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError("No se pudo decodificar la imagen proporcionada.")
    return image


def _extract_float(payload: Optional[Dict[str, Any]], key: str) -> Optional[float]:
    value = _extract_value(payload, key)
    if value is None or value == "":
        return None
    try:
        return float(value)
    except (TypeError, ValueError) as exc:
        raise ValueError(f"El parámetro '{key}' debe ser numérico.") from exc


def _extract_bool(payload: Optional[Dict[str, Any]], key: str, *, default: bool) -> bool:
    value = _extract_value(payload, key)
    if value is None or value == "":
        return default
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)):
        return bool(value)
    if isinstance(value, str):
        normalized = value.strip().lower()
        if normalized in {"1", "true", "t", "yes", "y", "si", "sí"}:
            return True
        if normalized in {"0", "false", "f", "no", "n"}:
            return False
    raise ValueError(
        f"El parámetro '{key}' debe ser un booleano (true/false, 1/0, yes/no)."
    )


def _extract_str(
    payload: Optional[Dict[str, Any]], key: str, *, default: Optional[str] = None
) -> Optional[str]:
    value = _extract_value(payload, key)
    if value is None or value == "":
        return default
    if isinstance(value, str):
        return value
    raise ValueError(f"El parámetro '{key}' debe ser una cadena de texto.")


def _extract_value(payload: Optional[Dict[str, Any]], key: str) -> Any:
    if payload and key in payload:
        return payload[key]
    if key in request.form:
        return request.form.get(key)
    if key in request.args:
        return request.args.get(key)
    return None


def _encode_image(image: np.ndarray, image_format: str) -> Dict[str, str]:
    if not image_format:
        image_format = "jpg"
    image_format = image_format.lower().lstrip(".")
    if image_format not in {"jpg", "jpeg", "png"}:
        raise ValueError("El formato de imagen debe ser 'jpg', 'jpeg' o 'png'.")

    success, buffer = cv2.imencode(f".{image_format}", image)
    if not success:
        raise ValueError("No se pudo codificar la imagen anotada.")

    encoded = base64.b64encode(buffer).decode("utf-8")
    return {
        "annotated_image_base64": encoded,
        "annotated_image_format": image_format,
    }


app = create_app()


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=int(os.getenv("PORT", "5000")))

