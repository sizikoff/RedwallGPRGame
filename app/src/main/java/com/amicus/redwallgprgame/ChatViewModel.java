package com.amicus.redwallgprgame;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
public class    ChatViewModel extends ViewModel {
    // Храним локально больше, но в модель отправляем ограниченный хвост,
    // чтобы не раздувать токены и стоимость.
    private static final int MAX_LOCAL_HISTORY_MESSAGES = 200;
    private static final int MAX_CONTEXT_MESSAGES = 16;
    private static final int MAX_CONTEXT_CHARS = 1600;

    private static final String[] INITIAL_MOODS = new String[]{
            "Спокойно",
            "Радостно",
            "Взволнован(а)",
            "Задумчиво",
            "Нежно"
    };

    private MutableLiveData<List<Message>> messages = new MutableLiveData<>(new ArrayList<>());
    private final ChatRepository chatRepository = new ChatRepository(ApiClient.create());
    private Character activeCharacter;
    private Character guestCharacter;

    private String userName;
    private String gender;
    private MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private List<Message> messageHistory = new ArrayList<>();
    private MutableLiveData<Integer> relationshipLevel = new MutableLiveData<>(0);
    private MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private MutableLiveData<String> progressText = new MutableLiveData<>();
    private MutableLiveData<String> tokensInfo = new MutableLiveData<>();
    private MutableLiveData<String> moodText = new MutableLiveData<>("Спокойно");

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

