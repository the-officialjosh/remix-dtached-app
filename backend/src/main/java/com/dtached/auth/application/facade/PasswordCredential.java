package com.dtached.auth.application.facade;

/**
 * Email + password login credential — the classic path.
 */
public record PasswordCredential(String email, String password, AuthContext context)
        implements AuthCredential {
}
