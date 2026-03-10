package com.signlang.chat.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SignLanguageRequest {
    /**
     * Base64-encoded image data (data URL format: data:image/jpeg;base64,...)
     */
    private String imageData;

    /**
     * The username who is performing the gesture
     */
    private String username;

    /**
     * The user ID
     */
    private String userId;
}
