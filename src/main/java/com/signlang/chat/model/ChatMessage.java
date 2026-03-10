package com.signlang.chat.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatMessage {

    public enum MessageType {
        CHAT,           // Regular text message
        SIGN_LANGUAGE,  // Sign language translated message
        JOIN,           // User joined event
        LEAVE,          // User left event
        SYSTEM,         // System notification
        ERROR           // Error message
    }

    private MessageType type;
    private String content;
    private String sender;
    private String userId;
    private String timestamp;
    private String originalGesture; // Description of detected gesture (for sign language msgs)

    public static ChatMessage createChatMessage(String sender, String userId, String content) {
        return ChatMessage.builder()
                .type(MessageType.CHAT)
                .sender(sender)
                .userId(userId)
                .content(content)
                .timestamp(now())
                .build();
    }

    public static ChatMessage createSignLanguageMessage(String sender, String userId,
                                                         String translatedContent, String gesture) {
        return ChatMessage.builder()
                .type(MessageType.SIGN_LANGUAGE)
                .sender(sender)
                .userId(userId)
                .content(translatedContent)
                .originalGesture(gesture)
                .timestamp(now())
                .build();
    }

    public static ChatMessage createJoinMessage(String sender, String userId) {
        return ChatMessage.builder()
                .type(MessageType.JOIN)
                .sender(sender)
                .userId(userId)
                .content(sender + " has joined the conversation")
                .timestamp(now())
                .build();
    }

    public static ChatMessage createLeaveMessage(String sender, String userId) {
        return ChatMessage.builder()
                .type(MessageType.LEAVE)
                .sender(sender)
                .userId(userId)
                .content(sender + " has left the conversation")
                .timestamp(now())
                .build();
    }

    public static ChatMessage createSystemMessage(String content) {
        return ChatMessage.builder()
                .type(MessageType.SYSTEM)
                .sender("System")
                .content(content)
                .timestamp(now())
                .build();
    }

    public static ChatMessage createErrorMessage(String content) {
        return ChatMessage.builder()
                .type(MessageType.ERROR)
                .sender("System")
                .content(content)
                .timestamp(now())
                .build();
    }

    private static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }
}
