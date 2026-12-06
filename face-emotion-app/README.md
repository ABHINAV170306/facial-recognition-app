# Facial Expression Recognition (Java desktop app)

Live webcam -> face detection (OpenCV Haar) -> emotion classification (FER+ ONNX) -> overlay + probability bars.

## Requirements
- JDK 17+ and Maven 3.8+
- A webcam
- Internet on first launch only (models auto-download to `~/.face-emotion-app/models`)

## Run
    ./run.sh          (Linux/macOS)
    run.bat           (Windows)

Or manually:

    mvn clean package
    java -jar target/face-emotion-app-1.0.jar

## Features
| Feature | Detail |
|---|---|
| Live detection | Multi-face, box + label + confidence |
| Side panel | Probability bars for 8 emotions (largest face) |
| Smoothing | Exponential moving average to stop flicker |
| Open image | Analyse a JPG/PNG/BMP file |
| Snapshot | Saves annotated frame to `~/FaceEmotionSnapshots` |
| Controls | Camera index, mirror, show/hide boxes, FPS |

## Emotions
Neutral, Happy, Surprise, Sad, Angry, Disgust, Fear, Contempt

## Troubleshooting
| Problem | Fix |
|---|---|
| Camera won't open | Change "Camera #" (0, 1, 2...). macOS: allow camera access for your terminal/IDE |
| Model download fails | Download manually into `~/.face-emotion-app/models` (filenames in `ModelManager.java`) |
| No face found | Face the camera, good lighting, move closer (min face size 80 px) |
