package upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04;

import android.util.Log;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mapea los landmarks de MediaPipe al modelo 3D de brazos robóticos.
 *
 * Dos fuentes de datos:
 *   1. PoseLandmarker → rotación de brazo_superior y antebrazo (hombro→codo→muñeca)
 *   2. HandLandmarker → flexión de dedos (21 landmarks por mano)
 *
 * Usa filtro EMA (Exponential Moving Average) para suavizar movimientos.
 */
public class PoseToArmMapper {

    private static final String TAG = "PoseToArmMapper";

    // === Índices de landmarks de MediaPipe POSE (33 landmarks) ===
    private static final int LEFT_SHOULDER = 11;
    private static final int RIGHT_SHOULDER = 12;
    private static final int LEFT_ELBOW = 13;
    private static final int RIGHT_ELBOW = 14;
    private static final int LEFT_WRIST = 15;
    private static final int RIGHT_WRIST = 16;

    // === Índices de landmarks de MediaPipe HAND (21 landmarks) ===
    private static final int WRIST = 0;
    // Pulgar
    private static final int THUMB_CMC = 1;
    private static final int THUMB_MCP = 2;
    private static final int THUMB_IP = 3;
    private static final int THUMB_TIP = 4;
    // Índice
    private static final int INDEX_MCP = 5;
    private static final int INDEX_PIP = 6;
    private static final int INDEX_DIP = 7;
    private static final int INDEX_TIP = 8;
    // Medio
    private static final int MIDDLE_MCP = 9;
    private static final int MIDDLE_PIP = 10;
    private static final int MIDDLE_DIP = 11;
    private static final int MIDDLE_TIP = 12;
    // Anular
    private static final int RING_MCP = 13;
    private static final int RING_PIP = 14;
    private static final int RING_DIP = 15;
    private static final int RING_TIP = 16;
    // Meñique
    private static final int PINKY_MCP = 17;
    private static final int PINKY_PIP = 18;
    private static final int PINKY_DIP = 19;
    private static final int PINKY_TIP = 20;

    // === Suavizado EMA ===
    private static final float ARM_SMOOTH_ALPHA = 0.35f;  // Brazos más suaves
    private static final float FINGER_SMOOTH_ALPHA = 0.5f; // Dedos más responsivos

    private final Map<String, Float> previousValues = new HashMap<>();

    // Referencia al renderer 3D
    private final ArmHandRenderObj renderer;
    private JaguarRenderObj jaguarRenderer;

    public PoseToArmMapper(ArmHandRenderObj renderer) {
        this.renderer = renderer;
    }

    public void setJaguarRenderer(JaguarRenderObj jaguarRenderer) {
        this.jaguarRenderer = jaguarRenderer;
    }

    // ================================================================
    // BRAZOS — desde PoseLandmarker
    // ================================================================

