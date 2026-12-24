export type ReminderType =
  | 'incomplete-profiles'
  | 'coaches-no-players'
  | 'free-agents'
  | 'event-deadline'
  | 'payment-reminder';

export type RecipientGroup = 'all-players' | 'all-coaches' | 'specific';

export interface EmailPreview {
  recipientCount: number;
  recipients: { userId: number; email: string; name: string }[];
}

export interface BulkEmailResult {
  batchId: string;
  totalRecipients: number;
  successCount: number;
  failureCount: number;
  failedEmails: string[];
}

export interface EmailHistoryEntry {
  id: number;
  batchId: string;
  emailType: string;
  recipientEmail: string;
  recipientName: string;
  subject: string;
  status: string;
  errorMessage?: string;
  createdAt: string;
}
