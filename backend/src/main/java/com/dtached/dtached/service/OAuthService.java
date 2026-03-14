package com.dtached.dtached.service;

import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.AuthProvider;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthService {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    @Value("${app.oauth.google.client-id:}")
    private String googleClientId;

    private static final String GOOGLE_TOKEN_INFO_URL = "https://oauth2.googleapis.com/tokeninfo?id_token=";

    /**
     * Authenticate with Google ID token.
     * Verifies the token with Google's API, then finds or creates the user.
     */
    @Transactional
    public AuthResponse loginWithGoogle(String idToken) {
        if (googleClientId.isBlank()) {
            throw new IllegalStateException("Google OAuth is not configured");
        }

        // Verify Google ID token
        JsonNode payload = verifyGoogleToken(idToken);

        String email = payload.get("email").asText();
        String googleId = payload.get("sub").asText();
        String firstName = payload.has("given_name") ? payload.get("given_name").asText() : "";
        String lastName = payload.has("family_name") ? payload.get("family_name").asText() : "";
        String photoUrl = payload.has("picture") ? payload.get("picture").asText() : null;
        boolean emailVerified = payload.has("email_verified") && payload.get("email_verified").asBoolean();

        if (!emailVerified) {
            throw new BadCredentialsException("Google account email is not verified");
        }

        User user = findOrCreateSocialUser(email, googleId, firstName, lastName, photoUrl, AuthProvider.GOOGLE);

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        log.info("🔐 GOOGLE LOGIN: {} (userId={})", email, user.getId());
        return buildResponse(user, token);
    }

    /**
     * Verify Google ID token by calling Google's tokeninfo endpoint.
     */
    private JsonNode verifyGoogleToken(String idToken) {
        try {
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_TOKEN_INFO_URL + idToken))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new BadCredentialsException("Invalid Google token");
            }

            JsonNode payload = objectMapper.readTree(response.body());

            // Verify the token was issued for our app
            String aud = payload.get("aud").asText();
            if (!googleClientId.equals(aud)) {
                throw new BadCredentialsException("Google token was not issued for this application");
            }

            return payload;
        } catch (BadCredentialsException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to verify Google token", e);
            throw new BadCredentialsException("Failed to verify Google token");
        }
    }

    /**
     * Find existing user by provider+providerId, or link by email, or create new.
     */
    private User findOrCreateSocialUser(String email, String providerId, String firstName,
                                         String lastName, String photoUrl, AuthProvider provider) {
        // 1. Check if social account already linked
        Optional<User> existingSocial = userRepository.findByAuthProviderAndProviderId(provider, providerId);
        if (existingSocial.isPresent()) {
            User user = existingSocial.get();
            // Update photo from provider if changed
            if (photoUrl != null && !photoUrl.equals(user.getPhotoUrl())) {
                user.setPhotoUrl(photoUrl);
                userRepository.save(user);
            }
            return user;
        }

        // 2. Check if email matches existing local user → link accounts
        Optional<User> existingByEmail = userRepository.findByEmail(email.toLowerCase());
        if (existingByEmail.isPresent()) {
            User user = existingByEmail.get();
            user.setAuthProvider(provider);
            user.setProviderId(providerId);
            if (photoUrl != null && user.getPhotoUrl() == null) {
                user.setPhotoUrl(photoUrl);
            }
            userRepository.save(user);
            log.info("🔗 LINKED {} account to existing user: {} (userId={})", provider, email, user.getId());
            return user;
        }

        // 3. Create new user
        User newUser = User.builder()
                .email(email.toLowerCase())
                .firstName(firstName)
                .lastName(lastName)
                .photoUrl(photoUrl)
                .authProvider(provider)
                .providerId(providerId)
                .emailConfirmed(true)  // Social provider already verified email
                .userTag(com.dtached.dtached.util.TagGenerator.generate())
                .build();

        newUser = userRepository.save(newUser);
        log.info("👤 NEW SOCIAL USER via {}: {} (userId={})", provider, email, newUser.getId());
        return newUser;
    }

    private AuthResponse buildResponse(User user, String token) {
        return AuthResponse.builder()
                .token(token)
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .photoUrl(user.getPhotoUrl())
                .userId(user.getId())
                .userTag(user.getUserTag())
                .emailConfirmed(Boolean.TRUE.equals(user.getEmailConfirmed()))
                .needsRole(user.getRole() == null)
                .mustResetPassword(false)  // Social users never need password reset
                .notifyTeamRequests(Boolean.TRUE.equals(user.getNotifyTeamRequests()))
                .notifyMatchUpdates(Boolean.TRUE.equals(user.getNotifyMatchUpdates()))
                .notifyEventEligibility(Boolean.TRUE.equals(user.getNotifyEventEligibility()))
                .notifyRosterLocks(Boolean.TRUE.equals(user.getNotifyRosterLocks()))
                .twoFactorEnabled(Boolean.TRUE.equals(user.getTwoFactorEnabled()))
                .build();
    }
}
