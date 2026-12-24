export interface PaymentTier {
  id: number;
  name: string;
  description?: string;
  priceCents: number;
  price_cents?: number; // backend may return either
  active?: boolean;
}

export interface Payment {
  id: number;
  paymentType?: string;
  payment_type?: string; // raw entity fallback
  description?: string;
  amountCents?: number;
  amount_cents?: number; // raw entity fallback
  status?: string;
  stripeSessionId?: string;
  createdAt?: string;
  created_at?: string; // raw entity fallback
}

export interface PaymentSummary {
  teamId: number;
  totalPaidCents: number;
  totalOutstandingCents: number;
  rosterCount: number;
  verifiedRosterCount: number;
  unverifiedRosterCount: number;
  verifiedPlayerIds: number[];
  payments: Payment[];
}
