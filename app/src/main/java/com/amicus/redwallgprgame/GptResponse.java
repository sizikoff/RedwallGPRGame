package com.amicus.redwallgprgame;

import java.util.List;

public class GptResponse {
    private List<Choice> choices;

    public List<Choice> getChoices() {
        return choices;
    }

    public static class Choice {
        private MessageContent message;

        public MessageContent getMessage() {
            return message;
        }
    }

    public static class MessageContent {
        private String role;
        private String content;

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }
    }
}
