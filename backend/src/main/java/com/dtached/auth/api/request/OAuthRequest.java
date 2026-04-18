package com.dtached.auth.api.request;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OAuthRequest {
    private String idToken;
    private String firstName;  // Apple sends name only on first auth
    private String lastName;
}