    public LiveData<String> getMoodText() {
        return moodText;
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

        // Выбираем "гостевого" персонажа, который иногда может вмешиваться в беседу
        guestCharacter = CharacterRepository.getRandomCharacter();
        if (guestCharacter != null && activeCharacter != null
                && guestCharacter.getName().equals(activeCharacter.getName())) {
            // Пробуем ещё раз, чтобы гость отличался от активного персонажа
            Character another = CharacterRepository.getRandomCharacter();
            if (another != null && !another.getName().equals(activeCharacter.getName())) {
                guestCharacter = another;
            }
        }

        if (activeCharacter != null) {
            if (relationshipStore == null) {
                relationshipStore = new RelationshipStore(context);
            }
            int savedLevel = relationshipStore.getLevel(activeCharacter.getName());
            activeCharacter.setRelationshipLevel(savedLevel);
            addSystemMessage(activeCharacter.getSystemMessage());
            setRandomInitialMood();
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

        // Пользователь может сам "позвать" другого персонажа по имени
        maybeSummonCharacter(userMessage);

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

                SpeakerResult result = detectSpeaker(fullResponse.toString());
                Character speakerLocal = activeCharacter;
                if ("guest".equals(result.role) && guestCharacter != null) {
                    speakerLocal = guestCharacter;
                }

                final int avatarRes = speakerLocal != null
                        ? speakerLocal.getAvatarUrl()
                        : (activeCharacter != null ? activeCharacter.getAvatarUrl() : 0);

                final String speakerName = speakerLocal != null
                        ? speakerLocal.getName()
                        : (activeCharacter != null ? activeCharacter.getName() : "");

                final String content = result.content;

                uiHandler.post(() -> {
                    List<Message> updatedMessages = new ArrayList<>(messages.getValue());
                    if (responseMessageIndex >= 0 && responseMessageIndex < updatedMessages.size()) {
                        updatedMessages.set(
                                responseMessageIndex,
                                new Message(avatarRes, speakerName, content)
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
                applyFinalResponseSegments(responseMessageIndex, finalResponse);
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

    public void injectIncomingMessage(String characterName, String text) {
        if (text == null || text.trim().isEmpty()) return;

        Character speaker = null;
        if (characterName != null) {
            // если активный персонаж совпадает по имени — используем его
            if (activeCharacter != null && characterName.equalsIgnoreCase(activeCharacter.getName())) {
                speaker = activeCharacter;
            } else if (guestCharacter != null && characterName.equalsIgnoreCase(guestCharacter.getName())) {
                speaker = guestCharacter;
            } else {
                speaker = CharacterRepository.getCharacter(characterName);
            }
        }
        if (speaker == null) {
            speaker = activeCharacter;
        }
        if (speaker == null) return;

        List<Message> current = new ArrayList<>(messages.getValue());
        current.add(new Message(speaker.getAvatarUrl(), speaker.getName(), text));
        messages.setValue(current);

        messageHistory.add(new Message(speaker.getAvatarUrl(), speaker.getName(), text));
        trimLocalHistoryIfNeeded();
    }

    public void summarizeDay() {
        if (activeCharacter == null) return;

        List<MessageContent> chatMessages = new ArrayList<>();
        StringBuilder system = new StringBuilder();
        system.append("Ты — персонаж по имени ")
                .append(activeCharacter.getName())
                .append(". Кратко и тепло подведи итоги сегодняшнего общения с пользователем. ")
                .append("Сделай 3-6 предложений на русском языке, говори от первого лица персонажа. ")
                .append("Не перечисляй все сообщения, а опиши общее настроение, важные моменты и пожелание на будущее. ");
        system.append("Если разговоров сегодня было мало, просто мягко поприветствуй и скажи, что рада/рад общению.");

        chatMessages.add(new MessageContent("system", system.toString()));
        chatMessages.addAll(buildContextTail());

        GptRequest request = new GptRequest("deepseek-chat", chatMessages);

        chatRepository.completeChat(request, new ChatRepository.CompletionListener() {
            @Override
            public void onCompleted(String content, int promptTokens, int completionTokens) {
                if (content == null || content.trim().isEmpty()) return;
                String finalText = content.trim();

                uiHandler.post(() -> {
                    List<Message> current = new ArrayList<>(messages.getValue());
                    current.add(new Message(
                            activeCharacter.getAvatarUrl(),
                            activeCharacter.getName(),
                            finalText
                    ));
                    messages.setValue(current);
                });

                if (promptTokens > 0 || completionTokens > 0) {
                    updateTokenStats(promptTokens, completionTokens);
                }
            }

            @Override
            public void onError(String userMessage, Throwable t) {
                errorMessage.postValue(userMessage);
            }
        });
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
            updateMood(change);
        }
    }

    public void resetActiveRelationship() {
        if (activeCharacter == null) return;
        activeCharacter.setRelationshipLevel(0);
        if (relationshipStore != null) {
            relationshipStore.resetLevel(activeCharacter.getName());
        }
        buildSystemMessage();
        setRandomInitialMood();
    }

    public void resetAllRelationships() {
        if (relationshipStore != null) {
            relationshipStore.resetAll();
        }
        if (activeCharacter != null) {
            activeCharacter.setRelationshipLevel(0);
            buildSystemMessage();
            setRandomInitialMood();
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
        if (guestCharacter != null) {
            updatedSystemMessage += " В вашей беседе участвуют два персонажа: "
                    + activeCharacter.getName()
                    + " (главный собеседник) и "
                    + guestCharacter.getName()
                    + " (гость, который иногда вмешивается в разговор). "
                    + "Каждый ответ ДОЛЖЕН начинаться с имени говорящего и двоеточия, строго в одном из форматов: \""
                    + activeCharacter.getName() + ": ...\" или \""
                    + guestCharacter.getName() + ": ...\". "
                    + "Обычно отвечает " + activeCharacter.getName() + ", а "
                    + guestCharacter.getName()
                    + " время от времени случайно добавляет одну-две реплики от своего лица, может \"проходить мимо\", подшучивать или поддерживать беседу, но всегда учитывает контекст диалога.";
        }
        Log.d("SYSTEM_MSG", "Final message: " + updatedSystemMessage);
        return updatedSystemMessage;
    }

    private static class SpeakerResult {
        final String role; // "main" или "guest"
        final String content;

        SpeakerResult(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    private SpeakerResult detectSpeaker(String fullText) {
        if (fullText == null) {
            return new SpeakerResult("main", "");
        }

        String text = fullText;
        // Убираем ведущие пробелы/переводы строк
        text = text.replaceFirst("^[\\s\\n\\r]+", "");

        String mainName = activeCharacter != null ? activeCharacter.getName() : null;
        String guestName = guestCharacter != null ? guestCharacter.getName() : null;

        if (guestName != null && text.startsWith(guestName + ":")) {
            String content = text.substring((guestName + ":").length()).replaceFirst("^[\\s]+", "");
            return new SpeakerResult("guest", content);
        }

        if (mainName != null && text.startsWith(mainName + ":")) {
            String content = text.substring((mainName + ":").length()).replaceFirst("^[\\s]+", "");
            return new SpeakerResult("main", content);
        }

        // По умолчанию считаем, что говорит основной персонаж
        return new SpeakerResult("main", text);
    }

    private void applyFinalResponseSegments(int responseMessageIndex, String fullText) {
        // Разбиваем полный ответ на сегменты по говорящим и отображаем их отдельными сообщениями.
        String mainName = activeCharacter != null ? activeCharacter.getName() : null;
        String guestName = guestCharacter != null ? guestCharacter.getName() : null;

        List<Message> segments = new ArrayList<>();

        if (mainName == null || !fullText.startsWith(mainName + ":") &&
                (guestName == null || !fullText.startsWith(guestName + ":"))) {
            // Нет явной схемы "Имя: текст" — считаем, что это один ответ основного персонажа.
            if (activeCharacter != null) {
                String content = fullText.trim();
                if (!content.isEmpty()) {
                    segments.add(new Message(
                            activeCharacter.getAvatarUrl(),
                            activeCharacter.getName(),
                            content
                    ));
                }
            }
        } else {
            int i = 0;
            int n = fullText.length();
            while (i < n) {
                Character currentSpeaker = null;
                String currentName = null;

                if (guestName != null && fullText.startsWith(guestName + ":", i)) {
                    currentSpeaker = guestCharacter;
                    currentName = guestName;
                } else if (mainName != null && fullText.startsWith(mainName + ":", i)) {
                    currentSpeaker = activeCharacter;
                    currentName = mainName;
                }

                if (currentSpeaker == null) {
                    break;
                }

                i += currentName.length() + 1; // имя + ':'
                while (i < n && java.lang.Character.isWhitespace(fullText.charAt(i))) {
                    i++;
                }

                int nextLabelPos = n;
                if (mainName != null) {
                    int pos = fullText.indexOf(mainName + ":", i);
                    if (pos != -1 && pos < nextLabelPos) nextLabelPos = pos;
                }
                if (guestName != null) {
                    int pos = fullText.indexOf(guestName + ":", i);
                    if (pos != -1 && pos < nextLabelPos) nextLabelPos = pos;
                }

                String content = fullText.substring(i, nextLabelPos).trim();
                if (!content.isEmpty()) {
                    segments.add(new Message(
                            currentSpeaker.getAvatarUrl(),
                            currentSpeaker.getName(),
                            content
                    ));
                }
                i = nextLabelPos;
            }
        }

        if (segments.isEmpty()) {
            return;
        }

        // Обновляем список сообщений в UI: вместо одного "плейсхолдера" вставляем все сегменты.
        uiHandler.post(() -> {
            List<Message> current = new ArrayList<>(messages.getValue());
            if (responseMessageIndex >= 0 && responseMessageIndex < current.size()) {
                current.remove(responseMessageIndex);
                current.addAll(responseMessageIndex, segments);
                messages.setValue(current);
            }
        });

        // Обновляем историю контекста
        for (Message m : segments) {
            messageHistory.add(new Message(m.getAvatarUrl(), m.getName(), m.getMessage()));
        }
        trimLocalHistoryIfNeeded();

        // Если в первом сегменте говорит основной персонаж — проверяем, не "зовёт" ли он кого-то.
        Message first = segments.get(0);
        if (first.getName() != null && activeCharacter != null &&
                first.getName().equals(activeCharacter.getName())) {
            maybeSummonCharacter(first.getMessage());
        }
    }

    private Character detectSummonedCharacter(String text) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;

        String lower = trimmed.toLowerCase(Locale.ROOT);

        // Ищем глаголы "позвать"
        boolean hasSummonVerb =
                lower.contains("позову") ||
                lower.contains("позвать") ||
                lower.contains("позову-ка") ||
                lower.contains("позову ка") ||
                lower.contains("зову") ||
                lower.contains("позови") ||
                lower.contains("позвать сюда") ||
                lower.contains("приведу") ||
                lower.contains("приглашу");

        if (!hasSummonVerb) return null;

        List<String> allNames = CharacterRepository.getAllCharacterNames();
        if (allNames == null || allNames.isEmpty()) return null;

        for (String name : allNames) {
            if (name == null) continue;
            if (activeCharacter != null && name.equalsIgnoreCase(activeCharacter.getName())) {
                continue; // не зовём самого себя
            }
            String nameLower = name.toLowerCase(Locale.ROOT);
            if (lower.contains(nameLower)) {
                Character found = CharacterRepository.getCharacter(name);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void setRandomInitialMood() {
        if (INITIAL_MOODS.length == 0) {
            moodText.setValue("Спокойно");
            return;
        }
        int idx = new Random().nextInt(INITIAL_MOODS.length);
        moodText.setValue(INITIAL_MOODS[idx]);
    }

    private void updateMood(int lastDelta) {
        if (activeCharacter == null) {
            moodText.setValue("Спокойно");
            return;
        }
        int level = activeCharacter.getRelationshipLevel();
        String mood;
        if (level < 0) {
            mood = "Обижен(а)";
        } else if (lastDelta > 0) {
            mood = "Радостно";
        } else if (lastDelta < 0) {
            mood = "Расстроен(а)";
        } else if (level >= 10) {
            mood = "Нежно";
        } else {
            // нейтральный случай — оставляем предыдущее (часто это случайно выбранное стартовое)
            return;
        }
        moodText.setValue(mood);
    }

    private void maybeSummonCharacter(String sourceText) {
        Character summoned = detectSummonedCharacter(sourceText);
        if (summoned == null) return;

        final String callerName = activeCharacter != null ? activeCharacter.getName() : "Персонаж";
        final String summonedName = summoned.getName();

        // Системное сообщение в чат
        String systemLine = callerName + " ушёл(ушла) за " + summonedName;
        List<Message> current = new ArrayList<>(messages.getValue());
        current.add(new Message(
                activeCharacter != null ? activeCharacter.getAvatarUrl() : R.drawable.ic_launcher_foreground,
                callerName,
                systemLine
        ));
        messages.setValue(current);

        // Через небольшую задержку "приходит" приглашённый персонаж с первой репликой
        uiHandler.postDelayed(() -> {
            String firstLine = "Привет, я " + summonedName + ". Ты меня звал(а)?";
            injectIncomingMessage(summonedName, firstLine);
        }, 1500);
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
