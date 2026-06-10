package com.Miproyecto.ZFlow.auth.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response body for {@code POST /auth/login}, {@code /auth/register} and
 * {@code /auth/refresh}.
 *
 * <p>Always returns both an access token (short-lived) and a refresh token
 * (longer-lived). The client stores the refresh token securely and uses
 * it to obtain new access tokens without re-sending the password.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    /** Short-lived access token, sent in the Authorization header. */
    private String accessToken;

    /** Long-lived refresh token, used to obtain new access tokens. */
    private String refreshToken;

    /** Token type, always "Bearer" for OAuth 2 compatibility. */
    @Builder.Default
    private String tokenType = "Bearer";

    /** Access-token lifetime in seconds. */
    private long expiresIn;

    private UserResponse user;
}
