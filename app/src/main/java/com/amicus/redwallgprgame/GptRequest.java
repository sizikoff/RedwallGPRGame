package com.amicus.redwallgprgame;

import java.util.List;

public class GptRequest {
    private String model;
    private List<MessageContent> messages;
    private boolean stream;

    public GptRequest(String model, List<MessageContent> messages, boolean stream) {
        this.model = model;
        this.messages = messages;
        this.stream = stream;
    }

    // Конструктор для обратной совместимости
    public GptRequest(String model, List<MessageContent> messages) {
        this(model, messages, false);
    }
}


