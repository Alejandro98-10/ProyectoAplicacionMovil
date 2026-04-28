package upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.core.Delegate;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;

import org.rajawali3d.view.SurfaceView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * MainActivity — Brazos Robóticos con Manos Articuladas.
 *
 * Flujo:
 * 1. CameraX captura frames de la cámara frontal
 * 2. Cada frame se envía a DOS detectores en paralelo:
 * a) PoseLandmarker → detecta 33 landmarks del cuerpo → rotación de brazos
 * b) HandLandmarker → detecta 21 landmarks por mano → flexión de dedos
 * 3. PoseToArmMapper convierte los resultados a rotaciones 3D
 * 4. ArmHandRenderObj aplica las rotaciones al modelo Rajawali
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final int CAMERA_PERMISSION_CODE = 100;
    private static final String POSE_MODEL = "pose_landmarker_lite.task";
    private static final String HAND_MODEL = "hand_landmarker.task";

    // CameraX
    private PreviewView previewView;
    private ExecutorService cameraExecutor;

    // MediaPipe — Dos detectores
    private PoseLandmarker poseLandmarker;
    private HandLandmarker handLandmarker;

    // 3D Renderers
    private ArmHandRenderObj armRenderer;
    private JaguarRenderObj jaguarRenderer;
    private SurfaceView surfaceViewArms;
    private SurfaceView surfaceViewJaguar;

    // Overlay
    private PoseOverlayView poseOverlay;

    // Mapper
    private PoseToArmMapper armMapper;

    // Timestamps para LIVE_STREAM (cada detector necesita su propio timestamp)
    private long lastPoseTimestamp = 0;
    private long lastHandTimestamp = 0;

    // Log throttling para HandLandmarker
    private int handResultCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Inicializar vistas
        previewView = findViewById(R.id.camera_preview);
        surfaceViewJaguar = findViewById(R.id.gl_surface_view_jaguar);
        surfaceViewArms = findViewById(R.id.gl_surface_view_arms);
        poseOverlay = findViewById(R.id.pose_overlay);

        // Inicializar renderers 3D
        armRenderer = new ArmHandRenderObj(this);
        jaguarRenderer = new JaguarRenderObj(this);

        // Configurar SurfaceView del Jaguar (arriba)
        surfaceViewJaguar.setZOrderOnTop(true);
        surfaceViewJaguar.getHolder().setFormat(android.graphics.PixelFormat.TRANSPARENT);
        surfaceViewJaguar.setSurfaceRenderer(jaguarRenderer);

        // Configurar SurfaceView de los Brazos Robóticos (abajo, sobrepuesto)
        surfaceViewArms.setZOrderOnTop(true);
        surfaceViewArms.getHolder().setFormat(android.graphics.PixelFormat.TRANSPARENT);
        surfaceViewArms.setSurfaceRenderer(armRenderer);

        // Traer el overlay de Pose al frente para que se dibuje SOBRE los brazos 3D
        poseOverlay.bringToFront();

        // Inicializar mapper
        armMapper = new PoseToArmMapper(armRenderer);
        armMapper.setJaguarRenderer(jaguarRenderer);

        // Botón de autores
        ImageButton btnAbrirDialogo = findViewById(R.id.btnAbrirDialogo);
        btnAbrirDialogo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mostrarDialogo();
            }
        });

        // Executor para procesamiento de cámara en background
        cameraExecutor = Executors.newSingleThreadExecutor();

        // Inicializar ambos detectores de MediaPipe
        setupPoseLandmarker();
        setupHandLandmarker();

        // Verificar y solicitar permiso de cámara
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[] { Manifest.permission.CAMERA },
                    CAMERA_PERMISSION_CODE);
        }
    }

    /**
     * Inicializa MediaPipe PoseLandmarker en modo LIVE_STREAM.
     * Detecta 33 landmarks del cuerpo para la rotación de los brazos.
     */
    private void setupPoseLandmarker() {
        try {
            BaseOptions baseOptions = BaseOptions.builder()
                    .setModelAssetPath(POSE_MODEL)
                    .setDelegate(Delegate.GPU)
                    .build();

            PoseLandmarker.PoseLandmarkerOptions options = PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumPoses(1)
                    .setMinPoseDetectionConfidence(0.5f)
                    .setMinPosePresenceConfidence(0.5f)
                    .setMinTrackingConfidence(0.5f)
                    .setResultListener(this::onPoseResult)
                    .setErrorListener(e -> Log.e(TAG, "Pose error: " + e.getMessage(), e))
                    .build();

            poseLandmarker = PoseLandmarker.createFromOptions(this, options);
            Log.d(TAG, "PoseLandmarker inicializado (GPU)");

        } catch (Exception e) {
            Log.w(TAG, "GPU failed for Pose, trying CPU: " + e.getMessage());
            try {
                BaseOptions baseOptions = BaseOptions.builder()
                        .setModelAssetPath(POSE_MODEL)
                        .setDelegate(Delegate.CPU)
                        .build();

                PoseLandmarker.PoseLandmarkerOptions options = PoseLandmarker.PoseLandmarkerOptions.builder()
                        .setBaseOptions(baseOptions)
                        .setRunningMode(RunningMode.LIVE_STREAM)
                        .setNumPoses(1)
                        .setMinPoseDetectionConfidence(0.5f)
                        .setMinPosePresenceConfidence(0.5f)
                        .setMinTrackingConfidence(0.5f)
                        .setResultListener(this::onPoseResult)
                        .setErrorListener(ex -> Log.e(TAG, "Pose error (CPU): " + ex.getMessage(), ex))
                        .build();

                poseLandmarker = PoseLandmarker.createFromOptions(this, options);
                Log.d(TAG, "PoseLandmarker inicializado (CPU fallback)");
            } catch (Exception ex) {
                Log.e(TAG, "Error fatal PoseLandmarker: " + ex.getMessage());
                Toast.makeText(this, "Error inicializando detección de pose", Toast.LENGTH_LONG).show();
            }
        }
    }

    /**
     * Inicializa MediaPipe HandLandmarker en modo LIVE_STREAM.
     * Detecta 21 landmarks por mano para la flexión de dedos.
     */
    private void setupHandLandmarker() {
        try {
            BaseOptions baseOptions = BaseOptions.builder()
                    .setModelAssetPath(HAND_MODEL)
                    .setDelegate(Delegate.GPU)
                    .build();

            HandLandmarker.HandLandmarkerOptions options = HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumHands(2)
                    .setMinHandDetectionConfidence(0.5f)
                    .setMinHandPresenceConfidence(0.5f)
                    .setMinTrackingConfidence(0.5f)
                    .setResultListener(this::onHandResult)
                    .setErrorListener(e -> Log.e(TAG, "Hand error: " + e.getMessage(), e))
                    .build();

            handLandmarker = HandLandmarker.createFromOptions(this, options);
            Log.d(TAG, "HandLandmarker inicializado (GPU)");

        } catch (Exception e) {
            Log.w(TAG, "GPU failed for Hand, trying CPU: " + e.getMessage());
            try {
                BaseOptions baseOptions = BaseOptions.builder()
                        .setModelAssetPath(HAND_MODEL)
                        .setDelegate(Delegate.CPU)
                        .build();

                HandLandmarker.HandLandmarkerOptions options = HandLandmarker.HandLandmarkerOptions.builder()
                        .setBaseOptions(baseOptions)
                        .setRunningMode(RunningMode.LIVE_STREAM)
                        .setNumHands(2)
                        .setMinHandDetectionConfidence(0.5f)
                        .setMinHandPresenceConfidence(0.5f)
                        .setMinTrackingConfidence(0.5f)
                        .setResultListener(this::onHandResult)
                        .setErrorListener(ex -> Log.e(TAG, "Hand error (CPU): " + ex.getMessage(), ex))
                        .build();

                handLandmarker = HandLandmarker.createFromOptions(this, options);
                Log.d(TAG, "HandLandmarker inicializado (CPU fallback)");
            } catch (Exception ex) {
                Log.e(TAG, "Error fatal HandLandmarker: " + ex.getMessage());
                Toast.makeText(this, "Error inicializando detección de manos", Toast.LENGTH_LONG).show();
            }
        }
    }

    /**
     * Callback de resultados del PoseLandmarker.
     */
    private void onPoseResult(PoseLandmarkerResult result, MPImage input) {
        // Actualizar overlay en UI thread
        runOnUiThread(() -> {
            if (result != null && !result.landmarks().isEmpty()) {
                poseOverlay.setResults(result,
                        input.getWidth(), input.getHeight());
            } else {
                poseOverlay.clear();
            }
        });

        // Mapear pose → rotación de brazos
        if (armMapper != null) {
            armMapper.mapPoseToArms(result);
        }
    }

    /**
     * Callback de resultados del HandLandmarker.
     */
    private void onHandResult(HandLandmarkerResult result, MPImage input) {
        // Actualizar overlay visual de manos en UI thread
        runOnUiThread(() -> {
            if (result != null && !result.landmarks().isEmpty()) {
                poseOverlay.setHandResults(result);
            } else {
                poseOverlay.clearHands();
            }
        });

        // Log para confirmar que el HandLandmarker está funcionando
        handResultCount++;
        if (handResultCount % 30 == 1) { // Log cada 30 frames para no saturar
            if (result != null && !result.landmarks().isEmpty()) {
                Log.d(TAG, "HandLandmarker activo — Manos detectadas: " + result.landmarks().size());
            } else {
                Log.d(TAG, "HandLandmarker activo — Sin manos detectadas en este frame");
            }
        }

        // Mapear manos → flexión de dedos
        if (armMapper != null) {
            armMapper.mapHandsToFingers(result);
        }
    }

    /**
     * Maneja cambios de orientación del dispositivo.
     * Se llama gracias a android:configChanges en el Manifest.
     */
    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        boolean isLandscape = (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE);
        Log.d(TAG, "Orientación cambiada: " + (isLandscape ? "LANDSCAPE" : "PORTRAIT"));

        // Notificar al renderer para ajustar la cámara 3D
        if (armRenderer != null) {
            armRenderer.onOrientationChanged(isLandscape);
        }
        if (jaguarRenderer != null) {
            jaguarRenderer.onOrientationChanged(isLandscape);
        }
    }

    /**
     * Inicia CameraX con la cámara frontal.
     */
    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                // Preview
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                // Image Analysis para enviar frames a ambos detectores
                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();

                imageAnalysis.setAnalyzer(cameraExecutor, this::analyzeImage);

                // Usar cámara frontal
                CameraSelector cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;

                // Desligar cualquier uso anterior de la cámara
                cameraProvider.unbindAll();

                // Ligar cámara al lifecycle
                cameraProvider.bindToLifecycle(
                        this, cameraSelector, preview, imageAnalysis);

                Log.d(TAG, "Cámara iniciada correctamente");

            } catch (Exception e) {
                Log.e(TAG, "Error iniciando cámara: " + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    /**
     * Analiza cada frame de la cámara y lo envía a AMBOS detectores.
     */
    private void analyzeImage(@NonNull ImageProxy imageProxy) {
        try {
            android.graphics.Bitmap bitmap = imageProxy.toBitmap();
            if (bitmap == null) {
                imageProxy.close();
                return;
            }

            // Corregir rotación del sensor de la cámara.
            // toBitmap() devuelve la imagen en la orientación nativa del sensor
            // (generalmente landscape), sin aplicar la rotación del dispositivo.
            // Sin esta corrección, cuando el teléfono está en portrait, MediaPipe
            // procesa una imagen girada 90° y los ángulos del modelo salen invertidos.
            int rotation = imageProxy.getImageInfo().getRotationDegrees();
            if (rotation != 0) {
                android.graphics.Matrix matrix = new android.graphics.Matrix();
                matrix.postRotate(rotation);
                android.graphics.Bitmap rotated = android.graphics.Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                if (rotated != bitmap) {
                    bitmap.recycle();
                }
                bitmap = rotated;
            }

            long currentTime = System.currentTimeMillis();

            // Enviar a PoseLandmarker
            if (poseLandmarker != null) {
                long poseTs = currentTime;
                if (poseTs <= lastPoseTimestamp) {
                    poseTs = lastPoseTimestamp + 1;
                }
                lastPoseTimestamp = poseTs;

                MPImage poseImage = new BitmapImageBuilder(bitmap).build();
                poseLandmarker.detectAsync(poseImage, poseTs);
            }

            // Enviar a HandLandmarker (con timestamp diferente para evitar colisión)
            if (handLandmarker != null) {
                long handTs = currentTime;
                if (handTs <= lastHandTimestamp) {
                    handTs = lastHandTimestamp + 1;
                }
                lastHandTimestamp = handTs;

                MPImage handImage = new BitmapImageBuilder(bitmap).build();
                handLandmarker.detectAsync(handImage, handTs);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error procesando frame: " + e.getMessage());
        } finally {
            imageProxy.close();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
            @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                Toast.makeText(this, "Se necesita permiso de cámara para detectar la pose",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (poseLandmarker != null) {
            poseLandmarker.close();
        }
        if (handLandmarker != null) {
            handLandmarker.close();
        }
    }

    // Metodo para mostrar el dialogo con los nombres
    private void mostrarDialogo() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Autores")
                .setMessage(
                        "Gonzalez Perales Jose Alan\nGonzalez Tovar Anibal\nOrtega Lujano Humberto Erubiel\nSaldaña Martínez Kency Marisol\nZavala López César")
                .setPositiveButton("OK", null);
        builder.create().show();
    }
}
