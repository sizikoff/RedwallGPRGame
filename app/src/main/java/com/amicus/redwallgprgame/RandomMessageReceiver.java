package com.amicus.redwallgprgame;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.util.Random;

public class RandomMessageReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "chat_random_messages";
    public static final String EXTRA_FROM_NOTIFICATION = "from_notification";
    public static final String EXTRA_CHARACTER_NAME = "notification_character_name";
    public static final String EXTRA_MESSAGE_TEXT = "notification_message_text";

    private static final int NOTIFICATION_ID = 1001;

    @Override
    public void onReceive(Context context, Intent intent) {
        // Небольшой рандом: не каждый будильник даёт уведомление
        if (!shouldSendNow()) {
            return;
        }

        Character character = CharacterRepository.getRandomCharacter();
        if (character == null) return;

        String characterName = character.getName();
        String messageText = buildRandomLine(characterName);

        createChannelIfNeeded(context);

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.putExtra(EXTRA_FROM_NOTIFICATION, true);
        openIntent.putExtra(EXTRA_CHARACTER_NAME, characterName);
        openIntent.putExtra(EXTRA_MESSAGE_TEXT, messageText);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(characterName)
                .setContentText(messageText)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(messageText))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, builder.build());
        }
    }

    private boolean shouldSendNow() {
        // Простой шанс 1 к 3, чтобы не спамить
        return new Random().nextInt(3) == 0;
    }

    private void createChannelIfNeeded(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return;
            NotificationChannel existing = manager.getNotificationChannel(CHANNEL_ID);
            if (existing != null) return;

            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Сообщения от персонажей",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Редкие сообщения от персонажей, которые могут начать разговор");
            channel.enableLights(true);
            channel.setLightColor(Color.MAGENTA);
            manager.createNotificationChannel(channel);
        }
    }

    private String buildRandomLine(String characterName) {
        String[] variants = new String[]{
                "Эй, я тут мимо проходил(а). Как у тебя дела?",
                "Давно тебя не было видно в Светлой Долине. Заглянешь поболтать?",
                "Мне тут вспомнилась одна история... Хочешь, расскажу?",
                "Кажется, сегодня хороший день для приключений. Как ты смотришь на это?",
                "Я просто решила напомнить, что ты не один. Напишешь мне?"
        };
        int idx = new Random().nextInt(variants.length);
        return variants[idx];
    }

    public static void schedule(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, RandomMessageReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        long intervalMillis = AlarmManager.INTERVAL_HOUR; // раз в час проверяем, нужно ли слать
        long startAt = System.currentTimeMillis() + intervalMillis / 2; // первый раз через ~полчаса

        alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                startAt,
                intervalMillis,
                pendingIntent
        );
    }
}

