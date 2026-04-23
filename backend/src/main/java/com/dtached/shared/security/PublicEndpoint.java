package com.dtached.shared.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller method as intentionally public (no authentication required).
 * Exists so that ArchUnit rules can verify every mutating endpoint is either
 * authorized via @PreAuthorize or explicitly marked @PublicEndpoint.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicEndpoint {
    String reason() default "";
}
