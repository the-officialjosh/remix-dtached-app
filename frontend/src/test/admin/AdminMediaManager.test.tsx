import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import AdminMediaManager from '@/components/admin/media/AdminMediaManager';

vi.mock('@/lib/LanguageContext', () => ({ useLanguage: () => ({ t: (key: string) => key }) }));

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

it('uses the current drop metadata and flags the failed file in a mixed response', async () => {
  const create = vi.fn(() => 'blob:preview');
  const revoke = vi.fn();
  vi.stubGlobal('URL', class extends URL {
    static createObjectURL = create;
    static revokeObjectURL = revoke;
  });
  const upload = vi.fn();
  vi.stubGlobal('fetch', async (url: string, options: RequestInit) => {
    if (!url.endsWith('/admin/media/bulk-upload')) return Response.json([]);
    upload(options.body);
    return Response.json({
      uploaded: [{ id: 1 }], errors: [{ file: 'bad.png', error: 'Invalid image' }],
      totalFiles: 2, successCount: 1, errorCount: 1,
    }, { status: 207 });
  });
  const { unmount } = render(<AdminMediaManager />);
  fireEvent.change(screen.getByPlaceholderText('admin.media.album_name_placeholder'), { target: { value: 'Finals' } });
  fireEvent.change(screen.getByPlaceholderText('admin.media.tags_placeholder'), { target: { value: 'team' } });
  const files = ['ok.png', 'bad.png'].map(name => new File(['test'], name, { type: 'image/png' }));
  fireEvent.drop(screen.getByText('admin.media.drop_files'), { dataTransfer: { files } });
  await waitFor(() => expect(upload).toHaveBeenCalledTimes(1));
  const form = upload.mock.calls[0][0] as FormData;
  expect(form.get('album')).toBe('Finals');
  expect(form.get('tags')).toBe('team');
  expect(await screen.findByText('bad.png')).toBeInTheDocument();
  expect(screen.queryByText('admin.media.upload_complete')).toBeNull();
  unmount();
  expect(revoke).toHaveBeenCalledTimes(create.mock.calls.length);
});
