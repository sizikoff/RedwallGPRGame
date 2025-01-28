package com.amicus.redwallgprgame;

import java.util.List;

public class GptRequest {
    private String model;
    private List<MessageContent> messages;
    private int max_tokens;

    public GptRequest(String model, List<MessageContent> messages, int maxTokens) {
        this.model = model;
        this.messages = messages;
        this.max_tokens = maxTokens;
    }
}
