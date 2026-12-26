package com.kitesol.app;

import android.content.Intent;
import android.os.Build;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
public class SmokeTest {

    @Test
    public void splashBoots() {
        ActivityController<SplashActivity> c = Robolectric.buildActivity(SplashActivity.class).setup();
        c.pause().stop().destroy();
    }

    @Test
    public void disclaimerBoots() {
        ActivityController<LegalActivity> c = Robolectric.buildActivity(LegalActivity.class).setup();
        c.pause().stop().destroy();
    }

    @Test
    public void ageGateBoots() {
        ActivityController<AgeGateActivity> c = Robolectric.buildActivity(AgeGateActivity.class).setup();
        c.pause().stop().destroy();
    }

    @Test
    public void mainBootsEmpty() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        c.pause().stop().destroy();
    }

    @Test
    public void personaBoots() {
        Intent i = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), PersonaActivity.class);
        i.putExtra("chatName", "测试对话");
        ActivityController<PersonaActivity> c = Robolectric.buildActivity(PersonaActivity.class, i).setup();
        c.pause().stop().destroy();
    }
}
