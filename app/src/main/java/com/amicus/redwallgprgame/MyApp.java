package com.amicus.redwallgprgame;

import android.app.Application;

public class MyApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        new StatsManager(this).scheduleDailyReset(this);
        RandomMessageReceiver.schedule(this);
    }
}
