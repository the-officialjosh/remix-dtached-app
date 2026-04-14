package com.dtached.auth.facade;

/**
 * Social/OIDC providers supported by the facade.
 *
 * <p>Scoped narrowly to login flow — the persistent {@code AuthProvider} enum
 * on {@code User} stays authoritative for schema/storage. Keeping a separate
 * facade enum avoids coupling the login API to future storage-layer additions
 * (e.g. APPLE, FACEBOOK can be added as validators without widening this enum
 * until they are wired in).
 */
public enum OAuthProvider {
    GOOGLE
}