    /**
     * Procesa landmarks de pose para mover los brazos.
     */
    public void mapPoseToArms(PoseLandmarkerResult result) {
        if (result == null || result.landmarks().isEmpty()) {
            return;
        }

        List<NormalizedLandmark> landmarks = result.landmarks().get(0);
        if (landmarks.size() < 33) {
            return;
        }

        try {
            // === BRAZO DERECHO ===
            // Brazo superior: ángulo del hombro al codo
            float rShoulderToElbowZ = calcAngleZ(
                    landmarks.get(RIGHT_SHOULDER), landmarks.get(RIGHT_ELBOW));
            float rShoulderToElbowX = calcAngleX(
                    landmarks.get(RIGHT_SHOULDER), landmarks.get(RIGHT_ELBOW));

            float smoothRSupZ = smooth("R_sup_Z", rShoulderToElbowZ, ARM_SMOOTH_ALPHA);
            float smoothRSupX = smooth("R_sup_X", rShoulderToElbowX, ARM_SMOOTH_ALPHA);
            renderer.setArmRotation("R", "brazo_superior", smoothRSupX, 0, smoothRSupZ);

            // Antebrazo: ángulo del codo a la muñeca (relativo al brazo superior)
            float rElbowToWristZ = calcAngleZ(
                    landmarks.get(RIGHT_ELBOW), landmarks.get(RIGHT_WRIST));
            float rForearmZ = rElbowToWristZ - rShoulderToElbowZ; // Relativo

            float smoothRForeZ = smooth("R_fore_Z", rForearmZ, ARM_SMOOTH_ALPHA);
            renderer.setArmRotation("R", "antebrazo", 0, 0, smoothRForeZ);

            // === BRAZO IZQUIERDO ===
            float lShoulderToElbowZ = calcAngleZ(
                    landmarks.get(LEFT_SHOULDER), landmarks.get(LEFT_ELBOW));
            float lShoulderToElbowX = calcAngleX(
                    landmarks.get(LEFT_SHOULDER), landmarks.get(LEFT_ELBOW));

            float smoothLSupZ = smooth("L_sup_Z", lShoulderToElbowZ, ARM_SMOOTH_ALPHA);
            float smoothLSupX = smooth("L_sup_X", lShoulderToElbowX, ARM_SMOOTH_ALPHA);
            renderer.setArmRotation("L", "brazo_superior", smoothLSupX, 0, smoothLSupZ);

            float lElbowToWristZ = calcAngleZ(
                    landmarks.get(LEFT_ELBOW), landmarks.get(LEFT_WRIST));
            float lForearmZ = lElbowToWristZ - lShoulderToElbowZ;

            float smoothLForeZ = smooth("L_fore_Z", lForearmZ, ARM_SMOOTH_ALPHA);
            renderer.setArmRotation("L", "antebrazo", 0, 0, smoothLForeZ);

            // === JAGUAR ===
            // Calculate a torso angle (e.g. angle between shoulders) to rotate the jaguar
            if (jaguarRenderer != null) {
                // Shoulders are relatively horizontal, so dx is large, dy is small.
                // calcAngleZ will give an angle. Let's calculate the lean.
                float dx = landmarks.get(RIGHT_SHOULDER).x() - landmarks.get(LEFT_SHOULDER).x();
                float dy = landmarks.get(RIGHT_SHOULDER).y() - landmarks.get(LEFT_SHOULDER).y();
                float leanAngleZ = (float) Math.toDegrees(Math.atan2(dy, dx));
                
                // Let's also get a Y rotation (turning left/right) based on shoulder depth (Z)
                float dz = landmarks.get(RIGHT_SHOULDER).z() - landmarks.get(LEFT_SHOULDER).z();
                float turnAngleY = (float) Math.toDegrees(Math.atan2(dz, dx));

                float smoothJaguarZ = smooth("jaguar_Z", leanAngleZ, ARM_SMOOTH_ALPHA);
                float smoothJaguarY = smooth("jaguar_Y", turnAngleY, ARM_SMOOTH_ALPHA);

                // Rotate jaguar: lean maps to Z, turning maps to Y. Apply offset to fix upside-down issue.
                // Depending on the model, we may need to add 180 to X or Z.
                jaguarRenderer.setJaguarRotation(180, smoothJaguarY, -smoothJaguarZ);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error mapping pose to arms/jaguar: " + e.getMessage());
        }
    }

    // ================================================================
    // DEDOS — desde HandLandmarker
    // ================================================================

    /**
     * Procesa landmarks de manos para mover los dedos.
     * HandLandmarker puede detectar 0, 1 o 2 manos.
     */
    public void mapHandsToFingers(HandLandmarkerResult result) {
        if (result == null || result.landmarks().isEmpty()) {
            return;
        }

        for (int i = 0; i < result.landmarks().size(); i++) {
            List<NormalizedLandmark> handLandmarks = result.landmarks().get(i);

            // Determinar si es mano derecha o izquierda
            // HandLandmarker.handedness() nos da la clasificación
            String side = "R"; // Default
            if (result.handednesses() != null && i < result.handednesses().size()
                    && !result.handednesses().get(i).isEmpty()) {
                String label = result.handednesses().get(i).get(0).categoryName();
                // MediaPipe reporta "Left" o "Right" desde la perspectiva de la cámara
                // Con cámara frontal, "Right" en la imagen es la mano izquierda real
                side = label.equalsIgnoreCase("Right") ? "L" : "R";
            }

            processFingers(side, handLandmarks);
        }
    }

    /**
     * Procesa los 5 dedos de una mano.
     */
    private void processFingers(String side, List<NormalizedLandmark> lm) {
        if (lm.size() < 21) return;

        try {
            // Pulgar — usa CMC, MCP, IP, TIP
            float thumbFlex = getFingerFlexion(lm, THUMB_CMC, THUMB_MCP, THUMB_IP, THUMB_TIP);
            float smoothThumb = smooth(side + "_pulgar", thumbFlex, FINGER_SMOOTH_ALPHA);
            renderer.setFingerMovement(side, "pulgar", smoothThumb);

            // Índice — usa MCP, PIP, DIP, TIP
            float indexFlex = getFingerFlexion(lm, INDEX_MCP, INDEX_PIP, INDEX_DIP, INDEX_TIP);
            float smoothIndex = smooth(side + "_indice", indexFlex, FINGER_SMOOTH_ALPHA);
            renderer.setFingerMovement(side, "indice", smoothIndex);

            // Medio
            float middleFlex = getFingerFlexion(lm, MIDDLE_MCP, MIDDLE_PIP, MIDDLE_DIP, MIDDLE_TIP);
            float smoothMiddle = smooth(side + "_medio", middleFlex, FINGER_SMOOTH_ALPHA);
            renderer.setFingerMovement(side, "medio", smoothMiddle);

            // Anular
            float ringFlex = getFingerFlexion(lm, RING_MCP, RING_PIP, RING_DIP, RING_TIP);
            float smoothRing = smooth(side + "_anular", ringFlex, FINGER_SMOOTH_ALPHA);
            renderer.setFingerMovement(side, "anular", smoothRing);

            // Meñique
            float pinkyFlex = getFingerFlexion(lm, PINKY_MCP, PINKY_PIP, PINKY_DIP, PINKY_TIP);
            float smoothPinky = smooth(side + "_menique", pinkyFlex, FINGER_SMOOTH_ALPHA);
            renderer.setFingerMovement(side, "menique", smoothPinky);

        } catch (Exception e) {
            Log.e(TAG, "Error processing fingers for side " + side + ": " + e.getMessage());
        }
    }

    /**
     * Calcula el porcentaje de flexión de un dedo (0 = extendido, 1 = cerrado).
     * Usa la misma lógica de ángulos entre vectores del proyecto original.
     *
     * Se basa en el ángulo entre:
     *   Vector 1: base → articulación media
     *   Vector 2: articulación media → punta
     *
     * Un dedo extendido tiene ~180° entre estos vectores.
     * Un dedo cerrado tiene ~0-60°.
     */
    private float getFingerFlexion(List<NormalizedLandmark> lm,
                                    int baseIdx, int midIdx1, int midIdx2, int tipIdx) {
        // Vector de base a articulación media
        float[] vec1 = calculateVector(lm.get(baseIdx), lm.get(midIdx1));
        // Vector de articulación media a punta
        float[] vec2 = calculateVector(lm.get(midIdx2), lm.get(tipIdx));

        float angle = calculateAngle(vec1, vec2);

        // Convertir ángulo a porcentaje de flexión
        // ~180° = extendido (0%), ~0° = cerrado (100%)
        float flexion = 1.0f - (angle / 180.0f);
        return Math.max(0f, Math.min(1f, flexion));
    }

    // ================================================================
    // UTILIDADES MATEMÁTICAS
    // ================================================================

    /**
     * Calcula el ángulo entre dos landmarks en el plano frontal (eje Z).
     * Retorna grados, donde 0 = vertical hacia abajo.
     */
    private float calcAngleZ(NormalizedLandmark from, NormalizedLandmark to) {
        // Invertir dx para lograr el efecto espejo (mirror)
        float dx = -(to.x() - from.x());
        float dy = to.y() - from.y();
        return (float) Math.toDegrees(Math.atan2(dx, dy));
    }

    /**
     * Calcula el ángulo de profundidad (eje X) entre dos landmarks.
     */
    private float calcAngleX(NormalizedLandmark from, NormalizedLandmark to) {
        float dy = to.y() - from.y();
        float dz = to.z() - from.z();
        return (float) Math.toDegrees(Math.atan2(dz, Math.abs(dy))) * 0.5f;
    }

    /**
     * Calcula vector 3D entre dos landmarks.
     */
    private float[] calculateVector(NormalizedLandmark from, NormalizedLandmark to) {
        return new float[]{
                to.x() - from.x(),
                to.y() - from.y(),
                to.z() - from.z()
        };
    }

    /**
     * Calcula el ángulo entre dos vectores 3D usando producto punto y arcocoseno.
     */
    private float calculateAngle(float[] vec1, float[] vec2) {
        float dot = vec1[0] * vec2[0] + vec1[1] * vec2[1] + vec1[2] * vec2[2];
        float mag1 = (float) Math.sqrt(vec1[0] * vec1[0] + vec1[1] * vec1[1] + vec1[2] * vec1[2]);
        float mag2 = (float) Math.sqrt(vec2[0] * vec2[0] + vec2[1] * vec2[1] + vec2[2] * vec2[2]);

        if (mag1 == 0 || mag2 == 0) return 0;

        float cosAngle = dot / (mag1 * mag2);
        cosAngle = Math.max(-1f, Math.min(1f, cosAngle)); // Clamp por errores de punto flotante
        return (float) Math.toDegrees(Math.acos(cosAngle));
    }

    /**
     * Filtro EMA: smoothed = alpha * new + (1-alpha) * previous
     */
    private float smooth(String key, float newValue, float alpha) {
        Float previous = previousValues.get(key);
        if (previous == null) {
            previousValues.put(key, newValue);
            return newValue;
        }
        float smoothed = alpha * newValue + (1f - alpha) * previous;
        previousValues.put(key, smoothed);
        return smoothed;
    }
}
