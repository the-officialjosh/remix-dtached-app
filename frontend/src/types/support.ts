export interface SupportTicket {
  id: number;
  email: string;
  fullName?: string;
  phone?: string;
  subject?: string;
  notes?: string;
  name?: string;
  teamName?: string;
  status?: string;
  category?: string;
  createdAt?: string;
  resolved?: boolean;
}
