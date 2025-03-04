package com.amicus.redwallgprgame;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.google.gson.Gson;

import java.util.Calendar;

public class StatsManager {
    private static final String PREFS_NAME = "stats_prefs";
    private static final String KEY_LAST_RESET = "last_reset";
    private static final String KEY_STATS = "daily_stats";

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public StatsManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        checkReset();
    }

    private void checkReset() {
        long lastReset = prefs.getLong(KEY_LAST_RESET, 0);
        if (!isSameDay(lastReset, System.currentTimeMillis())) {
            resetStats();
        }
    }

    private boolean isSameDay(long time1, long time2) {
        Calendar cal1 = Calendar.getInstance();
        Calendar cal2 = Calendar.getInstance();
        cal1.setTimeInMillis(time1);
        cal2.setTimeInMillis(time2);
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    public void updateStats(int input, int output) {
        DailyStats stats = getCurrentStats();
        stats.setRequestCount(stats.getRequestCount() + 1);
        stats.setInputTokens(stats.getInputTokens() + input);
        stats.setOutputTokens(stats.getOutputTokens() + output);
        saveStats(stats);
    }

    public DailyStats getCurrentStats() {
        String json = prefs.getString(KEY_STATS, "");
        return json.isEmpty() ? new DailyStats() : gson.fromJson(json, DailyStats.class);
    }

    private void saveStats(DailyStats stats) {
        prefs.edit()
                .putString(KEY_STATS, gson.toJson(stats))
                .apply();
    }

    public void resetStats() {
        prefs.edit()
                .putString(KEY_STATS, gson.toJson(new DailyStats()))
                .putLong(KEY_LAST_RESET, System.currentTimeMillis())
                .apply();
    }
    public void scheduleDailyReset(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ResetReceiver.class);

        // Добавьте FLAG_IMMUTABLE
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);

        alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY,
                pendingIntent
        );
    }
}
