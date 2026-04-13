package com.dtached.dtached.dto.request;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundRequest {

    private Long amountCents;
}
