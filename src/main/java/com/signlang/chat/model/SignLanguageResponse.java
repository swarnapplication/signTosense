package com.signlang.chat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignLanguageResponse {
    private boolean success;
    private String translatedMessage;  // The natural language meaning, e.g. "Yes, I am OK"
    private String gestureDescription; // What gesture was detected, e.g. "Thumbs Up"
    private String error;
}
