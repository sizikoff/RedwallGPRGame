package com.amicus.redwallgprgame;

import android.app.ProgressDialog;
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
    TextView relationshipStatusText; // Новый TextView для отображения текста в зависимости от уровня отношений
    private TextView nameTextView;
    private TextView genderTextView;
    private ProgressBar progressBar;
    private LinearLayout progressContainer;
    private TextView tvProgress;


    Button btnStats;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        //  progressBar = findViewById(R.id.progressBar);
        // Создаем фабрику с контекстом
        ChatViewModelFactory factory = new ChatViewModelFactory(getApplicationContext());

        // Получаем ViewModel через фабрику
        viewModel = new ViewModelProvider(this, factory).get(ChatViewModel.class);
       // checkTimeAndShowDialog();
        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        recyclerView = findViewById(R.id.recycler_view);
        adapter = new MessageAdapter(new ArrayList<>());
        editTextMessage = findViewById(R.id.edit_text_message);
        relationshipLevelText = findViewById(R.id.relationshipLevelText);
        relationshipStatusText = findViewById(R.id.relationshipStatusText);
        nameTextView = findViewById(R.id.userNameTextView);
        genderTextView = findViewById(R.id.userGenderTextView);
        btnStats = findViewById(R.id.btnStats);
        buttonSend = findViewById(R.id.button_send);
        // Инициализация прогресс-бара
        progressContainer = findViewById(R.id.progressContainer);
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
            if (isLoading != null) {
                progressContainer.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            }
        });
        viewModel.getProgressText().observe(this, text -> {
            if (text != null && !text.isEmpty()) {
                tvProgress.setText(text);
            }
        });
        viewModel.getMessages().observe(this, messages -> {
            relationshipLevelText.setText(viewModel.getActiveCharacter().getName() + " " + viewModel.getActiveCharacter().getRelationshipLevel() + " очков");
            relationshipStatusText.setText(viewModel.getRelationshipLevelText()); // Обновляем текст статуса отношений
            // После обновления сообщений, выводим текст системного сообщения
            String systemMessage = viewModel.getActiveCharacter().getSystemMessage();
            Log.d("SystemMessage", systemMessage); // Для проверки в логе
        });

        viewModel.getTokensInfo().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();

                // Дополнительный Toast с общим количеством
                int total = Integer.parseInt(message.split("Всего: ")[1].split(" ")[0]);
                Toast.makeText(this, "Общее количество за сессию: " + total + " токенов",
                        Toast.LENGTH_SHORT).show();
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
        btnStats.setOnClickListener(v -> showStatsDialog());
    }

    private void showStatsDialog() {
        DailyStats stats = viewModel.getDailyStats();

        new AlertDialog.Builder(this)
                .setTitle("Дневная статистика")
                .setMessage(
                        "Запросов: " + stats.getRequestCount() + "\n" +
                                "Входящие токены: " + stats.getInputTokens() + "\n" +
                                "Исходящие токены: " + stats.getOutputTokens() + "\n" +
                                "Всего токенов: " + stats.getTotalTokens())
                .setPositiveButton("OK", null)
                .show();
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

}
