package com.signlang.chat.controller;

import com.signlang.chat.handler.ChatWebSocketHandler;
import com.signlang.chat.model.ChatMessage;
import com.signlang.chat.model.SignLanguageRequest;
import com.signlang.chat.model.SignLanguageResponse;
import com.signlang.chat.service.OpenAIService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoint for sign language detection via GPT-4o.
 *
 * Flow:
 *   1. Frontend captures a webcam frame (as base64 image)
 *   2. Sends it here via POST /api/sign-language/detect
 *   3. This controller calls OpenAIService → GPT-4o vision
 *   4. GPT-4o returns a natural language translation
 *   5. The translation is broadcast to ALL chat users via WebSocket
 */
@RestController
@RequestMapping("/api/sign-language")
@CrossOrigin(origins = "*")
public class SignLanguageController {

    private static final Logger log = LoggerFactory.getLogger(SignLanguageController.class);

    @Autowired
    private OpenAIService openAIService;

    @Autowired
    private ChatWebSocketHandler chatWebSocketHandler;

    /**
     * Detect and translate a hand gesture from a webcam frame.
     * Broadcasts the result to all connected chat users.
     */
    @PostMapping("/detect")
    public ResponseEntity<SignLanguageResponse> detectSignLanguage(
            @RequestBody SignLanguageRequest request) {

        log.info("Sign language detection request from user: {}", request.getUsername());

        // Validate input
        if (request.getImageData() == null || request.getImageData().isEmpty()) {
            return ResponseEntity.badRequest().body(
                    SignLanguageResponse.builder()
                            .success(false)
                            .error("Image data is required")
                            .build()
            );
        }

        // Call GPT-4o via OpenAIService
        SignLanguageResponse response = openAIService.translateSignLanguage(request.getImageData());

        // If translation succeeded and it's not empty, broadcast to chat room
        if (response.isSuccess()
                && response.getTranslatedMessage() != null
                && !response.getTranslatedMessage().isEmpty()
                && !response.getTranslatedMessage().equalsIgnoreCase("No gesture detected")) {

            String username = request.getUsername() != null ? request.getUsername() : "Anonymous";
            String userId   = request.getUserId()   != null ? request.getUserId()   : "unknown";

            ChatMessage signMsg = ChatMessage.createSignLanguageMessage(
                    username,
                    userId,
                    response.getTranslatedMessage(),
                    response.getGestureDescription()
            );

            //chatWebSocketHandler.broadcastToAll(signMsg);
            log.info("Broadcasted sign language translation: [{}] → {}", 
                     response.getGestureDescription(), response.getTranslatedMessage());
        }

        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("{\"status\":\"OK\",\"module\":\"Sign Language LLM Detector\"}");
    }
}
