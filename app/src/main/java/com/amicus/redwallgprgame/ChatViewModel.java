package com.amicus.redwallgprgame;

import static com.amicus.redwallgprgame.ApiClient.TIMEOUT_SECONDS;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.ResponseBody;
import okio.BufferedSource;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatViewModel extends ViewModel {
    private MutableLiveData<List<Message>> messages = new MutableLiveData<>(new ArrayList<>());
    private ChatGptApi chatGptApi = ApiClient.create();
    private Character activeCharacter;

    private String userName;
    private String gender;
    private MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private List<Message> messageHistory = new ArrayList<>();
    private MutableLiveData<Integer> relationshipLevel = new MutableLiveData<>(0);
    private MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private MutableLiveData<String> progressText = new MutableLiveData<>();
    private MutableLiveData<String> tokensInfo = new MutableLiveData<>();

    // Для управления эффектом печатания
    private Handler uiHandler = new Handler(Looper.getMainLooper());
    private int charDelay = 50; // Задержка между символами (мс)

    private StatsManager statsManager;

    public void init(Context context) {
        statsManager = new StatsManager(context);

        // Загружаем сохраненную скорость печатания
        SharedPreferences prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE);
        charDelay = prefs.getInt("typing_speed", 50); // По умолчанию 50 мс
    }

    public void updateTokenStats(int input, int output) {
        if (statsManager != null) {
            statsManager.updateStats(input, output);
        }
    }

    public DailyStats getDailyStats() {
        return statsManager.getCurrentStats();
    }

    public LiveData<String> getTokensInfo() {
        return tokensInfo;
    }

    public ChatViewModel() {
        // Пустой конструктор - персонаж будет установлен позже
    }

    // Новый метод для установки выбранного персонажа
    public void setActiveCharacter(Context context) {
        SharedPreferences preferences = context.getSharedPreferences("user_data", Context.MODE_PRIVATE);
        String selectedCharacterName = preferences.getString("selected_character", "");

        if (!selectedCharacterName.isEmpty()) {
            activeCharacter = CharacterRepository.getCharacter(selectedCharacterName);
        }

        // Если персонаж не найден, используем случайного (fallback)
        if (activeCharacter == null) {
            activeCharacter = CharacterRepository.getRandomCharacter();
        }

        if (activeCharacter != null) {
            addSystemMessage(activeCharacter.getSystemMessage());
        }
    }

    public LiveData<List<Message>> getMessages() {
        return messages;
    }

    public void setUserName(String userName, String gender) {
        this.userName = userName;
        this.gender = gender;
    }

    public LiveData<String> getProgressText() {
        return progressText;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public void sendMessage(String userMessage) {
        isLoading.setValue(true);

        // Добавляем сообщение пользователя
        List<Message> currentMessages = new ArrayList<>(messages.getValue());
        currentMessages.add(new Message(R.drawable.ic_launcher_foreground, userName, userMessage));

        // Сразу добавляем пустое сообщение для персонажа, которое будем обновлять
        currentMessages.add(new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), ""));
        messages.setValue(currentMessages);

        String lowerMessage = userMessage.toLowerCase();
        // Анализируем сообщение пользователя
        if (lowerMessage.contains("спасибо")) {
            updateRelationshipLevel(1);// Увеличиваем уровень за доброжелательность
        } else if (lowerMessage.contains("милая")) {
            updateRelationshipLevel(21);// Увеличиваем уровень за доброжелательность
        } else if (lowerMessage.contains("глупая") || lowerMessage.contains("отстань")) {
            updateRelationshipLevel(-1); // Уменьшаем уровень за грубость
        }

        // Обновляем историю сообщений
        messageHistory.add(new Message(activeCharacter.getAvatarUrl(), userName, userMessage));
        Log.d("Message", "Получено сообщение: " + userMessage);
        if (messageHistory.size() > 3) {
            messageHistory.remove(0);
        }

        // Формируем запрос к ChatGPT
        List<MessageContent> chatMessages = new ArrayList<>();
        chatMessages.add(new MessageContent("system", updateSystemMessage()));

        for (Message message : messageHistory) {
            String role = message.getName().equals(userName) ? "user" : "assistant";
            chatMessages.add(new MessageContent(role, message.getMessage()));
        }

        // Используем потоковую версию запроса
        sendStreamingRequest(chatMessages, currentMessages.size() - 1);
    }

    private void sendStreamingRequest(List<MessageContent> chatMessages, int responseMessageIndex) {
        // Создаем запрос с параметром stream=true
        GptRequest request = new GptRequest("deepseek-chat", chatMessages, true);

        chatGptApi.getStreamingResponse(request).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        BufferedSource source = response.body().source();
                        StringBuilder fullResponse = new StringBuilder();
                        StringBuilder currentChunk = new StringBuilder();

                        // Создаем отдельный поток для чтения и обработки потока данных
                        new Thread(() -> {
                            try {
                                while (!source.exhausted()) {
                                    String line = source.readUtf8Line();
                                    if (line == null) break;

                                    // Пропускаем пустые строки
                                    if (line.isEmpty()) continue;

                                    // Обрабатываем данные, если они начинаются с "data: "
                                    if (line.startsWith("data: ")) {
                                        // Удаляем префикс "data: "
                                        String jsonData = line.substring(6);

                                        // Проверяем, не конец ли это потока
                                        if (jsonData.equals("[DONE]")) {
                                            // Завершение потока
                                            isLoading.postValue(false);

                                            // Добавляем сообщение в историю
                                            String finalResponse = fullResponse.toString();
                                            messageHistory.add(new Message(
                                                    activeCharacter.getAvatarUrl(),
                                                    activeCharacter.getName(),
                                                    finalResponse));

                                            // Обрезаем историю до 3 сообщений
                                            if (messageHistory.size() > 3) {
                                                messageHistory.remove(0);
                                            }

                                            continue;
                                        }

                                        try {
                                            // Парсим JSON
                                            JSONObject jsonObject = new JSONObject(jsonData);

                                            // Проверяем наличие выбора
                                            if (jsonObject.has("choices") && !jsonObject.getJSONArray("choices").isNull(0)) {
                                                JSONObject choice = jsonObject.getJSONArray("choices").getJSONObject(0);

                                                // Получаем дельту (фрагмент) ответа
                                                if (choice.has("delta") && choice.getJSONObject("delta").has("content")) {
                                                    String contentPiece = choice.getJSONObject("delta").getString("content");
                                                    currentChunk.append(contentPiece);

                                                    // Добавляем фрагмент к полному ответу
                                                    fullResponse.append(contentPiece);

                                                    // Обновляем сообщение с задержкой для эффекта печатания
                                                    uiHandler.post(() -> {
                                                        // Обновляем текущее сообщение в списке
                                                        List<Message> updatedMessages = new ArrayList<>(messages.getValue());
                                                        updatedMessages.set(responseMessageIndex,
                                                                new Message(activeCharacter.getAvatarUrl(),
                                                                        activeCharacter.getName(),
                                                                        fullResponse.toString()));
                                                        messages.setValue(updatedMessages);
                                                    });

                                                    // Добавляем небольшую задержку для видимости эффекта печатания
                                                    try {
                                                        // Задержка пропорциональна количеству символов
                                                        Thread.sleep(contentPiece.length() * charDelay);
                                                    } catch (InterruptedException e) {
                                                        Thread.currentThread().interrupt();
                                                    }
                                                }
                                            }

                                            // Проверяем наличие статистики использования токенов
                                            if (jsonObject.has("usage")) {
                                                JSONObject usage = jsonObject.getJSONObject("usage");
                                                int promptTokens = usage.optInt("prompt_tokens", 0);
                                                int completionTokens = usage.optInt("completion_tokens", 0);
                                                int total = promptTokens + completionTokens;

                                                String message = "Запрос: " + promptTokens + " токенов\n" +
                                                        "Ответ: " + completionTokens + " токенов\n" +
                                                        "Всего: " + total + " токенов";

                                                tokensInfo.postValue(message);

                                                // Обновляем статистику
                                                updateTokenStats(promptTokens, completionTokens);
                                            }
                                        } catch (JSONException e) {
                                            Log.e("JSON_ERROR", "Error parsing streaming response: " + e.getMessage());
                                        }
                                    }
                                }
                            } catch (IOException e) {
                                Log.e("STREAM_ERROR", "Error reading stream: " + e.getMessage());
                                errorMessage.postValue("Ошибка чтения потока: " + e.getMessage());
                                isLoading.postValue(false);
                            }
                        }).start();
                    } catch (Exception e) {
                        Log.e("API_ERROR", "Error processing streaming response", e);
                        errorMessage.postValue("Ошибка обработки потока: " + e.getMessage());
                        isLoading.postValue(false);
                    }
                } else {
                    handleErrorResponse(response);
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                isLoading.postValue(false);
                String message = t.getMessage() != null
                        ? t.getMessage()
                        : "Неизвестная сетевая ошибка";
                errorMessage.postValue("Ошибка сети: " + message);

                String errorMsg = "Ошибка сети";

                if (t instanceof SocketTimeoutException) {
                    errorMsg = "Превышено время ожидания ответа (" + ApiClient.TIMEOUT_SECONDS + " сек)";
                } else if (t instanceof IOException) {
                    errorMsg = "Проблемы с интернет-соединением";
                }

                errorMessage.postValue(errorMsg);
                Log.e("NETWORK", "Timeout: " + t.getMessage());
            }

            private void handleErrorResponse(Response<ResponseBody> response) {
                int errorCode = response.code();
                String errorText = getShortErrorMessage(errorCode);

                errorMessage.postValue(errorText);
                logErrorDetails(response); // Детали только в логи
                isLoading.postValue(false);
            }

            private String getShortErrorMessage(int errorCode) {
                switch(errorCode) {
                    case 400: return "Некорректный запрос";
                    case 401: return "Ошибка авторизации. Проверьте API-ключ";
                    case 402: return "Недостаточно средств на счете";
                    case 422: return "Неверные параметры запроса";
                    case 429: return "Слишком много запросов. Подождите";
                    case 500: return "Ошибка сервера";
                    case 503: return "Сервер перегружен. Попробуйте позже";
                    default: return "Ошибка: " + errorCode;
                }
            }

            private void logErrorDetails(Response<ResponseBody> response) {
                try {
                    String details = response.errorBody() != null
                            ? response.errorBody().string()
                            : "Нет деталей";
                    Log.e("API_ERROR", "Код: " + response.code() + "\nДетали: " + details);
                } catch (IOException e) {
                    Log.e("API_ERROR", "Ошибка чтения тела ошибки", e);
                }
            }
        });
    }

    private void addSystemMessage(String message) {
        List<Message> currentMessages = new ArrayList<>(messages.getValue());
        currentMessages.add(new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), message));
        messages.setValue(currentMessages);
    }

    // Изменить уровень отношений с активным персонажем
    public void updateRelationshipLevel(int change) {
        if (activeCharacter != null) {
            activeCharacter.updateRelationshipLevel(change);
            updateSystemMessage();
            Log.d("Relationship", "Новый уровень отношений с " + activeCharacter.getName() + ": " + activeCharacter.getRelationshipLevel());
        }
    }

    // Геттер для активного персонажа
    public Character getActiveCharacter() {
        return activeCharacter;
    }

    // Метод для получения текста в зависимости от уровня отношений
    public String getRelationshipLevelText() {
        int level = activeCharacter.getRelationshipLevel();

        Log.d("Relationship", "Текущий уровень String getRelationshipLevelText(): " + level);

        if (level < 0) {
            return "Враждебно";
        } else if (level >= 0 && level <= 3) {
            return "Нейтрально";
        } else if (level >= 4 && level <= 7) {
            return "Дружелюбно";
        } else if (level >= 8 && level <= 12) {
            return "Близкие друзья";
        } else if (level >= 13 && level <= 18) {
            return "Романтические отношения";
        } else if (level >= 19 && level <= 25) {
            return "Пара";
        } else if (level >= 26) {
            return "Муж и жена";
        } else {
            return "Неизвестно";
        }
    }

    private String updateSystemMessage() {
        if (activeCharacter != null) {
            String relationshipText = getRelationshipLevelText();
            String originalSystemMessage = activeCharacter.getSystemMessage();

            String updatedSystemMessage = originalSystemMessage
                    + "Твоего собеседника зовут: " + userName
                    + ".Пол: " + gender
                    + ".Текущий уровень отношений: " + relationshipText
                    + ".Стиль общения: неформальный (обращение на 'ты')"
                    + ".Ответы должны соответствовать характеру персонажа.И уровню твоих отношений с персонажем";

            Log.d("SYSTEM_MSG", "Final message: " + updatedSystemMessage);
            return updatedSystemMessage;
        }
        return "";
    }
}
