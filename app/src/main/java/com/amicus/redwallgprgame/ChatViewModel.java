package com.amicus.redwallgprgame;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.concurrent.atomic.AtomicBoolean;

import java.util.ArrayList;
import java.util.List;

public class ChatViewModel extends ViewModel {
    // Храним локально больше, но в модель отправляем ограниченный хвост,
    // чтобы не раздувать токены и стоимость.
    private static final int MAX_LOCAL_HISTORY_MESSAGES = 200;
    private static final int MAX_CONTEXT_MESSAGES = 16;
    private static final int MAX_CONTEXT_CHARS = 1600;

    private MutableLiveData<List<Message>> messages = new MutableLiveData<>(new ArrayList<>());
    private final ChatRepository chatRepository = new ChatRepository(ApiClient.create());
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
    private RelationshipStore relationshipStore;
    private final AtomicBoolean streamCompleted = new AtomicBoolean(false);

    public void init(Context context) {
        statsManager = new StatsManager(context);
        relationshipStore = new RelationshipStore(context);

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
            if (relationshipStore == null) {
                relationshipStore = new RelationshipStore(context);
            }
            int savedLevel = relationshipStore.getLevel(activeCharacter.getName());
            activeCharacter.setRelationshipLevel(savedLevel);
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
        streamCompleted.set(false);

        // Добавляем сообщение пользователя
        List<Message> currentMessages = new ArrayList<>(messages.getValue());
        currentMessages.add(new Message(R.drawable.ic_launcher_foreground, userName, userMessage));

        // Сразу добавляем пустое сообщение для персонажа, которое будем обновлять
        currentMessages.add(new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), ""));
        messages.setValue(currentMessages);

        // Анализируем сообщение пользователя (дёшево, без AI):
        // словарь сигналов + защита от фарма + лимит изменения за сообщение.
        int delta = RelationshipScorer.scoreDelta(userMessage);
        if (delta != 0) {
            updateRelationshipLevel(delta);
        }

        // Обновляем историю сообщений
        messageHistory.add(new Message(R.drawable.ic_launcher_foreground, userName, userMessage));
        Log.d("Message", "Получено сообщение: " + userMessage);
        trimLocalHistoryIfNeeded();

        // Формируем запрос к ChatGPT
        List<MessageContent> chatMessages = new ArrayList<>();
        chatMessages.add(new MessageContent("system", buildSystemMessage()));
        chatMessages.addAll(buildContextTail());

        // Используем потоковую версию запроса
        sendStreamingRequest(chatMessages, currentMessages.size() - 1);
    }

    private void sendStreamingRequest(List<MessageContent> chatMessages, int responseMessageIndex) {
        // Создаем запрос с параметром stream=true
        GptRequest request = new GptRequest("deepseek-chat", chatMessages, true);

        StringBuilder fullResponse = new StringBuilder();

        chatRepository.streamChatCompletions(request, new ChatRepository.StreamingListener() {
            @Override
            public void onDelta(String contentPiece) {
                fullResponse.append(contentPiece);

                uiHandler.post(() -> {
                    List<Message> updatedMessages = new ArrayList<>(messages.getValue());
                    if (responseMessageIndex >= 0 && responseMessageIndex < updatedMessages.size()) {
                        updatedMessages.set(
                                responseMessageIndex,
                                new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), fullResponse.toString())
                        );
                        messages.setValue(updatedMessages);
                    }
                });

                try {
                    Thread.sleep(contentPiece.length() * charDelay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }

            @Override
            public void onUsage(int promptTokens, int completionTokens) {
                int total = promptTokens + completionTokens;
                String message = "Запрос: " + promptTokens + " токенов\n" +
                        "Ответ: " + completionTokens + " токенов\n" +
                        "Всего: " + total + " токенов";

                tokensInfo.postValue(message);
                updateTokenStats(promptTokens, completionTokens);
            }

            @Override
            public void onCompleted() {
                if (!streamCompleted.compareAndSet(false, true)) return;

                isLoading.postValue(false);

                String finalResponse = fullResponse.toString();
                messageHistory.add(new Message(
                        activeCharacter.getAvatarUrl(),
                        activeCharacter.getName(),
                        finalResponse
                ));

                trimLocalHistoryIfNeeded();
            }

            @Override
            public void onError(String userMessage, Throwable t) {
                if (!streamCompleted.compareAndSet(false, true)) {
                    // если уже завершили, не спамим ошибками
                    return;
                }
                errorMessage.postValue(userMessage);
                isLoading.postValue(false);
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
            buildSystemMessage();
            Log.d("Relationship", "Новый уровень отношений с " + activeCharacter.getName() + ": " + activeCharacter.getRelationshipLevel());
            if (relationshipStore != null) {
                relationshipStore.setLevel(activeCharacter.getName(), activeCharacter.getRelationshipLevel());
            }
        }
    }

    public void resetActiveRelationship() {
        if (activeCharacter == null) return;
        activeCharacter.setRelationshipLevel(0);
        if (relationshipStore != null) {
            relationshipStore.resetLevel(activeCharacter.getName());
        }
        buildSystemMessage();
    }

    public void resetAllRelationships() {
        if (relationshipStore != null) {
            relationshipStore.resetAll();
        }
        if (activeCharacter != null) {
            activeCharacter.setRelationshipLevel(0);
            buildSystemMessage();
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

    private String buildSystemMessage() {
        if (activeCharacter == null) return "";
        String relationshipText = getRelationshipLevelText();
        String updatedSystemMessage = PromptBuilder.buildSystemPrompt(
                activeCharacter,
                userName,
                gender,
                relationshipText
        );
        Log.d("SYSTEM_MSG", "Final message: " + updatedSystemMessage);
        return updatedSystemMessage;
    }

    private void trimLocalHistoryIfNeeded() {
        while (messageHistory.size() > MAX_LOCAL_HISTORY_MESSAGES) {
            messageHistory.remove(0);
        }
    }

    private List<MessageContent> buildContextTail() {
        List<MessageContent> tail = new ArrayList<>();
        if (messageHistory.isEmpty()) return tail;

        int chars = 0;
        int added = 0;

        // Идём с конца (последние реплики важнее), но вставляем в начало, чтобы сохранить порядок.
        for (int i = messageHistory.size() - 1; i >= 0; i--) {
            Message m = messageHistory.get(i);
            String text = m.getMessage() != null ? m.getMessage() : "";
            if (text.isEmpty()) continue;

            int nextChars = chars + text.length();
            if (added > 0 && (added >= MAX_CONTEXT_MESSAGES || nextChars > MAX_CONTEXT_CHARS)) {
                break;
            }

            String role = m.getName() != null && m.getName().equals(userName) ? "user" : "assistant";
            tail.add(0, new MessageContent(role, text));
            chars = nextChars;
            added++;
        }

        return tail;
    }
}
