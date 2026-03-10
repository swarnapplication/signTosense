package com.signlang.chat.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.signlang.chat.model.ChatMessage;
import com.signlang.chat.service.UserSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;

/**
 * WebSocket handler for the real-time chat room.
 * Handles JOIN, CHAT, SIGN_LANGUAGE message types and broadcasts to all connected users.
 */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    @Autowired
    private UserSessionService userSessionService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        log.info("New WebSocket connection: {}", session.getId());
        // Client must send a JOIN message with username to register
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            JsonNode payload = objectMapper.readTree(message.getPayload());
            String type = payload.path("type").asText();

            switch (type) {
                case "JOIN" -> handleJoin(session, payload);
                case "CHAT" -> handleChat(session, payload);
                case "SIGN_LANGUAGE" -> handleSignLanguageBroadcast(session, payload);
                default -> log.warn("Unknown message type: {}", type);
            }

        } catch (Exception e) {
            log.error("Error handling WebSocket message", e);
            sendToSession(session, ChatMessage.createErrorMessage("Server error: " + e.getMessage()));
        }
    }

    /**
     * Register the user's username and broadcast join notification.
     */
    private void handleJoin(WebSocketSession session, JsonNode payload) {
        String username = payload.path("username").asText("Anonymous").trim();
        String userId   = payload.path("userId").asText(session.getId());

        if (username.isEmpty()) username = "Anonymous";

        // Append suffix if username taken
        if (!userSessionService.isUsernameAvailable(username)) {
            username = username + "_" + (int)(Math.random() * 1000);
        }

        userSessionService.addSession(session.getId(), session, username, userId);
        log.info("User joined: {} (session: {})", username, session.getId());

        // Notify everyone
        ChatMessage joinMsg = ChatMessage.createJoinMessage(username, userId);
        broadcastToAll(joinMsg);

        // Tell the new user how many people are online
        ChatMessage countMsg = ChatMessage.createSystemMessage(
                "Welcome " + username + "! There are " + userSessionService.getOnlineCount() + " user(s) online."
        );
        sendToSession(session, countMsg);
    }

    /**
     * Broadcast a regular text chat message to everyone.
     */
    private void handleChat(WebSocketSession session, JsonNode payload) {
        String content  = payload.path("content").asText("").trim();
        String username = userSessionService.getUsername(session.getId());
        String userId   = userSessionService.getUserId(session.getId());

        if (content.isEmpty()) return;

        ChatMessage chatMsg = ChatMessage.createChatMessage(username, userId, content);
        broadcastToAll(chatMsg);
        log.info("Chat [{}]: {}", username, content);
    }

    /**
     * Broadcast a sign language translation message (result from LLM) to all users.
     * The REST controller calls this via a separate REST endpoint, but clients can also
     * push translated results through WebSocket for low-latency broadcast.
     */
    private void handleSignLanguageBroadcast(WebSocketSession session, JsonNode payload) {
        String username    = userSessionService.getUsername(session.getId());
        String userId      = userSessionService.getUserId(session.getId());
        String translation = payload.path("content").asText("");
        String gesture     = payload.path("gesture").asText("Sign Language");

        if (translation.isEmpty() || translation.equals("No gesture detected")) return;

        ChatMessage signMsg = ChatMessage.createSignLanguageMessage(username, userId, translation, gesture);
        broadcastToAll(signMsg);
        log.info("Sign Language [{}] {}: {}", username, gesture, translation);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String username = userSessionService.getUsername(session.getId());
        String userId   = userSessionService.getUserId(session.getId());

        userSessionService.removeSession(session.getId());
        log.info("User disconnected: {} ({})", username, status);

        if (!username.equals("Unknown")) {
            ChatMessage leaveMsg = ChatMessage.createLeaveMessage(username, userId);
            broadcastToAll(leaveMsg);

            ChatMessage countMsg = ChatMessage.createSystemMessage(
                    userSessionService.getOnlineCount() + " user(s) remaining online."
            );
            broadcastToAll(countMsg);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("WebSocket transport error for session {}: {}", session.getId(), exception.getMessage());
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    public void broadcastToAll(ChatMessage message) {
        try {
            String json = objectMapper.writeValueAsString(message);
            TextMessage textMessage = new TextMessage(json);

           for (var wsSession : userSessionService.getAllSessions()) {
                if (wsSession.isOpen()) {
                    try {
                        synchronized (wsSession) {
                            wsSession.sendMessage(textMessage);
                        }
                    } catch (IOException e) {
                        log.error("Error sending to session {}: {}", wsSession.getId(), e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error broadcasting message", e);
        }
    }

    private void sendToSession(WebSocketSession session, ChatMessage message) {
        try {
            if (session.isOpen()) {
                String json = objectMapper.writeValueAsString(message);
                synchronized (session) {
                    session.sendMessage(new TextMessage(json));
                }
            }
        } catch (Exception e) {
            log.error("Error sending to session {}: {}", session.getId(), e.getMessage());
        }
    }
}
