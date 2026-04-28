package upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;

import java.util.List;

/**
 * Custom View para dibujar los landmarks de pose y mano sobre la vista de cámara.
 * - Pose: puntos verdes con líneas verdes (33 landmarks del cuerpo)
 * - Manos: puntos cyan/magenta con líneas (21 landmarks por mano)
 */
public class PoseOverlayView extends View {

    private PoseLandmarkerResult poseResult;
    private HandLandmarkerResult handResult;
    private float scaleFactor = 1f;
    private int imageWidth = 1;
    private int imageHeight = 1;

    // Paints para pose
    private final Paint landmarkPaint;
    private final Paint connectionPaint;
    private final Paint textPaint;

    // Paints para mano derecha (cyan)
    private final Paint handRightPaint;
    private final Paint handRightConnectionPaint;

    // Paints para mano izquierda (magenta)
    private final Paint handLeftPaint;
    private final Paint handLeftConnectionPaint;

    // Indicador de detección
    private final Paint indicatorPaint;

    // Conexiones del esqueleto de pose (pares de índices de landmarks)
    private static final int[][] POSE_CONNECTIONS = {
            // Cara
            {0, 1}, {1, 2}, {2, 3}, {3, 7},
            {0, 4}, {4, 5}, {5, 6}, {6, 8},
            {9, 10},
            // Torso
            {11, 12}, {11, 23}, {12, 24}, {23, 24},
            // Brazo izquierdo
            {11, 13}, {13, 15}, {15, 17}, {15, 19}, {15, 21}, {17, 19},
            // Brazo derecho
            {12, 14}, {14, 16}, {16, 18}, {16, 20}, {16, 22}, {18, 20},
            // Pierna izquierda
            {23, 25}, {25, 27}, {27, 29}, {27, 31}, {29, 31},
            // Pierna derecha
            {24, 26}, {26, 28}, {28, 30}, {28, 32}, {30, 32}
    };

    // Conexiones de la mano (21 landmarks)
    private static final int[][] HAND_CONNECTIONS = {
            // Pulgar
            {0, 1}, {1, 2}, {2, 3}, {3, 4},
            // Índice
            {0, 5}, {5, 6}, {6, 7}, {7, 8},
            // Medio
            {0, 9}, {9, 10}, {10, 11}, {11, 12},
            // Anular
            {0, 13}, {13, 14}, {14, 15}, {15, 16},
            // Meñique
            {0, 17}, {17, 18}, {18, 19}, {19, 20},
            // Conexiones transversales de la palma
            {5, 9}, {9, 13}, {13, 17}
    };

    // Counters para indicadores de estado
    private int handDetectionCount = 0;

    public PoseOverlayView(Context context) {
        this(context, null);
    }

