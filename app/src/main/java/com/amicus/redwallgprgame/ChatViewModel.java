package com.amicus.redwallgprgame;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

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

    private List<Message> messageHistory = new ArrayList<>();
    private MutableLiveData<Integer> relationshipLevel = new MutableLiveData<>(0); // LiveData для уровня отношений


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

    public void sendMessage(String userMessage) {
        List<Message> currentMessages = new ArrayList<>(messages.getValue());
        currentMessages.add(new Message(R.drawable.ic_launcher_foreground, "You", userMessage));
        messages.setValue(currentMessages);

        // Анализируем сообщение пользователя
        if (userMessage.contains("спасибо")) {
            updateRelationshipLevel(1);// Увеличиваем уровень за доброжелательность
        } else if (userMessage.contains("милая")) {
            updateRelationshipLevel(2);// Увеличиваем уровень за доброжелательность

        } else if (userMessage.contains("глупая") || userMessage.contains("отстань")) {
            updateRelationshipLevel(-1); // Уменьшаем уровень за грубость
        }

        // Обновляем историю сообщений
        messageHistory.add(new Message(activeCharacter.getAvatarUrl(), "user", userMessage));
        Log.d("Message", "Получено сообщение: " + userMessage);
        if (messageHistory.size() > 3) {
            messageHistory.remove(0);
        }

        // Формируем запрос к ChatGPT
        List<MessageContent> chatMessages = new ArrayList<>();
        chatMessages.add(new MessageContent("system", updateSystemMessage()));
        // chatMessages.add(new MessageContent("user", userMessage));

        for (Message message : messageHistory) {
            String role = message.getName().equals("You") ? "user" : "assistant";
            chatMessages.add(new MessageContent(role, message.getMessage()));
        }

        GptRequest request = new GptRequest("gpt-4o-mini", chatMessages, 300);

        chatGptApi.getResponse(request).enqueue(new Callback<GptResponse>() {
            @Override
            public void onResponse(Call<GptResponse> call, Response<GptResponse> response) {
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
                }
            }

            @Override
            public void onFailure(Call<GptResponse> call, Throwable t) {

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
        int level = activeCharacter.getRelationshipLevel();;
        Log.d("Relationship", "Текущий уровень String getRelationshipLevelText(): " + level);

        if (level < 0) {
            return "Враждебно";
        } else if (level >= 0 && level <= 3) {
            return "Нейтрально";
        } else if (level >= 4 && level <= 7) {
            return "Дружелюбно";
        } else if (level >= 8 && level <= 12) {
            return "Близкие друзья";
        } else if (level >= 13) {
            return "Романтические отношения";
        } else {
            return "Неизвестно";
        }
    }
    private String updateSystemMessage() {
        if (activeCharacter != null) {
            // Получаем актуальное значение уровня отношений прямо из объекта activeCharacter
            String relationshipText = getRelationshipLevelText();

            // Формируем строку с добавлением имени, пола и уровня отношений
            String updatedSystemMessage = activeCharacter.getSystemMessage() +
                    "Твоего собеседника зовут: " + userName +
                    ".Его пол: " + gender  +
                    ".Твой уровень общения с ним" + ": " + relationshipText +
                    ".Общайся с ним, исходя из текущих взаимоотношений.";

            return updatedSystemMessage;
        }
        return "";  // Если activeCharacter равен null, возвращаем пустую строку
    }


}

