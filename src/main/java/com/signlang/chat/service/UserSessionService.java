package com.signlang.chat.service;

import org.springframework.stereotype.Service;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory session store for connected WebSocket users.
 * No database required — all data lives in memory.
 */
@Service
public class UserSessionService {

    // Map: sessionId -> WebSocketSession
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    // Map: sessionId -> username
    private final Map<String, String> usernames = new ConcurrentHashMap<>();

    // Map: sessionId -> userId (short identifier)
    private final Map<String, String> userIds = new ConcurrentHashMap<>();

    public void addSession(String sessionId, WebSocketSession session, String username, String userId) {
        sessions.put(sessionId, session);
        usernames.put(sessionId, username);
        userIds.put(sessionId, userId);
    }

    public void removeSession(String sessionId) {
        sessions.remove(sessionId);
        usernames.remove(sessionId);
        userIds.remove(sessionId);
    }

    public Collection<WebSocketSession> getAllSessions() {
        return sessions.values();
    }

    public String getUsername(String sessionId) {
        return usernames.getOrDefault(sessionId, "Unknown");
    }

    public String getUserId(String sessionId) {
        return userIds.getOrDefault(sessionId, sessionId);
    }

    public int getOnlineCount() {
        return sessions.size();
    }

    public boolean isUsernameAvailable(String username) {
        return !usernames.containsValue(username);
    }
}