    public PoseOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);

        // Pose paints (verde)
        landmarkPaint = new Paint();
        landmarkPaint.setColor(Color.parseColor("#00FF88"));
        landmarkPaint.setStyle(Paint.Style.FILL);
        landmarkPaint.setAntiAlias(true);

        connectionPaint = new Paint();
        connectionPaint.setColor(Color.parseColor("#00CC66"));
        connectionPaint.setStyle(Paint.Style.STROKE);
        connectionPaint.setStrokeWidth(6f);
        connectionPaint.setAntiAlias(true);

        textPaint = new Paint();
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(24f);
        textPaint.setAntiAlias(true);

        // Mano derecha (cyan brillante)
        handRightPaint = new Paint();
        handRightPaint.setColor(Color.parseColor("#00E5FF"));
        handRightPaint.setStyle(Paint.Style.FILL);
        handRightPaint.setAntiAlias(true);

        handRightConnectionPaint = new Paint();
        handRightConnectionPaint.setColor(Color.parseColor("#00B8D4"));
        handRightConnectionPaint.setStyle(Paint.Style.STROKE);
        handRightConnectionPaint.setStrokeWidth(4f);
        handRightConnectionPaint.setAntiAlias(true);

        // Mano izquierda (magenta/rosa)
        handLeftPaint = new Paint();
        handLeftPaint.setColor(Color.parseColor("#FF4081"));
        handLeftPaint.setStyle(Paint.Style.FILL);
        handLeftPaint.setAntiAlias(true);

        handLeftConnectionPaint = new Paint();
        handLeftConnectionPaint.setColor(Color.parseColor("#F50057"));
        handLeftConnectionPaint.setStyle(Paint.Style.STROKE);
        handLeftConnectionPaint.setStrokeWidth(4f);
        handLeftConnectionPaint.setAntiAlias(true);

        // Indicador de detección
        indicatorPaint = new Paint();
        indicatorPaint.setTextSize(28f);
        indicatorPaint.setAntiAlias(true);
        indicatorPaint.setFakeBoldText(true);
    }

    /**
     * Actualiza los resultados de la detección de pose para dibujar.
     */
    public void setResults(PoseLandmarkerResult result, int imageWidth, int imageHeight) {
        this.poseResult = result;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.scaleFactor = Math.max((float) getWidth() / imageWidth, (float) getHeight() / imageHeight);
        postInvalidate();
    }

    /**
     * Actualiza los resultados del HandLandmarker para dibujar.
     */
    public void setHandResults(HandLandmarkerResult result) {
        this.handResult = result;
        if (result != null && !result.landmarks().isEmpty()) {
            handDetectionCount++;
        }
        postInvalidate();
    }

    /**
     * Limpia los resultados (cuando no se detecta pose).
     */
    public void clear() {
        this.poseResult = null;
        postInvalidate();
    }

    /**
     * Limpia los resultados de manos.
     */
    public void clearHands() {
        this.handResult = null;
        postInvalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // === Dibujar POSE landmarks ===
        if (poseResult != null && !poseResult.landmarks().isEmpty()) {
            drawPoseLandmarks(canvas, poseResult.landmarks().get(0));
        }

        // === Dibujar HAND landmarks ===
        if (handResult != null && !handResult.landmarks().isEmpty()) {
            for (int i = 0; i < handResult.landmarks().size(); i++) {
                List<NormalizedLandmark> handLandmarks = handResult.landmarks().get(i);

                // Determinar lado (derecha = cyan, izquierda = magenta)
                boolean isRightHand = true;
                if (handResult.handednesses() != null && i < handResult.handednesses().size()
                        && !handResult.handednesses().get(i).isEmpty()) {
                    String label = handResult.handednesses().get(i).get(0).categoryName();
                    isRightHand = label.equalsIgnoreCase("Right");
                }

                drawHandLandmarks(canvas, handLandmarks, isRightHand);
            }
        }

        // === Indicadores de estado ===
        drawStatusIndicators(canvas);
    }

    /**
     * Dibuja los landmarks de pose (33 puntos del cuerpo).
     */
    private void drawPoseLandmarks(Canvas canvas, List<NormalizedLandmark> landmarks) {
        // Dibujar conexiones (líneas entre landmarks)
        for (int[] connection : POSE_CONNECTIONS) {
            int startIdx = connection[0];
            int endIdx = connection[1];

            if (startIdx < landmarks.size() && endIdx < landmarks.size()) {
                NormalizedLandmark start = landmarks.get(startIdx);
                NormalizedLandmark end = landmarks.get(endIdx);

                float startX = (1f - start.x()) * getWidth();
                float startY = start.y() * getHeight();
                float endX = (1f - end.x()) * getWidth();
                float endY = end.y() * getHeight();

                canvas.drawLine(startX, startY, endX, endY, connectionPaint);
            }
        }

        // Dibujar landmarks (puntos)
        for (int i = 0; i < landmarks.size(); i++) {
            NormalizedLandmark landmark = landmarks.get(i);
            float x = (1f - landmark.x()) * getWidth();
            float y = landmark.y() * getHeight();

            // Punto exterior (anillo)
            landmarkPaint.setStyle(Paint.Style.STROKE);
            landmarkPaint.setStrokeWidth(4f);
            canvas.drawCircle(x, y, 10f, landmarkPaint);

            // Punto interior (relleno)
            landmarkPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y, 6f, landmarkPaint);
        }
    }

    /**
     * Dibuja los landmarks de una mano (21 puntos).
     */
    private void drawHandLandmarks(Canvas canvas, List<NormalizedLandmark> landmarks,
                                    boolean isRightHand) {
        Paint dotPaint = isRightHand ? handRightPaint : handLeftPaint;
        Paint linePaint = isRightHand ? handRightConnectionPaint : handLeftConnectionPaint;

        // Dibujar conexiones de la mano
        for (int[] connection : HAND_CONNECTIONS) {
            int startIdx = connection[0];
            int endIdx = connection[1];

            if (startIdx < landmarks.size() && endIdx < landmarks.size()) {
                NormalizedLandmark start = landmarks.get(startIdx);
                NormalizedLandmark end = landmarks.get(endIdx);

                float startX = (1f - start.x()) * getWidth();
                float startY = start.y() * getHeight();
                float endX = (1f - end.x()) * getWidth();
                float endY = end.y() * getHeight();

                canvas.drawLine(startX, startY, endX, endY, linePaint);
            }
        }

        // Dibujar puntos de la mano (más grandes para visibilidad)
        for (int i = 0; i < landmarks.size(); i++) {
            NormalizedLandmark landmark = landmarks.get(i);
            float x = (1f - landmark.x()) * getWidth();
            float y = landmark.y() * getHeight();

            // Punto exterior
            dotPaint.setStyle(Paint.Style.STROKE);
            dotPaint.setStrokeWidth(3f);
            canvas.drawCircle(x, y, 8f, dotPaint);

            // Punto interior
            dotPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y, 5f, dotPaint);
        }

        // Etiqueta de mano
        if (!landmarks.isEmpty()) {
            NormalizedLandmark wrist = landmarks.get(0);
            float wx = (1f - wrist.x()) * getWidth();
            float wy = wrist.y() * getHeight() - 20;
            indicatorPaint.setColor(isRightHand ? Color.parseColor("#00E5FF") : Color.parseColor("#FF4081"));
            canvas.drawText(isRightHand ? "R" : "L", wx - 8, wy, indicatorPaint);
        }
    }

    /**
     * Dibuja indicadores de estado en la esquina de la vista.
     */
    private void drawStatusIndicators(Canvas canvas) {
        float y = 30f;
        float x = 10f;

        // Indicador de pose
        if (poseResult != null && !poseResult.landmarks().isEmpty()) {
            indicatorPaint.setColor(Color.parseColor("#00FF88"));
            canvas.drawText("● POSE", x, y, indicatorPaint);
        } else {
            indicatorPaint.setColor(Color.parseColor("#666666"));
            canvas.drawText("○ POSE", x, y, indicatorPaint);
        }

        y += 35f;

        // Indicador de manos
        if (handResult != null && !handResult.landmarks().isEmpty()) {
            int numHands = handResult.landmarks().size();
            indicatorPaint.setColor(Color.parseColor("#00E5FF"));
            canvas.drawText("● HANDS: " + numHands, x, y, indicatorPaint);
        } else {
            indicatorPaint.setColor(Color.parseColor("#666666"));
            canvas.drawText("○ HANDS", x, y, indicatorPaint);
        }
    }
}
