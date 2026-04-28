package upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04;

import android.content.Context;
import android.content.res.Configuration;
import android.util.Log;
import android.view.MotionEvent;

import org.rajawali3d.Object3D;
import org.rajawali3d.lights.DirectionalLight;
import org.rajawali3d.loader.LoaderOBJ;
import org.rajawali3d.loader.ParsingException;
import org.rajawali3d.materials.Material;
import org.rajawali3d.materials.methods.DiffuseMethod;
import org.rajawali3d.materials.textures.ATexture;
import org.rajawali3d.materials.textures.Texture;
import org.rajawali3d.math.vector.Vector3;
import org.rajawali3d.renderer.Renderer;

import java.util.HashMap;

/**
 * Renderer 3D de dos brazos robóticos con manos articuladas.
 *
 * Jerarquía por brazo:
 *   brazo_superior → antebrazo → muneca_palma
 *     → pulgar (metacarpo → proximal → media → distal)
 *     → indice (proximal → media → distal)
 *     → medio (proximal → media → distal)
 *     → anular (proximal → media → distal)
 *     → menique (proximal → media → distal)
 *
 * El brazo izquierdo es un espejo del derecho (scaleX = -1).
 */
public class ArmHandRenderObj extends Renderer {

    private static final String TAG = "ArmHandRenderer";
    public Context context;

    // Mapa de partes: "R_brazo_superior", "L_indice_proximal", etc.
    private final HashMap<String, Object3D> parts = new HashMap<>();

    // Rotaciones máximas para los dedos (grados)
    private static final float MAX_FINGER_ROTATION = 90f;
    private static final float MAX_THUMB_ROTATION = 80f;

    // Flag para saber si la escena se inicializó correctamente
    private boolean sceneInitialized = false;

    // Orientación actual del dispositivo
    private boolean isLandscape = false;

    public ArmHandRenderObj(Context context) {
        super(context);
        this.context = context;
        setFrameRate(60);
        // Detectar orientación inicial
        isLandscape = (context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE);
    }

    @Override
    protected void initScene() {
        Log.d(TAG, "=== Inicializando escena 3D ===");

        // === ILUMINACIÓN ===
        DirectionalLight keyLight = new DirectionalLight(-8, 10, 2);
        keyLight.setPower(2.5f);
        getCurrentScene().addLight(keyLight);

        DirectionalLight fillLight = new DirectionalLight(8, 5, -3);
        fillLight.setPower(1.5f);
        getCurrentScene().addLight(fillLight);

        DirectionalLight backLight = new DirectionalLight(0, -5, -8);
        backLight.setPower(0.8f);
        getCurrentScene().addLight(backLight);

        // Luz extra desde el frente para asegurar visibilidad
        DirectionalLight frontLight = new DirectionalLight(0, 0, 10);
        frontLight.setPower(1.2f);
        getCurrentScene().addLight(frontLight);

        // === FONDO TRANSPARENTE ===
        getCurrentScene().setBackgroundColor(0.0f, 0.0f, 0.0f, 0.0f);

        // === MATERIALES ===
        Material armMaterial = createMaterial(0xFF3A7BD5); // Azul robótico
        Material handMaterial = createMaterialWithTexture();

        try {
            // === BRAZO DERECHO ===
            buildArm("R", armMaterial, handMaterial, 1.0f, 2.5f);
            Log.d(TAG, "Brazo derecho construido correctamente");

            // === BRAZO IZQUIERDO (espejado) ===
            buildArm("L", armMaterial, handMaterial, -1.0f, -2.5f);
            Log.d(TAG, "Brazo izquierdo construido correctamente");

            // === SKYBOX (opcional — no bloquea si falla) ===
            try {
                getCurrentScene().setSkybox(
                        R.drawable.posx, R.drawable.negx,
                        R.drawable.posy, R.drawable.negy,
                        R.drawable.posz, R.drawable.negz
                );
                Log.d(TAG, "Skybox cargado correctamente");
            } catch (Exception texEx) {
                Log.w(TAG, "Skybox no disponible, usando fondo sólido: " + texEx.toString());
                // No es fatal — el fondo sólido se usará
            }

            sceneInitialized = true;
            Log.d(TAG, "=== Escena 3D inicializada exitosamente ===");
            Log.d(TAG, "Total de partes cargadas: " + parts.size());

        } catch (ParsingException e) {
            Log.e(TAG, "Error parseando modelo OBJ: " + e.toString());
        }

        // Configurar cámara según la orientación actual
        updateCameraForOrientation();
    }

    /**
     * Ajusta la posición de la cámara según la orientación del dispositivo.
     */
    private void updateCameraForOrientation() {
        if (isLandscape) {
            // En landscape, alejar más la cámara y ajustar lookAt
            getCurrentCamera().setPosition(0, 0, 25);
            getCurrentCamera().setLookAt(0, -2, 0);
            Log.d(TAG, "Cámara ajustada para LANDSCAPE");
        } else {
            // En portrait, cámara más cerca
            getCurrentCamera().setPosition(0, 0, 20);
            getCurrentCamera().setLookAt(0, -3, 0);
            Log.d(TAG, "Cámara ajustada para PORTRAIT");
        }
    }

