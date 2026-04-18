package com.dtached.auth.infrastructure.jwt;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Inverse of {@link PurposeClaimValidator}: accepts ONLY JWTs whose
 * {@code purpose} claim equals {@code pending_auth}. Everything else —
 * including the absent-claim legacy case — is rejected.
 *
 * <p>Paired with a dedicated {@code pendingAuthJwtDecoder} bean so the
 * 2FA step-up endpoint cannot be driven by an access token. This closes
 * the "replay an access token to bypass 2FA" attack from the other
 * direction (the access-token decoder already rejects pending-auth via
 * {@link PurposeClaimValidator}).
 */
public class PendingAuthPurposeValidator implements OAuth2TokenValidator<Jwt> {

    public static final String PURPOSE_PENDING_AUTH = "pending_auth";
    public static final String CLAIM_PURPOSE = "purpose";

    private static final String ERROR_CODE = "invalid_purpose_claim";

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Object purpose = jwt.getClaims().get(CLAIM_PURPOSE);
        if (PURPOSE_PENDING_AUTH.equals(purpose)) {
            return OAuth2TokenValidatorResult.success();
        }
        OAuth2Error err = new OAuth2Error(
                ERROR_CODE,
                "JWT purpose claim '" + purpose + "' is not a pending-auth token",
                null);
        return OAuth2TokenValidatorResult.failure(err);
    }
}
