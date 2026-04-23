package com.dtached.notification.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads HTML email templates from {@code classpath:/emails/*.html} and renders
 * them with {@code {{placeholder}}} substitution plus
 * {@code {{#if var}}…{{/if}}} / {@code {{#unless var}}…{{/unless}}} blocks.
 *
 * <p>This collaborator is deliberately free of any Postmark / network
 * concerns — it turns a template name + vars map into an HTML string. The
 * transport layer (Postmark delivery) lives in {@link PostmarkClient}.
 */
@Service
@Slf4j
public class EmailTemplateRenderer {

    private static final Pattern IF_PATTERN = Pattern.compile(
            "\\{\\{#if (\\w+)\\}\\}(.*?)\\{\\{/if\\}\\}", Pattern.DOTALL);
    private static final Pattern UNLESS_PATTERN = Pattern.compile(
            "\\{\\{#unless (\\w+)\\}\\}(.*?)\\{\\{/unless\\}\\}", Pattern.DOTALL);

    private static final String[] TEMPLATE_NAMES = {
            "welcome", "email-confirmation", "password-reset",
            "password-changed", "team-provisioning", "team-interest-received",
            "event-confirmation", "admin-reply", "admin-digest",
            "free-agent-reminder", "player-registration-notice",
            "incomplete-profile-reminder", "coaches-no-players",
            "event-deadline-reminder", "payment-reminder", "custom-admin-email"
    };

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    /** Cached templates (loaded once on startup). */
    private final Map<String, String> templates = new HashMap<>();

    @PostConstruct
    public void loadTemplates() {
        for (String name : TEMPLATE_NAMES) {
            try {
                ClassPathResource resource = new ClassPathResource("emails/" + name + ".html");
                String content = resource.getContentAsString(StandardCharsets.UTF_8);
                templates.put(name, content);
                log.info("📧 Loaded email template: {}", name);
            } catch (IOException e) {
                log.warn("📧 Could not load email template: {} — {}", name, e.getMessage());
            }
        }
    }

    /**
     * Render a named template with the given vars. Injects {@code current_year}
     * and {@code logo_url} if not already provided. Returns a safe HTML
     * fallback if the template is missing.
     */
    public String render(String templateName, Map<String, String> vars) {
        String template = templates.get(templateName);
        if (template == null) {
            log.error("📧 Template not found: {}", templateName);
            return "<html><body><p>Email template not found.</p></body></html>";
        }

        // Always inject common vars
        vars.putIfAbsent("current_year", String.valueOf(Year.now().getValue()));
        vars.putIfAbsent("logo_url", frontendUrl + "/logo.png");

        String html = template;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            html = html.replace("{{" + entry.getKey() + "}}", esc(entry.getValue()));
        }

        // Handle simple {{#if var}} / {{/if}} and {{#unless var}} / {{/unless}} blocks
        return processConditionals(html, vars);
    }

    /** Expose the configured frontend URL so callers can build links consistently. */
    public String getFrontendUrl() {
        return frontendUrl;
    }

    /**
     * HTML-escape a piece of user-supplied text before it is substituted into
     * a template. Returns the empty string when input is {@code null}.
     */
    public String esc(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private String processConditionals(String html, Map<String, String> vars) {
        // Process {{#if var}}...{{/if}}
        Matcher ifMatcher = IF_PATTERN.matcher(html);
        StringBuilder sb = new StringBuilder();
        while (ifMatcher.find()) {
            String varName = ifMatcher.group(1);
            String block = ifMatcher.group(2);
            String value = vars.get(varName);
            boolean truthy = value != null && !value.isBlank();
            ifMatcher.appendReplacement(sb, Matcher.quoteReplacement(truthy ? block : ""));
        }
        ifMatcher.appendTail(sb);
        html = sb.toString();

        // Process {{#unless var}}...{{/unless}}
        Matcher unlessMatcher = UNLESS_PATTERN.matcher(html);
        sb = new StringBuilder();
        while (unlessMatcher.find()) {
            String varName = unlessMatcher.group(1);
            String block = unlessMatcher.group(2);
            String value = vars.get(varName);
            boolean falsy = value == null || value.isBlank();
            unlessMatcher.appendReplacement(sb, Matcher.quoteReplacement(falsy ? block : ""));
        }
        unlessMatcher.appendTail(sb);
        return sb.toString();
    }
}
