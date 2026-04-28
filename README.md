# ManoRobótica: Avatar Robótico con MediaPipe y Rajawali

Este repositorio contiene la aplicación Android "ManoRobótica", un proyecto de reconocimiento de movimiento en tiempo real que mapea la pose del cuerpo y la articulación de los dedos a un avatar 3D.

## Características
- **Reconocimiento Corporal:** Uso de MediaPipe PoseLandmarker para detectar el movimiento de los brazos.
- **Reconocimiento de Manos:** Uso de MediaPipe HandLandmarker para calcular la flexión individual de cada dedo.
- **Efecto Espejo:** Mapeo de la cámara frontal (efecto espejo) para que el Avatar siga los movimientos de manera natural.
- **Renderizado 3D:** Uso del motor Rajawali3D para cargar y animar modelos `.obj` (brazos robóticos segmentados).

## Tecnologías
- Java
- Android CameraX API
- Google MediaPipe Tasks Vision (0.10.15)
- Rajawali3D (1.1.970)

## Autores
- Gonzalez Perales Jose Alan
- Gonzalez Tovar Anibal
- Ortega Lujano Humberto Erubiel
- Saldaña Martínez Kency Marisol
- Zavala López César