    /**
     * Llamado desde MainActivity cuando cambia la orientación del dispositivo.
     */
    public void onOrientationChanged(boolean landscape) {
        this.isLandscape = landscape;
        if (sceneInitialized) {
            updateCameraForOrientation();
        }
    }

    /**
     * Construye un brazo completo (brazo_superior + antebrazo + mano + dedos).
     *
     * @param side "R" o "L"
     * @param armMat Material para brazo/antebrazo
     * @param handMat Material para la mano
     * @param mirrorX 1.0 para derecho, -1.0 para izquierdo (espejo)
     * @param posX Posición X del brazo en la escena
     */
    private void buildArm(String side, Material armMat, Material handMat, float mirrorX, float posX)
            throws ParsingException {

        // --- Brazo superior ---
        Object3D brazoSup = loadObj(R.raw.brazo_superior);
        brazoSup.setMaterial(armMat);
        brazoSup.setPosition(posX, 5.0, 0);
        brazoSup.setScale(mirrorX * 1.0, 1.0, 1.0);
        getCurrentScene().addChild(brazoSup);
        parts.put(side + "_brazo_superior", brazoSup);

        // --- Antebrazo (hijo del brazo superior) ---
        Object3D antebrazo = loadObj(R.raw.antebrazo);
        antebrazo.setMaterial(armMat);
        antebrazo.setPosition(0, -5.0, 0); // Posición relativa al padre (final del brazo sup)
        brazoSup.addChild(antebrazo);
        parts.put(side + "_antebrazo", antebrazo);

        // --- Muñeca/Palma (hijo del antebrazo) ---
        Object3D palma = loadObj(R.raw.muneca_palma);
        palma.setMaterial(handMat);
        palma.setScale(0.8);
        palma.setPosition(0, -4.0, 0); // Al final del antebrazo
        antebrazo.addChild(palma);
        parts.put(side + "_muneca_palma", palma);

        // --- PULGAR ---
        Object3D pulgarMeta = loadObj(R.raw.pulgar_metacarpo_final);
        pulgarMeta.setMaterial(handMat);
        pulgarMeta.setScale(0.8);
        palma.addChild(pulgarMeta);
        parts.put(side + "_pulgar_metacarpo", pulgarMeta);

        Object3D pulgarProx = loadObj(R.raw.pulgar_proximal_final);
        pulgarProx.setMaterial(handMat);
        pulgarProx.setScale(0.8);
        pulgarMeta.addChild(pulgarProx);
        parts.put(side + "_pulgar_proximal", pulgarProx);

        Object3D pulgarMedia = loadObj(R.raw.pulgar_media_final);
        pulgarMedia.setMaterial(handMat);
        pulgarMedia.setScale(0.8);
        pulgarProx.addChild(pulgarMedia);
        parts.put(side + "_pulgar_media", pulgarMedia);

        Object3D pulgarDistal = loadObj(R.raw.pulgar_distal_final);
        pulgarDistal.setMaterial(handMat);
        pulgarDistal.setScale(0.8);
        pulgarMedia.addChild(pulgarDistal);
        parts.put(side + "_pulgar_distal", pulgarDistal);

        // --- ÍNDICE ---
        buildFingerChain(side, "indice", palma, handMat,
                R.raw.indice_proximal, R.raw.indice_media, R.raw.indice_distal);

        // --- MEDIO ---
        buildFingerChain(side, "medio", palma, handMat,
                R.raw.medio_proximal, R.raw.medio_media, R.raw.medio_distal);

        // --- ANULAR ---
        buildFingerChain(side, "anular", palma, handMat,
                R.raw.anular_proximal, R.raw.anular_media, R.raw.anular_distal);

        // --- MEÑIQUE ---
        buildFingerChain(side, "menique", palma, handMat,
                R.raw.menique_proximal, R.raw.menique_media, R.raw.menique_distal);
    }

    /**
     * Construye la cadena de falanges de un dedo (proximal → media → distal).
     */
    private void buildFingerChain(String side, String finger, Object3D parent, Material mat,
                                   int proximalRes, int mediaRes, int distalRes) throws ParsingException {
        Object3D proximal = loadObj(proximalRes);
        proximal.setMaterial(mat);
        proximal.setScale(0.8);
        parent.addChild(proximal);
        parts.put(side + "_" + finger + "_proximal", proximal);

        Object3D media = loadObj(mediaRes);
        media.setMaterial(mat);
        media.setScale(0.8);
        proximal.addChild(media);
        parts.put(side + "_" + finger + "_media", media);

        Object3D distal = loadObj(distalRes);
        distal.setMaterial(mat);
        distal.setScale(0.8);
        media.addChild(distal);
        parts.put(side + "_" + finger + "_distal", distal);
    }

