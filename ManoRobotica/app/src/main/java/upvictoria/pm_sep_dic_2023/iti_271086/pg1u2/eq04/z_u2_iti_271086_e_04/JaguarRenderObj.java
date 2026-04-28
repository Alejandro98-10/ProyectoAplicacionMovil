package upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04;

import android.content.Context;
import android.util.Log;
import android.view.MotionEvent;

import org.rajawali3d.Object3D;
import org.rajawali3d.lights.DirectionalLight;
import org.rajawali3d.loader.LoaderOBJ;
import org.rajawali3d.loader.ParsingException;
import org.rajawali3d.renderer.Renderer;

public class JaguarRenderObj extends Renderer {

    private static final String TAG = "JaguarRenderObj";
    private Object3D jaguarModel;
    private boolean isLandscape = false;

    public JaguarRenderObj(Context context) {
        super(context);
        setFrameRate(60);
        isLandscape = (context.getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE);
    }

    @Override
    protected void initScene() {
        Log.d(TAG, "Inicializando escena del Jaguar");

        // Iluminación
        DirectionalLight keyLight = new DirectionalLight(-8, 10, 2);
        keyLight.setPower(2.5f);
        getCurrentScene().addLight(keyLight);

        DirectionalLight frontLight = new DirectionalLight(0, 0, 10);
        frontLight.setPower(1.2f);
        getCurrentScene().addLight(frontLight);

        // Fondo oscuro
        getCurrentScene().setBackgroundColor(0.1f, 0.1f, 0.18f, 1.0f);

        try {
            LoaderOBJ loader = new LoaderOBJ(
                    getContext().getResources(), getTextureManager(), R.raw.woman_model);
            loader.parse();
            jaguarModel = loader.getParsedObject();
            jaguarModel.setPosition(0, -3, 0); // Bajamos un poco más para centrar
            jaguarModel.setScale(3.5f); // Ajustamos escala

            getCurrentScene().addChild(jaguarModel);
            Log.d(TAG, "Mujer cargada correctamente");
        } catch (ParsingException e) {
            Log.e(TAG, "Error cargando Jaguar: " + e.getMessage());
        }

        updateCameraForOrientation();
    }

    private void updateCameraForOrientation() {
        if (isLandscape) {
            getCurrentCamera().setPosition(0, 2, 10);
            getCurrentCamera().setLookAt(0, 0, 0);
        } else {
            getCurrentCamera().setPosition(0, 2, 15);
            getCurrentCamera().setLookAt(0, 0, 0);
        }
    }

    public void onOrientationChanged(boolean landscape) {
        this.isLandscape = landscape;
        if (jaguarModel != null) {
            updateCameraForOrientation();
        }
    }

    public void setJaguarRotation(float x, float y, float z) {
        if (jaguarModel != null) {
            // Apply rotation to the entire jaguar object
            jaguarModel.setRotation(x, y, z);
        }
    }

    @Override
    public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep, float yOffsetStep, int xPixelOffset, int yPixelOffset) {}

    @Override
    public void onTouchEvent(MotionEvent event) {}

    @Override
    public void onRender(final long elapsedTime, final double deltaTime) {
        super.onRender(elapsedTime, deltaTime);
    }
}
