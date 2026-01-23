#  Aplicación de Monitoreo Visual con DETECCION POR INTELIGENCI ARTIFICIAL

Este proyecto es un sistema de **Monitoreo Visual con Detección de Objetos** basado en una arquitectura **Cliente-Servidor**. Combina una interfaz gráfica moderna en **JavaFX** con la potencia de **Python y OpenCV** para la detección inteligente de objetos en tiempo real.

![Java](https://img.shields.io/badge/Client-JavaFX-orange) ![Python](https://img.shields.io/badge/Server-Python%20Flask-blue) ![AI](https://img.shields.io/badge/AI-MobileNet%20SSD-green)

---

##  Características Principales

El sistema permite la detección de **19 clases de objetos** (Personas, vehículos, animales, etc.) a través de tres módulos principales:

### 1. Reconocimiento de Imágenes
- Carga imágenes estáticas (JPG/PNG).
- Envía la imagen al servidor para su análisis.
- Dibuja cajas delimitadoras (Bounding Boxes) sobre los objetos detectados.

### 2. Procesamiento de Video
- Carga archivos de video (MP4, AVI).
- Procesa el video frame a frame.
- Visualización fluida con detección asíncrona.
- Tabla de resultados en tiempo real.

### 3. Cámara en Vivo (Webcam)
- Conexión directa a la cámara web.
- Transmisión en tiempo real al servidor de IA.
- Detección de objetos sobre el flujo de video en vivo.

---

## ARQUITECTURA DEL SISTEMA

El proyecto está dividido en dos partes que se comunican vía red (HTTP/JSON):

###  Backend (Servidor)
- **Lenguaje:** Python 3.
- **Framework:** Flask (API REST).
- **Core IA:** OpenCV + MobileNet SSD (Red Neuronal Convolucional pre-entrenada).
- **Función:** Recibe imágenes en Base64, las procesa y devuelve coordenadas (JSON) de los objetos encontrados.

###  Frontend (Cliente)
- **Lenguaje:** Java 17.
- **Framework UI:** JavaFX.
- **Dependencias:** Maven, OkHttp (para peticiones), JavaCV (para manejo multimedia).
- **Función:** Interfaz de usuario amigable, captura de cámara/video y visualización de resultados.

---

##  Requisitos Previos

- **Java JDK 17** o superior.
- **Apache Maven**.
- **Python 3.10** o superior.

---

##  Instalación y Ejecución

Al ser un sistema distribuido, necesitas correr ambas partes (pueden estar en la misma PC o en diferentes).

### Paso 1: Iniciar el Servidor (Python)
Entra a la carpeta del servidor y prepara el entorno:

```bash
cd api-python
# Crear entorno virtual (solo la primera vez)
python -m venv .venv

# Activar entorno (Windows)
.\.venv\Scripts\Activate.ps1

# Instalar dependencias
pip install -r requirements.txt

# Iniciar servidor
python app.py
```
*El servidor iniciará en el puerto 5000 (`http://localhost:5000`).*

### Paso 2: Iniciar el Cliente (Java App)
Desde la raíz del proyecto, usa Maven para iniciar la aplicación:

```bash
mvn javafx:run
```

### Paso 3: Conectar
1. En la App, ingresa la **IP** del servidor (ej. `127.0.0.1` si es local, o la IP de red si es remoto).
2. Puerto: `5000`.
3. Selecciona la clase a detectar (ej. "Persona") o "Todas".
4. ¡Inicia el monitoreo!

---

##  Capturas de Pantalla

*(Espacio reservado para agregar capturas de tu interfaz)*

---

##  Créditos:JONATHAN ZAMBRANO,COLABORACION DE API DEL MODELO HUMBERTO IRVING

Desarrollado por el **Equipo 1 - Proyecto de Monitoreo Visual**.
