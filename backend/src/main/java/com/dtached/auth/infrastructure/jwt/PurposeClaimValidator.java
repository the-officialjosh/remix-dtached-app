package com.dtached.auth.infrastructure.jwt;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Validates a JWT's {@code purpose} claim on the access-token path.
 *
 * <p>Legacy tokens (pre-RFC-D) have no {@code purpose} claim at all — those
 * pass (keeps the "no forced re-login" promise of Phase 1 seamless
 * migration). {@code purpose=access} also passes, as does
 * {@code purpose=impersonation} (admin-acting-as-user sessions must be able
 * to hit protected endpoints as the target). Anything else is REJECTED —
 * in particular {@code purpose=pending_auth}, which is the step-up token
 * used by the 2FA flow; a pending-auth token MUST NOT establish a security
 * context on protected resources, or a 1st-factor bearer skips TOTP (the
 * 2FA bypass the {@link PendingAuthPurposeValidator} locks in from the
 * other direction).
 */
public class PurposeClaimValidator implements OAuth2TokenValidator<Jwt> {

    /** Purpose claim value for regular access tokens. */
    public static final String PURPOSE_ACCESS = "access";

    /** Purpose claim value for admin impersonation tokens. */
    public static final String PURPOSE_IMPERSONATION = "impersonation";

    /** Claim name. */
    public static final String CLAIM_PURPOSE = "purpose";

    private static final String ERROR_CODE = "invalid_purpose_claim";

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Object purpose = jwt.getClaims().get(CLAIM_PURPOSE);
        if (purpose == null) {
            // Legacy tokens issued before the purpose claim existed default to access.
            return OAuth2TokenValidatorResult.success();
        }
        if (PURPOSE_ACCESS.equals(purpose) || PURPOSE_IMPERSONATION.equals(purpose)) {
            return OAuth2TokenValidatorResult.success();
        }
        OAuth2Error err = new OAuth2Error(
                ERROR_CODE,
                "JWT purpose claim '" + purpose + "' is not valid for access-token path",
                null);
        return OAuth2TokenValidatorResult.failure(err);
    }
}
