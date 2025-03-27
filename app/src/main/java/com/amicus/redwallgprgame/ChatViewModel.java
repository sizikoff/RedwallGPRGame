package com.amicus.redwallgprgame;

import static com.amicus.redwallgprgame.ApiClient.TIMEOUT_SECONDS;

import android.content.Context;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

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
    private MutableLiveData<Integer> relationshipLevel = new MutableLiveData<>(0); // LiveData для уровня отношений

    private MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);

    private MutableLiveData<String> progressText = new MutableLiveData<>();

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }
    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    private MutableLiveData<String> tokensInfo = new MutableLiveData<>();

    private StatsManager statsManager;

    public void init(Context context) {
        statsManager = new StatsManager(context);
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
        // Задаём случайного персонажа
        activeCharacter = CharacterRepository.getRandomCharacter();
        if (activeCharacter != null) {
            addSystemMessage(activeCharacter.getSystemMessage());
        }
        // Задаем активного персонажа
//        activeCharacter = CharacterRepository.getCharacter("Поздняя Роза");
//        if (activeCharacter != null) {
//            addSystemMessage(activeCharacter.getSystemMessage());
//        }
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

    public void sendMessage(String userMessage) {
        // Установите начальный текст
        progressText.postValue("Отправка сообщения...");
        isLoading.setValue(true);
        List<Message> currentMessages = new ArrayList<>(messages.getValue());
        currentMessages.add(new Message(R.drawable.ic_launcher_foreground, userName, userMessage));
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
        // chatMessages.add(new MessageContent("user", userMessage));

        for (Message message : messageHistory) {
            String role = message.getName().equals(userName) ? "user" : "assistant";
            chatMessages.add(new MessageContent(role, message.getMessage()));
        }

        GptRequest request = new GptRequest("deepseek-chat", chatMessages);

        chatGptApi.getResponse(request).enqueue(new Callback<GptResponse>() {
            @Override
            public void onResponse(Call<GptResponse> call, Response<GptResponse> response) {
                isLoading.postValue(false);
                progressText.postValue(""); // Сброс текста
                if (response.isSuccessful() && response.body() != null) {
                    String botReply = response.body().getChoices().get(0).getMessage().getContent();
                    // Добавляем сообщение от Розы в текущие сообщения
                    currentMessages.add(new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), botReply));
                    messages.setValue(currentMessages);

                    // Пример логики изменения уровня отношений
//                    if (botReply.contains("спасибо")) {
//                        updateRelationshipLevel(1); // Увеличиваем уровень за что-то позитивное
//                    } else if (botReply.contains("отстань")) {
//                        updateRelationshipLevel(-1); // Уменьшаем уровень за что-то негативное
//                    }

                    // Обновляем историю сообщений
                    messageHistory.add(new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), botReply));
                    // Удаляем старые сообщения, если их больше 3
                    if (messageHistory.size() > 3) {
                        messageHistory.remove(0);
                    }
                    // Логируем обновленную историю сообщений
                    Log.d("MessageHistory", "Updated message history after bot reply:");
                    for (Message message : messageHistory) {
                        Log.d("MessageHistory", message.getName() + ": " + message.getMessage());
                    }
                    //токены
                    int promptTokens = response.body().getUsage().getPromptTokens();
                    int completionTokens = response.body().getUsage().getCompletionTokens();
                    int total = promptTokens + completionTokens;

                    String message = "Запрос: " + promptTokens + " токенов\n" +
                            "Ответ: " + completionTokens + " токенов\n" +
                            "Всего: " + total + " токенов";

                    tokensInfo.postValue(message);

                    if (response.body().getUsage() != null) {
                        int inputTokens = response.body().getUsage().getPromptTokens();
                        int outputTokens = response.body().getUsage().getCompletionTokens();
                        updateTokenStats(inputTokens, outputTokens); // Обновляем статистику
                    }
                }else {
                    handleErrorResponse(response);
                    try {
                        String errorBody = response.errorBody().string();
                        JSONObject errorJson = new JSONObject(errorBody);
                        String errorMessage = errorJson.getJSONObject("error").getString("message");

                        if (errorMessage.contains("invalid_api_key")) {
                            // Показать пользователю сообщение о неверном ключе
                            Log.e("API_ERROR", "Неверный API ключ. Проверьте настройки.");

                        }
                        Log.e("API_ERROR", errorMessage);
                    } catch (Exception e) {
                        Log.e("API_ERROR", "Error parsing error response: " + e.getMessage());
                    }
                }
            }

            private void handleErrorResponse(Response<GptResponse> response) {
                int errorCode = response.code();
                String errorText = getShortErrorMessage(errorCode);

                errorMessage.postValue(errorText);
                logErrorDetails(response); // Детали только в логи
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

            private void logErrorDetails(Response<GptResponse> response) {
                try {
                    String details = response.errorBody() != null
                            ? response.errorBody().string()
                            : "Нет деталей";
                    Log.e("API_ERROR", "Код: " + response.code() + "\nДетали: " + details);
                } catch (IOException e) {
                    Log.e("API_ERROR", "Ошибка чтения тела ошибки", e);
                }
            }


            @Override
            public void onFailure(Call<GptResponse> call, Throwable t) {
                isLoading.postValue(false);
                progressText.postValue("Ошибка соединения");
                String message = t.getMessage() != null
                        ? t.getMessage()
                        : "Неизвестная сетевая ошибка";
                errorMessage.postValue("Ошибка сети: " + message);
                String errorMsg = "Ошибка сети";

                if (t instanceof SocketTimeoutException) {
                    errorMsg = "Превышено время ожидания ответа (" + TIMEOUT_SECONDS + " сек)";
                } else if (t instanceof IOException) {
                    errorMsg = "Проблемы с интернет-соединением";
                }

                errorMessage.postValue(errorMsg);
                Log.e("NETWORK", "Timeout: " + t.getMessage());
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
        ;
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

