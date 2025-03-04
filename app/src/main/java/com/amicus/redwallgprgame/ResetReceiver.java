package com.amicus.redwallgprgame;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// Класс ResetReceiver
public class ResetReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        new StatsManager(context).resetStats();
    }
}
