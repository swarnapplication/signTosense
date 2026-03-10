package com.signlang.chat.controller;

import com.signlang.chat.service.UserSessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@CrossOrigin(origins = "*")
public class ChatController {

    @Autowired
    private UserSessionService userSessionService;

    /**
     * Get the number of users currently online.
     */
    @GetMapping("/users/count")
    public ResponseEntity<Map<String, Object>> getOnlineCount() {
        return ResponseEntity.ok(Map.of(
                "onlineCount", userSessionService.getOnlineCount()
        ));
    }
}
