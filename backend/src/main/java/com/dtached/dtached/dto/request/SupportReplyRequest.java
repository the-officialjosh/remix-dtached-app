package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportReplyRequest {

    @NotBlank(message = "Recipient email is required")
    @Email(message = "Invalid email address")
    private String to;

    private String recipientName;

    private String originalSubject;

    private String originalMessage;

    @NotBlank(message = "Reply body is required")
    private String replyBody;
}
