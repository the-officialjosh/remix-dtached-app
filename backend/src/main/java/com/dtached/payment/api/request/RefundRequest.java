package com.dtached.payment.api.request;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundRequest {

    private Long amountCents;
}
