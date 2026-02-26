package com.amicus.redwallgprgame;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class PromptBuilder {
    private PromptBuilder() {}

    public static String buildSystemPrompt(
            Character character,
            String userName,
            String gender,
            String relationshipText
    ) {
        if (character == null) return "";

        String base = character.getSystemMessage() != null ? character.getSystemMessage() : "";
        String safeUserName = userName != null ? userName : "";
        String safeGender = gender != null ? gender : "";
        String safeRelationship = relationshipText != null ? relationshipText : "";

        return base
                + "Твоего собеседника зовут: " + safeUserName
                + ".Пол: " + safeGender
                + ".Текущий уровень отношений: " + safeRelationship
                + ".Стиль общения: неформальный (обращение на 'ты')"
                + ".Ответы должны соответствовать характеру персонажа.И уровню твоих отношений с персонажем."
                + "Также учитывайте иногда текущее время "
                + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                + " в зависимости от сообщения";
    }
}

