package upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04;

import android.content.Context;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Instrumented test, which will execute on an Android device.
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {
    @Test
    public void useAppContext() {
        // Context of the app under test.
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("upvictoria.pm_sep_dic_2023.iti_271086.pg1u2.eq04.z_u2_iti_271086_e_04", appContext.getPackageName());
    }
}