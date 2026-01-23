"""Configuration for the local person detection service."""

from __future__ import annotations

import os
from pathlib import Path


BASE_DIR = Path(__file__).resolve().parent

# Directory that should contain the MobileNet SSD artefacts.
DEFAULT_MODEL_DIR = BASE_DIR / "models" / "ssd_mobilenet"

MODEL_PATH = Path(os.getenv("MODEL_PATH", DEFAULT_MODEL_DIR / "frozen_inference_graph.pb"))
CONFIG_PATH = Path(os.getenv("MODEL_CONFIG_PATH", DEFAULT_MODEL_DIR / "ssd_mobilenet_v2_coco_2018_03_29.pbtxt"))
CLASSES_PATH = Path(os.getenv("MODEL_CLASSES_PATH", DEFAULT_MODEL_DIR / "object_detection_classes_coco.txt"))

# Detection settings.
INPUT_SIZE = int(os.getenv("MODEL_INPUT_SIZE", "300"))
CONFIDENCE_THRESHOLD = float(os.getenv("CONFIDENCE_THRESHOLD", "0.75"))
TARGET_CLASS_NAME = os.getenv("TARGET_CLASS_NAME", "person")


def validate_paths() -> None:
    """Ensure the configured artefacts exist to provide fast feedback at boot."""

    missing = [path for path in (MODEL_PATH, CONFIG_PATH, CLASSES_PATH) if not path.exists()]
    if missing:
        joined = "\n".join(f"- {path}" for path in missing)
        raise FileNotFoundError(
            "No se encontraron los archivos del modelo MobileNet SSD."
            "\nColoca los archivos requeridos o define las variables de entorno"
            " MODEL_PATH, MODEL_CONFIG_PATH y MODEL_CLASSES_PATH."
            f"\nFaltantes:\n{joined}"
        )

