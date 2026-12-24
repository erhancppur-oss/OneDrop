package com.maximasoft.onedrop;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import com.maximasoft.onedrop.audio.Audio;

public class App extends Application {
    private int started;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable pauseAudio = () -> Audio.get().pause();

    @Override
    public void onCreate() {
        super.onCreate();
        Pix.init(this);
        RemoveAds.init(this);
        RemoveAds.addListener(AdManager::onAdsRemoved);
        Prefs.init(this);
        Audio.get().init(this);
        com.maximasoft.onedrop.audio.Narrator.init(this);
        // audio keeps playing across screens and stops when the app goes to the background
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityStarted(Activity a) {
                if (started++ == 0) {
                    main.removeCallbacks(pauseAudio);
                    Audio.get().resume();
                }
            }
            @Override public void onActivityStopped(Activity a) {
                if (--started == 0) main.postDelayed(pauseAudio, 250);
            }
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
    }
}
