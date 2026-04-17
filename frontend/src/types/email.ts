export interface EmailPreview {
  type: string;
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
