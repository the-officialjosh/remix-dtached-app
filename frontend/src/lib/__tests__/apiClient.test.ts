import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { request, type ApiError } from '../api/client';

function mockFetchResponse(status: number, body: unknown) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(body),
  } as Response;
}

describe('api client error mapping', () => {
  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn());
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('prefers errorData.message over the HTTP reason phrase in err.message', async () => {
    // Backend shape: { status, error: "Conflict", message: "Tier 2 requires a confirmed email" }
    (fetch as ReturnType<typeof vi.fn>).mockResolvedValueOnce(
      mockFetchResponse(409, {
        status: 409,
        error: 'Conflict',
        message: 'Tier 2 requires a confirmed email',
      }),
    );

    await expect(
      request('PATCH', '/players/me/active-card-tier', { body: { tier: 2 } }),
    ).rejects.toMatchObject({
      status: 409,
      message: 'Tier 2 requires a confirmed email',
    });
  });

  it('falls back to errorData.error when no message is present', async () => {
    (fetch as ReturnType<typeof vi.fn>).mockResolvedValueOnce(
      mockFetchResponse(400, { status: 400, error: 'Bad Request' }),
    );

    let caught: ApiError | null = null;
    try {
      await request('GET', '/anything');
    } catch (e) {
      caught = e as ApiError;
    }
    expect(caught?.message).toBe('Bad Request');
    expect(caught?.status).toBe(400);
  });

  it('falls back to "HTTP <status>" when body is empty', async () => {
    (fetch as ReturnType<typeof vi.fn>).mockResolvedValueOnce(
      mockFetchResponse(500, {}),
    );

    await expect(request('GET', '/anything')).rejects.toMatchObject({
      status: 500,
      message: 'HTTP 500',
    });
  });

  it('exposes the raw errorData on err.data for structured access', async () => {
    const body = { status: 409, error: 'Conflict', message: 'Tier 3 requires team membership' };
    (fetch as ReturnType<typeof vi.fn>).mockResolvedValueOnce(mockFetchResponse(409, body));

    let caught: ApiError | null = null;
    try {
      await request('PATCH', '/players/me/active-card-tier', { body: { tier: 3 } });
    } catch (e) {
      caught = e as ApiError;
    }
    expect(caught?.data).toEqual(body);
  });
});
