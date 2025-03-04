package com.amicus.redwallgprgame;

public class DailyStats {
    private int requestCount;
    private int inputTokens;
    private int outputTokens;

    public void setRequestCount(int requestCount) {
        this.requestCount = requestCount;
    }

    public void setInputTokens(int inputTokens) {
        this.inputTokens = inputTokens;
    }

    public void setOutputTokens(int outputTokens) {
        this.outputTokens = outputTokens;
    }

    public int getRequestCount() {
        return requestCount;
    }

    public int getInputTokens() {
        return inputTokens;
    }

    public int getOutputTokens() {
        return outputTokens;
    }

    // Геттеры и сеттеры
    public int getTotalTokens() {
        return inputTokens + outputTokens;
    }
}
