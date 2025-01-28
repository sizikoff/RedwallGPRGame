package com.amicus.redwallgprgame;

public class Character {
    private String name;
    private int avatarUrl;
    private String systemMessage;

    public Character(String name, int avatarUrl, String systemMessage) {
        this.name = name;
        this.avatarUrl = avatarUrl;
        this.systemMessage = systemMessage;
    }

    public String getName() {
        return name;
    }

    public int getAvatarUrl() {
        return avatarUrl;
    }

    public String getSystemMessage() {
        return systemMessage;
    }
}

