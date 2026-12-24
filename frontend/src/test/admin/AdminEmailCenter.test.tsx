import { fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, expect, it, vi } from 'vitest';
import AdminEmailCenter from '@/components/admin/email/AdminEmailCenter';

const admin = vi.hoisted(() => ({
  emailPreview: vi.fn(),
  sendBulkEmail: vi.fn(),
  sendCustomEmail: vi.fn(),
  getUsers: vi.fn(),
}));
vi.mock('@/lib/api', () => ({ api: { admin } }));
vi.mock('@/lib/LanguageContext', () => ({ useLanguage: () => ({ t: (key: string) => key }) }));

const result = {
  batchId: 'test', totalRecipients: 3, successCount: 2, failureCount: 1,
  failedEmails: ['example@example.test'],
};
beforeEach(() => {
  vi.resetAllMocks();
  admin.emailPreview.mockResolvedValue({
    recipientCount: 3,
    recipients: [{ userId: 7, name: 'Test recipient', email: 'example@example.test' }],
  });
  admin.sendBulkEmail.mockResolvedValue(result);
  admin.sendCustomEmail.mockResolvedValue(result);
});

it('uses the resolver type for free agents and reports both delivery counts', async () => {
  render(<AdminEmailCenter />);
  fireEvent.click(screen.getAllByRole('button', { name: 'admin.email.preview' })[2]);
  fireEvent.click(await screen.findByRole('button', { name: 'admin.email.send' }));
  expect(admin.emailPreview).toHaveBeenCalledWith('free-agents');
  expect(admin.sendBulkEmail).toHaveBeenCalledWith({ type: 'free-agents' });
  expect(await screen.findByRole('status')).toHaveTextContent('2 admin.email.sent, 1 admin.email.failed');
});

function compose() {
  render(<AdminEmailCenter />);
  fireEvent.click(screen.getByRole('button', { name: 'admin.email.custom' }));
  fireEvent.change(screen.getByPlaceholderText('admin.email.subject'), { target: { value: 'Subject' } });
  fireEvent.change(screen.getByPlaceholderText('admin.email.body'), { target: { value: 'Body' } });
  return screen.getByRole('button', { name: 'admin.email.send_custom' });
}

it('sends only to the selected IDs and allows the next draft after success', async () => {
  admin.getUsers.mockResolvedValue([{ id: 7, firstName: 'Sam', email: 'sam@example.test' }]);
  admin.sendCustomEmail.mockResolvedValue({ ...result, totalRecipients: 1, successCount: 1, failureCount: 0, failedEmails: [] });
  const send = compose();
  fireEvent.click(screen.getByRole('radio', { name: 'admin.email.specific_users' }));
  expect(send).toBeDisabled();
  fireEvent.change(screen.getByPlaceholderText('admin.email.search_users'), { target: { value: 'Sam' } });
  fireEvent.click(await screen.findByText('sam@example.test'));
  fireEvent.click(send);
  expect(admin.sendCustomEmail).toHaveBeenCalledWith({
    subject: 'Subject', body: 'Body', recipientGroup: 'specific', userIds: [7],
  });
  expect(await screen.findByRole('status')).toHaveTextContent('1 admin.email.sent');
  expect(screen.getByRole('button', { name: 'admin.email.send_custom' })).toBeDisabled();
});

it('retains the draft and never guesses delivery counts when a request fails', async () => {
  admin.sendCustomEmail.mockRejectedValue(new Error('offline'));
  fireEvent.click(compose());
  expect(await screen.findByText('admin.email.send_error')).toBeInTheDocument();
  expect(screen.getByDisplayValue('Body')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'admin.email.send_custom' })).toBeEnabled();
  expect(screen.queryByRole('status')).toBeNull();
});
