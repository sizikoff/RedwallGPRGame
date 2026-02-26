package com.amicus.redwallgprgame;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private ChatViewModel viewModel;
    private MessageAdapter adapter;
    TextView relationshipLevelText;
    EditText editTextMessage;
    Button buttonSend;
    RecyclerView recyclerView;
    private List<Message> messageHistory = new ArrayList<>();
    private static final int CONTEXT_LIMIT = 3; // Лимит сообщений для контекста
    TextView relationshipStatusText;
    TextView moodStatusText;
    private TextView nameTextView;
    private TextView genderTextView;
    private LinearLayout progressContainer;
    private TextView tvProgress;
    Button btnSettings; // Оставляем только кнопку настроек
    Button btnResetRelationship;
    Button btnSummarizeDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        checkTimeAndShowDialog();

        // Создаем фабрику с контекстом
        ChatViewModelFactory factory = new ChatViewModelFactory(getApplicationContext());

        // Получаем ViewModel через фабрику
        viewModel = new ViewModelProvider(this, factory).get(ChatViewModel.class);

        // Устанавливаем выбранного персонажа
        viewModel.setActiveCharacter(this);

        recyclerView = findViewById(R.id.recycler_view);
        adapter = new MessageAdapter(new ArrayList<>());
        editTextMessage = findViewById(R.id.edit_text_message);
        relationshipLevelText = findViewById(R.id.relationshipLevelText);
        relationshipStatusText = findViewById(R.id.relationshipStatusText);
        moodStatusText = findViewById(R.id.moodStatusText);
        nameTextView = findViewById(R.id.userNameTextView);
        genderTextView = findViewById(R.id.userGenderTextView);
        btnSettings = findViewById(R.id.btnSettings);
        btnResetRelationship = findViewById(R.id.btnResetRelationship);
        btnSummarizeDay = findViewById(R.id.btnSummarizeDay);
        buttonSend = findViewById(R.id.button_send);

        // Инициализация прогресс-бара (но мы его скроем)
        progressContainer = findViewById(R.id.progressContainer);
        progressContainer.setVisibility(View.GONE); // Скрываем прогресс
        tvProgress = findViewById(R.id.tvProgress);

        // Получаем сохраненные данные
        SharedPreferences preferences = getSharedPreferences("user_data", MODE_PRIVATE);
        String name = preferences.getString("name", "Неизвестный");
        String gender = preferences.getString("gender", "Неизвестно");

        // Отображаем имя и пол на экране
        nameTextView.setText("Имя: " + name);
        genderTextView.setText("Пол: " + gender);

        viewModel.setUserName(name, gender);
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        viewModel.getMessages().observe(this, messages -> {
            adapter.updateMessages(messages); // Обновляем данные адаптера
            recyclerView.scrollToPosition(messages.size() - 1); // Прокручиваем к последнему сообщению
        });

        viewModel.getErrorMessage().observe(this, error -> {
            if (error != null && !error.isEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            }
        });

        // Подписка на состояние загрузки
        viewModel.getIsLoading().observe(this, isLoading -> {
            buttonSend.setEnabled(!isLoading); // Блокируем кнопку отправки во время загрузки
        });

        viewModel.getMessages().observe(this, messages -> {
            relationshipLevelText.setText(viewModel.getActiveCharacter().getName() + " " + viewModel.getActiveCharacter().getRelationshipLevel() + " очков");
            relationshipStatusText.setText(viewModel.getRelationshipLevelText()); // Обновляем текст статуса отношений
            // После обновления сообщений, выводим текст системного сообщения
            String systemMessage = viewModel.getActiveCharacter().getSystemMessage();
            Log.d("SystemMessage", systemMessage); // Для проверки в логе
        });

        viewModel.getMoodText().observe(this, mood -> {
            if (mood != null) {
                moodStatusText.setText("Настроение: " + mood);
            }
        });

        viewModel.getTokensInfo().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });

        buttonSend.setOnClickListener(v -> {
            String userMessage = editTextMessage.getText().toString();
            if (!userMessage.isEmpty()) {
                viewModel.sendMessage(userMessage);
                editTextMessage.setText("");
            } else {
                Toast.makeText(this, "Введите сообщение", Toast.LENGTH_LONG).show();
            }
        });

        // Кнопка настроек
        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
            startActivity(intent);
        });

        btnResetRelationship.setOnClickListener(v -> showResetRelationshipDialog());

        btnSummarizeDay.setOnClickListener(v -> {
            viewModel.summarizeDay();
            Toast.makeText(this, "Подводим итоги дня...", Toast.LENGTH_SHORT).show();
        });

        handleNotificationIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleNotificationIntent(intent);
    }

    private void handleNotificationIntent(Intent intent) {
        if (intent == null) return;
        boolean fromNotification = intent.getBooleanExtra(RandomMessageReceiver.EXTRA_FROM_NOTIFICATION, false);
        if (!fromNotification) return;

        String characterName = intent.getStringExtra(RandomMessageReceiver.EXTRA_CHARACTER_NAME);
        String text = intent.getStringExtra(RandomMessageReceiver.EXTRA_MESSAGE_TEXT);

        if (text != null && !text.isEmpty()) {
            viewModel.injectIncomingMessage(characterName, text);
        }
    }

    private void showResetRelationshipDialog() {
        if (viewModel.getActiveCharacter() == null) return;

        String characterName = viewModel.getActiveCharacter().getName();
        new AlertDialog.Builder(this)
                .setTitle("Сброс отношений")
                .setMessage("Сбросить отношения с персонажем \"" + characterName + "\" или со всеми персонажами?")
                .setNegativeButton("Отмена", (d, w) -> d.dismiss())
                .setNeutralButton("С текущим", (d, w) -> {
                    viewModel.resetActiveRelationship();
                    refreshRelationshipUi();
                    Toast.makeText(this, "Отношения с \"" + characterName + "\" сброшены", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Со всеми", (d, w) -> {
                    viewModel.resetAllRelationships();
                    refreshRelationshipUi();
                    Toast.makeText(this, "Отношения со всеми персонажами сброшены", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void refreshRelationshipUi() {
        if (viewModel.getActiveCharacter() == null) return;
        relationshipLevelText.setText(viewModel.getActiveCharacter().getName() + " " + viewModel.getActiveCharacter().getRelationshipLevel() + " очков");
        relationshipStatusText.setText(viewModel.getRelationshipLevelText());
    }

    private void checkTimeAndShowDialog() {
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        if (hour >= 6 && hour < 12) {
            // Диалог на 7 утра
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("Доброе утро")
                    .setMessage("С добрым утром, Светлая Долина!")
                    .setCancelable(false) // Диалог нельзя свернуть
                    .setPositiveButton("Начать день", (dialog, which) -> {
                        // Закрываем диалог
                        dialog.dismiss();
                    })
                    .show();
        } else if (hour >= 12 && hour < 18) {
            // Диалог на 7 утра
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("Добрый день")
                    .setMessage("Тебя уже ждет Обреция и ее друзья на центральной площади")
                    .setCancelable(false) // Диалог нельзя свернуть
                    .setPositiveButton("Выйти из дома", (dialog, which) -> {
                        // Закрываем диалог
                        dialog.dismiss();
                    })
                    .show();
        } else if (hour >= 18 && hour <= 23) {
            // Диалог на 2 часа ночи
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("Добрый вечер")
                    .setMessage("Сегодня в главном здании Светлой Долины состоится пиршество.Не опаздывай")
                    .setCancelable(false) // Диалог нельзя свернуть
                    .setPositiveButton("Окей", (dialog, which) -> {
                        dialog.dismiss();
                    })
                    .show();
        } else {
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("Время сна")
                    .setMessage("Светлая Долина уснула, тебе тоже пора отдохнуть")
                    .setCancelable(false) // Диалог нельзя свернуть
                    .setPositiveButton("Добрых снов", (dialog, which) -> {
                        finish();
                    })
                    .show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Обновляем скорость печатания, если она была изменена в настройках
        SharedPreferences prefs = getSharedPreferences("app_settings", MODE_PRIVATE);
        viewModel.init(this); // Это обновит настройки скорости
    }
}