    /**
     * Carga un OBJ desde res/raw.
     */
    private Object3D loadObj(int resourceId) throws ParsingException {
        LoaderOBJ loader = new LoaderOBJ(
                getContext().getResources(), getTextureManager(), resourceId);
        loader.parse();
        return loader.getParsedObject();
    }

    /**
     * Crea un material con color sólido y lighting.
     */
    private Material createMaterial(int color) {
        Material mat = new Material();
        mat.enableLighting(true);
        mat.setDiffuseMethod(new DiffuseMethod.Lambert());
        mat.setColorInfluence(1);
        mat.setColor(color);
        return mat;
    }

    /**
     * Crea un material con la textura existente.
     */
    private Material createMaterialWithTexture() {
        Material mat = new Material();
        mat.enableLighting(true);
        mat.setDiffuseMethod(new DiffuseMethod.Lambert());
        mat.setColorInfluence(0);
        try {
            Texture tex = new Texture("ArmTexture", R.drawable.blue_texture2);
            mat.addTexture(tex);
        } catch (ATexture.TextureException e) {
            Log.e(TAG, "Error cargando textura, usando color fallback: " + e.toString());
            mat.setColorInfluence(1);
            mat.setColor(0xFF4A90D9); // Azul metálico
        }
        return mat;
    }

    // ================================================================
    // MÉTODOS PÚBLICOS — llamados desde PoseToArmMapper
    // ================================================================

    /**
     * Rota un segmento del brazo (brazo_superior o antebrazo).
     *
     * @param side "R" o "L"
     * @param segment "brazo_superior" o "antebrazo"
     * @param angleX Rotación en eje X (grados)
     * @param angleY Rotación en eje Y (grados)
     * @param angleZ Rotación en eje Z (grados)
     */
    public void setArmRotation(String side, String segment, float angleX, float angleY, float angleZ) {
        Object3D part = parts.get(side + "_" + segment);
        if (part != null) {
            part.setRotation(angleX, angleY, angleZ);
        }
    }

    /**
     * Mueve un dedo basado en un porcentaje de flexión (0 = abierto, 1 = cerrado).
     * Reutiliza la lógica del RenderObj original.
     *
     * @param side "R" o "L"
     * @param finger "indice", "medio", "anular", "menique", "pulgar"
     * @param percentage 0.0 (abierto) a 1.0 (cerrado)
     */
    public void setFingerMovement(String side, String finger, float percentage) {
        percentage = Math.max(0f, Math.min(1f, percentage));

        if (finger.equals("pulgar")) {
            // El pulgar rota en Y (abducción) y X (flexión)
            float yRot = percentage * MAX_THUMB_ROTATION;
            float xRot = percentage * MAX_THUMB_ROTATION * 0.5f;

            Object3D meta = parts.get(side + "_pulgar_metacarpo");
            Object3D prox = parts.get(side + "_pulgar_proximal");
            Object3D media = parts.get(side + "_pulgar_media");
            Object3D distal = parts.get(side + "_pulgar_distal");

            if (meta != null) meta.setRotation(xRot * 0.3f, yRot * 0.4f, 0);
            if (prox != null) prox.setRotation(xRot * 0.5f, yRot * 0.3f, 0);
            if (media != null) media.setRotation(xRot * 0.7f, yRot * 0.2f, 0);
            if (distal != null) distal.setRotation(xRot * 0.5f, yRot * 0.1f, 0);
        } else {
            // Dedos normales rotan en Z (flexión) y X (ligera curvatura)
            float zRot = percentage * MAX_FINGER_ROTATION;
            float xRot = percentage * MAX_FINGER_ROTATION * 0.3f;

            Object3D prox = parts.get(side + "_" + finger + "_proximal");
            Object3D media = parts.get(side + "_" + finger + "_media");
            Object3D distal = parts.get(side + "_" + finger + "_distal");

            if (prox != null) prox.setRotation(xRot * 0.3f, 0, zRot * 0.4f);
            if (media != null) media.setRotation(xRot * 0.5f, 0, zRot * 0.6f);
            if (distal != null) distal.setRotation(xRot * 0.4f, 0, zRot * 0.5f);
        }
    }

    /**
     * Rota la muñeca/palma directamente.
     *
     * @param side "R" o "L"
     * @param angleX Rotación en eje X
     * @param angleY Rotación en eje Y
     * @param angleZ Rotación en eje Z
     */
    public void setWristRotation(String side, float angleX, float angleY, float angleZ) {
        Object3D palma = parts.get(side + "_muneca_palma");
        if (palma != null) {
            palma.setRotation(angleX, angleY, angleZ);
        }
    }

    /**
     * Retorna si la escena fue inicializada correctamente.
     */
    public boolean isSceneInitialized() {
        return sceneInitialized;
    }

    @Override
    public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep,
                                  float yOffsetStep, int xPixelOffset, int yPixelOffset) {
    }

    @Override
    public void onTouchEvent(MotionEvent event) {
    }

    @Override
    public void onRender(final long elapsedTime, final double deltaTime) {
        super.onRender(elapsedTime, deltaTime);
    }
}
