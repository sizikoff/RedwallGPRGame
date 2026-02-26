package com.amicus.redwallgprgame;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class SettingsActivity extends AppCompatActivity {
    private SeekBar typingSpeedSeekBar;
    private TextView speedValueText;
    private Button saveButton;

    // TextView для статистики
    private TextView statsRequestCount;
    private TextView statsInputTokens;
    private TextView statsOutputTokens;
    private TextView statsTotalTokens;

    private StatsManager statsManager;

    private TextView statsCostToday;
    private TextView statsCostMonthly;

    private static final double INPUT_PRICE_PER_MILLION = 0.7;  // $
    private static final double OUTPUT_PRICE_PER_MILLION = 0.7; // $

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        // Инициализируем StatsManager
        statsManager = new StatsManager(this);

        // Находим все необходимые View
        typingSpeedSeekBar = findViewById(R.id.typingSpeedSeekBar);
        speedValueText = findViewById(R.id.speedValueText);
        saveButton = findViewById(R.id.saveButton);

        // Находим TextView для статистики
        statsRequestCount = findViewById(R.id.statsRequestCount);
        statsInputTokens = findViewById(R.id.statsInputTokens);
        statsOutputTokens = findViewById(R.id.statsOutputTokens);
        statsTotalTokens = findViewById(R.id.statsTotalTokens);
        statsCostToday = findViewById(R.id.statsCostToday);
        statsCostMonthly = findViewById(R.id.statsCostMonthly);

        // Обновляем данные статистики
        updateStatsDisplay();

        // Получаем текущую скорость из SharedPreferences
        SharedPreferences prefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        int currentSpeed = prefs.getInt("typing_speed", 50); // По умолчанию 50 мс

        // Устанавливаем текущее значение
        typingSpeedSeekBar.setProgress(currentSpeed);
        updateSpeedText(currentSpeed);

        // Обработчик изменения значения SeekBar
        typingSpeedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateSpeedText(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        // Сохранение настроек
        saveButton.setOnClickListener(v -> {
            int speed = typingSpeedSeekBar.getProgress();
            SharedPreferences.Editor editor = prefs.edit();
            editor.putInt("typing_speed", speed);
            editor.apply();

            Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void updateStatsDisplay() {
        // Получаем данные статистики
        DailyStats stats = statsManager.getCurrentStats();

        // Обновляем текст в TextView
        statsRequestCount.setText("Запросов: " + stats.getRequestCount());
        statsInputTokens.setText("Входящие токены: " + stats.getInputTokens());
        statsOutputTokens.setText("Исходящие токены: " + stats.getOutputTokens());
        statsTotalTokens.setText("Всего токенов: " + stats.getTotalTokens());

        double costToday = (stats.getInputTokens() * INPUT_PRICE_PER_MILLION / 1_000_000d)
                + (stats.getOutputTokens() * OUTPUT_PRICE_PER_MILLION / 1_000_000d);
        double costMonthly = costToday * 30.0; // грубый прогноз на месяц

        statsCostToday.setText("Оценочная стоимость за сегодня: " + formatUsd(costToday));
        statsCostMonthly.setText("Прогноз за месяц: " + formatUsd(costMonthly));
    }

    private void updateSpeedText(int speedValue) {
        String speedDesc;
        if (speedValue < 30) {
            speedDesc = "Очень быстро";
        } else if (speedValue < 70) {
            speedDesc = "Средне";
        } else if (speedValue < 100) {
            speedDesc = "Медленно";
        } else {
            speedDesc = "Очень медленно";
        }

        speedValueText.setText(speedValue + " мс (" + speedDesc + ")");
    }

    private String formatUsd(double value) {
        return String.format(Locale.US, "%.2f $", value);
    }
}
