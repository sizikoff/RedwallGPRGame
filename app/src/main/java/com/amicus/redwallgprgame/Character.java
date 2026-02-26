package com.amicus.redwallgprgame;

    public class Character {
    private String name;
    private int avatarUrl;
    private String systemMessage;

    //private int relationshipLevel = (int) (Math.random() * 27);
    private int relationshipLevel = 0; // Уровень отношений (начинаем с 0)


    public Character(String name, int avatarUrl, String systemMessage) {
        this.name = name;
        this.avatarUrl = avatarUrl;
        this.systemMessage = systemMessage;
    }

    public String getName() {
        return name;
    }

    public void setSystemMessage(String systemMessage) {
        this.systemMessage = systemMessage;
    }

    public int getAvatarUrl() {
        return avatarUrl;
    }

    public String getSystemMessage() {
        return systemMessage;
    }
    // Геттер
    public int getRelationshipLevel() {
        return relationshipLevel;
    }

    // Метод для изменения уровня отношений
    public void updateRelationshipLevel(int change) {
        relationshipLevel += change;
    }

    // Метод для сброса уровня отношений (опционально)
    public void resetRelationshipLevel() {
        relationshipLevel = 0;
    }

    public void setRelationshipLevel(int relationshipLevel) {
        this.relationshipLevel = relationshipLevel;
    }

}

