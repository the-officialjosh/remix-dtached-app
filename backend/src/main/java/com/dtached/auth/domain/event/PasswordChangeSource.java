package com.dtached.auth.domain.event;

import com.dtached.auth.domain.entity.User;
public enum PasswordChangeSource {
    /** User completed a self-initiated forgot-password flow. */
    SELF_RESET,
    /** Admin triggered a force-reset for this user. */
    FORCE_RESET,
    /** Authenticated user changed their own password. */
    CHANGE_PASSWORD
}
