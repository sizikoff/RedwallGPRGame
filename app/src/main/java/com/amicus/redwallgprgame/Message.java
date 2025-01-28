package com.amicus.redwallgprgame;

public class Message {
    private int avatarUrl;
    private String name;
    private String message;

    public Message(int avatarUrl, String name, String message) {
        this.avatarUrl = avatarUrl;
        this.name = name;
        this.message = message;
    }

    public int getAvatarUrl() {
        return avatarUrl;
    }

    public String getName() {
        return name;
    }

    public String getMessage() {
        return message;
    }
}
