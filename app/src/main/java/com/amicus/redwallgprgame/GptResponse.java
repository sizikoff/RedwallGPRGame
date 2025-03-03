package com.amicus.redwallgprgame;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class GptResponse {
    private List<Choice> choices;
    private Usage usage; // Добавляем новый класс


    public List<Choice> getChoices() {
        return choices;
    }

    public static class Choice {
        private Message message;

        public Message getMessage() {
            return message;
        }

    }

    public static class Message { // Добавили вложенный класс Message
        private String role;
        private String content;

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }
    }
    public static class Usage {
        @SerializedName("prompt_tokens")
        private int promptTokens;

        @SerializedName("completion_tokens")
        private int completionTokens;

        public int getPromptTokens() { return promptTokens; }
        public int getCompletionTokens() { return completionTokens; }


    }

    public Usage getUsage() { return usage; }

}
