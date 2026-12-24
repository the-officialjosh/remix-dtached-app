import { request } from './client';

/** Shape of the raw JSON from /auth/* endpoints (login, register, me, select-role, etc.) */
export interface RawAuthResponse {
  userId?: number;
  email: string;
  role?: string | null;
  accountType?: string | null;
  firstName?: string;
  lastName?: string;
  photoUrl?: string;
  userTag?: string | null;
  emailConfirmed?: boolean;
  needsRole?: boolean;
  mustResetPassword?: boolean;
  notifyTeamRequests?: boolean;
  notifyMatchUpdates?: boolean;
  notifyEventEligibility?: boolean;
  notifyRosterLocks?: boolean;
  createdAt?: string;
  requires2fa?: boolean;
  pendingAuthToken?: string | null;
  token?: string | null;
  refreshToken?: string | null;
  oauthLinked?: boolean;
}

export const authApi = {
  register: (body: { email: string; password: string; firstName: string; lastName: string }) =>
    request('POST', '/auth/register', { body, noAuth: true }),
  login: (body: { email: string; password: string }) =>
    request<RawAuthResponse>('POST', '/auth/login', { body, noAuth: true }),
  me: () =>
    request<RawAuthResponse>('GET', '/auth/me'),
  confirmEmail: (token: string) =>
    request('GET', '/auth/confirm', { params: { token }, noAuth: true }),
  selectRole: (body: { role: string }) =>
    request('POST', '/auth/select-role', { body }),
  resendConfirmation: (body: { email: string }) =>
    request('POST', '/auth/resend-confirmation', { body, noAuth: true }),
  forgotPassword: (body: { email: string }) =>
    request('POST', '/auth/forgot-password', { body, noAuth: true }),
  resetPassword: (body: { token: string; password: string }) =>
    request('POST', '/auth/reset-password', { body, noAuth: true }),
  forceResetPassword: (body: { newPassword: string }) =>
    request('POST', '/auth/force-reset-password', { body }),
  changePassword: (body: { currentPassword: string; newPassword: string }) =>
    request('POST', '/auth/change-password', { body }),
  revokeSessions: () =>
    request('POST', '/auth/revoke-sessions'),
  resendConfirmationAuthed: () =>
    request('POST', '/auth/resend-confirmation'),
  oauthGoogle: (body: { idToken: string }) =>
    request<{ token: string; [key: string]: unknown }>('POST', '/auth/oauth/google', { body, noAuth: true }),
  /**
   * Sign in / sign up with Apple. `idToken` carries the authorization CODE
   * returned by AppleID.auth.signIn() — the backend exchanges it with Apple
   * for an id_token. The field is named `idToken` to mirror the Google
   * endpoint's DTO shape on the server side.
   */
  oauthApple: (body: { idToken: string; firstName?: string; lastName?: string }) =>
    request<{ token: string; [key: string]: unknown }>('POST', '/auth/oauth/apple', { body, noAuth: true }),
  linkOAuth: (body: { idToken: string; provider?: 'GOOGLE' | 'APPLE' }) =>
    request<{ token: string; [key: string]: unknown }>('POST', '/auth/link-oauth', { body }),
  refreshToken: (body: { refreshToken: string }) =>
    request<{ token: string; refreshToken: string; [key: string]: unknown }>('POST', '/auth/refresh', { body, noAuth: true }),
  getSessions: () =>
    request<Array<{ id: number; ipAddress: string; deviceLabel: string; createdAt: string }>>('GET', '/auth/sessions'),
  logout: (body: { refreshToken: string }) =>
    request('POST', '/auth/logout', { body, noAuth: true }),
};

export const twoFactorApi = {
  setup: () =>
    request<{ secret: string; qrCode: string }>('POST', '/auth/2fa/setup'),
  verify: (body: { code: string }) =>
    request<{ success: boolean; message: string }>('POST', '/auth/2fa/verify', { body }),
  disable: () =>
    request<{ success: boolean }>('DELETE', '/auth/2fa'),
  status: () =>
    request<{ enabled: boolean }>('GET', '/auth/2fa/status'),
  authenticate: (body: { pendingAuthToken: string; code: string }) =>
    request<RawAuthResponse>('POST', '/auth/2fa/authenticate', { body, noAuth: true }),
};

export const passkeysApi = {
  registerBegin: () =>
    request<PublicKeyCredentialCreationOptionsJSON>('POST', '/auth/passkey/register/begin'),
  registerFinish: (body: Record<string, unknown>) =>
    request('POST', '/auth/passkey/register/finish', { body }),
  loginBegin: () =>
    request('POST', '/auth/passkey/login/begin', { noAuth: true }),
  loginFinish: (body: Record<string, unknown>) =>
    request<RawAuthResponse>('POST', '/auth/passkey/login/finish', { body, noAuth: true }),
  list: () =>
    request<Array<{ id: number; displayName: string; createdAt: string }>>('GET', '/auth/passkey/list'),
  delete: (credentialId: number) =>
    request('DELETE', `/auth/passkey/${credentialId}`),
};

export const docusignApi = {
  sign: (returnPath?: string) =>
    request<{ signingUrl: string }>('POST', '/docusign/sign', { params: returnPath ? { returnPath } : undefined }),
  sync: () =>
    request<{ waiverStatus: string; waiverSignedAt?: string }>('POST', '/docusign/sync'),
  confirmSigned: () =>
    request<{ waiverStatus: string; waiverSignedAt?: string }>('POST', '/docusign/confirm-signed'),
};
