package com.signlang.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.signlang.chat.model.SignLanguageResponse;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * OpenAI GPT-4o Vision Service.
 *
 * This service sends webcam frames to GPT-4o and asks it to interpret
 * hand gestures and sign language — returning natural language responses
 * like "Yes, I am OK" instead of letter-by-letter detection.
 *
 * NO hardcoded gesture calculations are used here.
 * All interpretation is delegated entirely to the LLM.
 */
@Service
public class OpenAIService {

    private static final Logger log = LoggerFactory.getLogger(OpenAIService.class);

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String GPT_4O_MODEL   = "gpt-4o";
    private static final MediaType JSON_TYPE    = MediaType.get("application/json; charset=utf-8");

    @Value("${openai.api.key}")
    private String openAiApiKey;

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public OpenAIService() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Translates a hand gesture from a webcam frame image using GPT-4o vision.
     *
     * @param base64ImageData Full data URL (e.g., data:image/jpeg;base64,/9j/4AAQ...)
     * @return SignLanguageResponse with the natural language translation
     */
    public SignLanguageResponse translateSignLanguage(String base64ImageData) {
        try {
            // Build the GPT-4o request payload
            String requestBody = buildRequestPayload(base64ImageData);

            Request request = new Request.Builder()
                    .url(OPENAI_API_URL)
                    .addHeader("Authorization", "Bearer " + openAiApiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(requestBody, JSON_TYPE))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "Unknown error";
                    log.error("OpenAI API error {}: {}", response.code(), errorBody);
                    return SignLanguageResponse.builder()
                            .success(false)
                            .error("OpenAI API returned error: " + response.code())
                            .build();
                }

                String responseBody = response.body().string();
                System.out.println("##################### Response:"+responseBody);
                return parseOpenAIResponse(responseBody);
            }

        } catch (Exception e) {
            log.error("Error calling OpenAI API", e);
            return SignLanguageResponse.builder()
                    .success(false)
                    .error("Failed to call OpenAI API: " + e.getMessage())
                    .build();
        }
    }

    /**
     * Builds the JSON payload for GPT-4o vision with a specialized system prompt
     * that instructs the model to interpret sign language holistically and return
     * meaningful natural-language phrases — not individual letter detections.
     */
    private String buildRequestPayload(String base64ImageData) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", GPT_4O_MODEL);
        root.put("max_tokens", 300);

        ArrayNode messages = root.putArray("messages");

        // ── System Message ─────────────────────────────────────────────────────────
        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content",
                "You are an expert sign language interpreter with deep knowledge of ASL (American Sign Language), " +
                "BSL (British Sign Language), ISL (Indian Sign Language), and universal hand gesture communication. " +
                "\n\n" +
                "Your task is to analyze hand gestures and body language from webcam images and translate them " +
                "into natural, meaningful English phrases or sentences — NOT individual letters or finger-spelling. " +
                "\n\n" +
                "CRITICAL RULES:\n" +
                "1. Always respond with a natural, expressive phrase or sentence that captures the full intent " +
                "   of the gesture (e.g., 'Yes, I am OK' for thumbs up, 'Please wait a moment' for open palm, etc.)\n" +
                "2. Never return individual letters. Never return 'A', 'B', 'C' etc.\n" +
                "3. Think holistically — consider the whole hand shape, finger positions, wrist orientation, " +
                "   movement context, and facial expression if visible.\n" +
                "4. If the gesture is unclear or no hands are visible, respond with: 'No gesture detected'\n" +
                "5. Be expressive and natural. Your translation should feel like something a real person would say.\n" +
                "6. Return ONLY a JSON object with these two fields:\n" +
                "   - 'gesture': a short name for the gesture you detected (e.g., 'Thumbs Up', 'Peace Sign', 'Stop')\n" +
                "   - 'translation': the natural language phrase/sentence meaning of that gesture\n" +
                "\n" +
                "Examples of good translations:\n" +
                "- Thumbs Up → { \"gesture\": \"Thumbs Up\", \"translation\": \"Yes, I am absolutely OK!\" }\n" +
                "- Peace/V Sign → { \"gesture\": \"Peace Sign\", \"translation\": \"Peace and love to everyone!\" }\n" +
                "- Open Palm (Stop) → { \"gesture\": \"Stop Gesture\", \"translation\": \"Please stop and wait.\" }\n" +
                "- Pointing Up → { \"gesture\": \"Index Point Up\", \"translation\": \"Look up there! That's the one.\" }\n" +
                "- Wave → { \"gesture\": \"Wave\", \"translation\": \"Hello! Great to see you!\" }\n" +
                "- Thumbs Down → { \"gesture\": \"Thumbs Down\", \"translation\": \"No, I don't agree with that.\" }\n" +
                "- Fist → { \"gesture\": \"Raised Fist\", \"translation\": \"Stay strong! We can do this together!\" }\n" +
                "- OK Sign (fingers circle) → { \"gesture\": \"OK Sign\", \"translation\": \"Everything is perfect!\" }\n" +
                "- Hand Over Heart → { \"gesture\": \"Hand Over Heart\", \"translation\": \"I promise. I truly mean it.\" }\n" +
                "- Pinky Out → { \"gesture\": \"Pinky Promise\", \"translation\": \"I pinky promise, I will keep my word!\" }\n" +
                "- Clapping → { \"gesture\": \"Clapping\", \"translation\": \"Excellent work! I am very impressed!\" }\n" +
                "- Crossed Fingers → { \"gesture\": \"Crossed Fingers\", \"translation\": \"Let's hope for the best!\" }\n" +
                "- Calling Me (pinky+thumb) → { \"gesture\": \"Call Me\", \"translation\": \"Call me, let's talk soon!\" }\n" +
                "\n" +
                "Return ONLY valid JSON. No explanations outside the JSON object."
        );

        // ── User Message with Image ────────────────────────────────────────────────
        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");

        ArrayNode contentArray = userMsg.putArray("content");

        // Text part
        ObjectNode textPart = contentArray.addObject();
        textPart.put("type", "text");
        textPart.put("text",
                "Please analyze this webcam image and identify any hand gesture or sign language present. " +
                "Translate it into a meaningful natural language phrase according to your instructions."
        );

        // Image part
        ObjectNode imagePart = contentArray.addObject();
        imagePart.put("type", "image_url");
        ObjectNode imageUrl = imagePart.putObject("image_url");
        imageUrl.put("url", base64ImageData);
        imageUrl.put("detail", "high");

        return objectMapper.writeValueAsString(root);
    }

    /**
     * Parses the GPT-4o JSON response and extracts gesture + translation.
     */
    private SignLanguageResponse parseOpenAIResponse(String responseBody) throws IOException {
        JsonNode root = objectMapper.readTree(responseBody);

        // Extract the text content from GPT-4o response
        JsonNode choices = root.path("choices");
        if (choices.isEmpty()) {
            return SignLanguageResponse.builder()
                    .success(false)
                    .error("No choices returned from GPT-4o")
                    .build();
        }

        String rawContent = choices.get(0)
                .path("message")
                .path("content")
                .asText();

        log.debug("GPT-4o raw response: {}", rawContent);

        // Clean up any markdown code fences if present
        String cleanContent = rawContent
                .replaceAll("```json\\s*", "")
                .replaceAll("```\\s*", "")
                .trim();

        // Parse the JSON returned by GPT-4o
        try {
            JsonNode parsed = objectMapper.readTree(cleanContent);

            String gesture     = parsed.path("gesture").asText("Unknown Gesture");
            String translation = parsed.path("translation").asText("No gesture detected");

            // Handle explicit "no gesture" case
            if (translation.equalsIgnoreCase("No gesture detected") ||
                gesture.equalsIgnoreCase("None")) {
                return SignLanguageResponse.builder()
                        .success(true)
                        .gestureDescription("No Gesture")
                        .translatedMessage("No gesture detected")
                        .build();
            }

            return SignLanguageResponse.builder()
                    .success(true)
                    .gestureDescription(gesture)
                    .translatedMessage(translation)
                    .build();

        } catch (Exception parseEx) {
            // GPT-4o returned text instead of JSON — use it as-is
            log.warn("Could not parse GPT-4o response as JSON, using raw text: {}", cleanContent);
            return SignLanguageResponse.builder()
                    .success(true)
                    .gestureDescription("Detected Gesture")
                    .translatedMessage(cleanContent)
                    .build();
        }
    }
}
