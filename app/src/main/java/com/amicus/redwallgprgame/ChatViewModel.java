package com.amicus.redwallgprgame;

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

    public ChatViewModel() {
        // Задаем активного персонажа
        activeCharacter = CharacterRepository.getCharacter("Поздняя Роза");
        if (activeCharacter != null) {
            addSystemMessage(activeCharacter.getSystemMessage());
        }
    }

    public LiveData<List<Message>> getMessages() {
        return messages;
    }

    public void sendMessage(String userMessage) {
        List<Message> currentMessages = new ArrayList<>(messages.getValue());
        currentMessages.add(new Message(R.drawable.ic_launcher_foreground, "You", userMessage));
        messages.setValue(currentMessages);

        // Формируем запрос к ChatGPT
        List<MessageContent> chatMessages = new ArrayList<>();
        chatMessages.add(new MessageContent("system", activeCharacter.getSystemMessage()));
        chatMessages.add(new MessageContent("user", userMessage));

        GptRequest request = new GptRequest("gpt-4o-mini", chatMessages, 100);

        chatGptApi.getResponse(request).enqueue(new Callback<GptResponse>() {
            @Override
            public void onResponse(Call<GptResponse> call, Response<GptResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    String botReply = response.body().getChoices().get(0).getMessage().getContent();
                    botReply = botReply.length() > 100 ? botReply.substring(0, 100) : botReply;
                    currentMessages.add(new Message(activeCharacter.getAvatarUrl(), activeCharacter.getName(), botReply));
                    messages.setValue(currentMessages);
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
}

