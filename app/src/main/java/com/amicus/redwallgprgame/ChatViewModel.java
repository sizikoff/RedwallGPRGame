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
        updateActiveCharacter();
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
        if (messageHistory.size() > 3) {
            messageHistory.remove(0);
        }

        // Формируем запрос к ChatGPT
        List<MessageContent> chatMessages = new ArrayList<>();
        chatMessages.add(new MessageContent("system", activeCharacter.getSystemMessage()));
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
            Log.d("Relationship", "Уровень отношений с " + activeCharacter.getName() + ": " + activeCharacter.getRelationshipLevel());
        }
    }

    // Геттер для активного персонажа
    public Character getActiveCharacter() {
        return activeCharacter;
    }


    private void updateActiveCharacter() {
        if (userName != null && !userName.isEmpty() && gender != null) {
            // Выбираем персонажа с учетом имени пользователя
            activeCharacter = CharacterRepository.getCharacterWithUserName(activeCharacter.getName(), userName, gender);
        }
    }
}

