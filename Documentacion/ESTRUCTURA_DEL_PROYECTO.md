# Estructura del Proyecto

A continuación se detalla el contenido de cada carpeta y archivo importante en el proyecto:

## Carpetas Principales

### `.mvn`
Contiene la configuración del "Maven Wrapper". Esto permite ejecutar Maven usando el script `mvnw` incluso si no tienes Maven instalado globalmente en tu sistema.

###  `api-python`
Contiene todo el backend y scripts de Python:
- `app.py`: La API principal (Flask) que recibe imágenes y devuelve detecciones.
- `realtime_camera.py`: Script para abrir la cámara web y detectar en tiempo real.
- `video_analysis.py`: Script para procesar archivos de video.
- `.venv`: Entorno virtual de Python con las librerías necesarias.

###  `src`
**El corazón de tu aplicación Java.** Aquí está todo el código fuente:
- `Main.java`: Punto de entrada de la aplicación.
- `ApiClient.java`: Clase que se comunica con la API Python.
- `*View.java`: Las diferentes pantallas de la interfaz (Imágenes, Video, Cámara).
- `styles.css`: Archivo de estilos para que la interfaz se vea moderna.

###  `target`
Carpeta generada automáticamente por Maven. Contiene los archivos compilados (`.class`) y empaquetados (`.jar`). Si borras esta carpeta, se regenera al compilar.

## Archivos Importantes

### `pom.xml`
Es el archivo de configuración de Maven. Define:
- Información del proyecto.
- Versión de Java (17).
- Dependencias (librerías externas como JavaFX).
- Plugins de compilación.

###  `mvnw` y `mvnw.cmd`
Scripts ejecutables del Maven Wrapper. `mvnw` es para Linux/Mac y `mvnw.cmd` para Windows. Usar estos scripts asegura que todos en el equipo usen la misma versión de Maven.

###  `README.md` / `README API.md`
Documentación del proyecto. `README.md` es la guía general y `README API.md` explica cómo funciona el backend de Python.

---

**Resumen de Flujo de Trabajo:**
1. **Java (src)** envía imágenes/comandos a...
2. **Python (api-python)** que procesa usando Inteligencia Artificial y devuelve resultados a...
3. **Java** que muestra los resultados en pantalla.
