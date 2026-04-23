import React, { useState, useEffect } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { LogIn, UserPlus, Mail, Lock, AlertCircle, Fingerprint, Shield, Eye, EyeOff, Clock } from 'lucide-react';
import { api } from '../../lib/api';
import AppleSignInButton from '../shared/AppleSignInButton';

interface PasskeyLoginOptions {
  challengeId: string;
  publicKeyCredentialRequestOptions: {
    challenge: string;
    rpId: string;
    timeout?: number;
    userVerification?: UserVerificationRequirement;
    allowCredentials?: Array<{ type: 'public-key'; id: string; transports?: string[] }>;
  };
}

interface AuthResult {
  token?: string;
  message?: string;
}

interface LoginPageProps {
  onSwitchToRegister: () => void;
  onForgotPassword?: () => void;
}

export default function LoginPage({ onSwitchToRegister, onForgotPassword }: LoginPageProps) {
  const { login, socialLogin } = useAuth();
  const { t } = useLanguage();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [sessionExpired, setSessionExpired] = useState(false);

  useEffect(() => {
    const expired = sessionStorage.getItem('dtached_session_expired');
    if (expired) {
      sessionStorage.removeItem('dtached_session_expired');
      setSessionExpired(true);
    }
  }, []);

  // 2FA state
  const [show2fa, setShow2fa] = useState(false);
  const [tfaPendingAuthToken, setTfaPendingAuthToken] = useState('');
  const [tfaCode, setTfaCode] = useState('');
  const [tfaLoading, setTfaLoading] = useState(false);

  const handleGoogleLogin = async () => {
    setError('');
    setLoading(true);
    try {
      await socialLogin('google');
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('auth.google_failed'));
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      // Try login — check if 2FA is required
      const data = await api.auth.login({ email: email.toLowerCase().trim(), password }) as unknown as { requires2fa?: boolean; email?: string; token?: string; pendingAuthToken?: string };

      if (data.requires2fa) {
        // Show 2FA code input. pendingAuthToken is the short-lived JWT
        // (purpose=pending_auth) that proves the first factor succeeded.
        setTfaPendingAuthToken(data.pendingAuthToken || '');
        setShow2fa(true);
        setLoading(false);
        return;
      }

      // Normal login — use AuthContext
      await login(email, password);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('auth.login_failed'));
    } finally {
      setLoading(false);
    }
  };

    const handle2faVerify = async () => {
    setTfaLoading(true);
    setError('');
    try {
      const data = await api.twoFactor.authenticate({ pendingAuthToken: tfaPendingAuthToken, code: tfaCode }) as AuthResult;
      // Got a token — complete login
      if (data.token) {
        localStorage.setItem('dtached_token', data.token);
        window.location.reload();
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('auth.2fa_invalid'));
    } finally {
      setTfaLoading(false);
    }
  };

  const handlePasskeyLogin = async () => {
    setError('');
    setLoading(true);
    try {
      // Get authentication options from the server
      const options = await api.passkeys.loginBegin() as PasskeyLoginOptions;
      const inner = options.publicKeyCredentialRequestOptions;

      const publicKeyOptions: PublicKeyCredentialRequestOptions = {
        challenge: base64UrlToBuffer(inner.challenge),
        rpId: inner.rpId,
        timeout: inner.timeout || 60000,
        userVerification: inner.userVerification || 'required',
        allowCredentials: (inner.allowCredentials || []).map(c => ({
          type: 'public-key' as const,
          id: base64UrlToBuffer(c.id),
          transports: c.transports as AuthenticatorTransport[] | undefined,
        })),
      };

      const assertion = await navigator.credentials.get({ publicKey: publicKeyOptions }) as PublicKeyCredential;
      if (!assertion) throw new Error('No assertion');

      const response = assertion.response as AuthenticatorAssertionResponse;

      // Build the standard WebAuthn PublicKeyCredential JSON shape that
      // Yubico's parseAssertionResponseJson expects server-side.
      const responseJson = JSON.stringify({
        id: assertion.id,
        rawId: bufferToBase64Url(assertion.rawId),
        type: assertion.type,
        response: {
          authenticatorData: bufferToBase64Url(response.authenticatorData),
          clientDataJSON: bufferToBase64Url(response.clientDataJSON),
          signature: bufferToBase64Url(response.signature),
          ...(response.userHandle ? { userHandle: bufferToBase64Url(response.userHandle) } : {}),
        },
        clientExtensionResults: assertion.getClientExtensionResults(),
      });

      const result = await api.passkeys.loginFinish({
        challengeId: options.challengeId,
        responseJson,
      }) as AuthResult;

      if (result.token) {
        localStorage.setItem('dtached_token', result.token);
        window.location.reload();
      }
    } catch (err: unknown) {
      if (err instanceof Error && err.name !== 'NotAllowedError') {
        setError(err.message || t('auth.passkey_failed'));
      }
    } finally {
      setLoading(false);
    }
  };

  const base64UrlToBuffer = (b64url: string): ArrayBuffer => {
    const b64 = b64url.replace(/-/g, '+').replace(/_/g, '/');
    const padded = b64 + '='.repeat((4 - b64.length % 4) % 4);
    const bytes = Uint8Array.from(atob(padded), c => c.charCodeAt(0));
    // Return the underlying ArrayBuffer so WebAuthn typings (which expect
    // ArrayBuffer, not ArrayBufferView) are satisfied.
    return bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer;
  };

  // 2FA Code Input Modal
  if (show2fa) {
    return (
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex items-center justify-center min-h-[60vh]"
      >
        <div className="w-full max-w-md">
          <div className="text-center mb-8">
            <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-4">
              <Shield className="w-8 h-8 text-yellow-500" />
            </div>
            <h1 className="text-3xl font-black text-white tracking-tight">{t('auth.2fa_title')}</h1>
            <p className="text-zinc-500 mt-2">{t('auth.2fa_subtitle')}</p>
          </div>

          <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-8 space-y-5">
            {error && (
              <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
                <AlertCircle className="w-4 h-4 flex-shrink-0" />
                {error}
              </div>
            )}

            <div className="flex justify-center">
              <input
                type="text"
                value={tfaCode}
                onChange={e => setTfaCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                placeholder={t('form.placeholder.code_6_digits')}
                className="w-48 px-4 py-4 bg-zinc-800 border border-zinc-700 rounded-xl text-white text-center text-2xl tracking-[0.5em] font-mono focus:border-yellow-500/50 focus:outline-none transition-colors"
                maxLength={6}
                autoFocus
                onKeyDown={e => e.key === 'Enter' && tfaCode.length === 6 && handle2faVerify()}
              />
            </div>

            <button
              onClick={handle2faVerify}
              disabled={tfaCode.length !== 6 || tfaLoading}
              className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {tfaLoading ? t('auth.2fa_verifying') : t('auth.2fa_verify')}
            </button>

            <button
              onClick={() => { setShow2fa(false); setTfaCode(''); setError(''); }}
              className="w-full text-center text-sm text-zinc-500 hover:text-white transition-colors"
            >
              {t('auth.2fa_back')}
            </button>
          </div>
        </div>
      </motion.div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex items-center justify-center min-h-[60vh]"
    >
      <div className="w-full max-w-md">
        <div className="text-center mb-8">
          <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-4">
            <LogIn className="w-8 h-8 text-yellow-500" />
          </div>
          <h1 className="text-3xl font-black text-white tracking-tight">{t('auth.welcome_back')}</h1>
          <p className="text-zinc-500 mt-2">{t('auth.sign_in_subtitle')}</p>
        </div>

        {sessionExpired && (
          <div className="flex items-center gap-2 px-4 py-3 bg-yellow-500/10 border border-yellow-500/20 rounded-xl text-yellow-400 text-sm mb-4">
            <Clock className="w-4 h-4 shrink-0" />
            Your session has expired. Please sign in again.
          </div>
        )}

        <form onSubmit={handleSubmit} className="bg-zinc-900 border border-zinc-800 rounded-3xl p-8 space-y-5">
          {error && (
            <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
              <AlertCircle className="w-4 h-4 flex-shrink-0" />
              {error}
            </div>
          )}

          <div>
            <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.email_label')}</label>
            <div className="relative">
              <Mail className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="w-full pl-12 pr-4 py-3 bg-zinc-800 border border-zinc-700 rounded-xl text-white placeholder-zinc-500 focus:border-yellow-500/50 focus:outline-none transition-colors"
                placeholder={t('form.placeholder.email')}
                required
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.password_label')}</label>
            <div className="relative">
              <Lock className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
              <input
                type={showPassword ? 'text' : 'password'}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full pl-12 pr-12 py-3 bg-zinc-800 border border-zinc-700 rounded-xl text-white placeholder-zinc-500 focus:border-yellow-500/50 focus:outline-none transition-colors"
                placeholder={t('form.placeholder.password_dots')}
                required
                minLength={8}
              />
              <button type="button" onClick={() => setShowPassword(!showPassword)} className="absolute right-4 top-1/2 -translate-y-1/2 text-zinc-500 hover:text-zinc-300 transition-colors" aria-label={showPassword ? t('auth.hide_password') : t('auth.show_password')}>
                {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
              </button>
            </div>
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading ? t('auth.signing_in') : t('auth.sign_in')}
          </button>

          {/* Social Login Divider */}
          <div className="flex items-center gap-3">
            <div className="flex-1 h-px bg-zinc-800" />
            <span className="text-xs text-zinc-600 uppercase tracking-widest font-medium">{t('auth.or')}</span>
            <div className="flex-1 h-px bg-zinc-800" />
          </div>

          {/* Google Sign-In */}
          <button
            type="button"
            onClick={handleGoogleLogin}
            disabled={loading}
            className="w-full py-3 bg-zinc-100 text-zinc-900 font-bold rounded-xl hover:bg-zinc-200 transition-all flex items-center justify-center gap-3 disabled:opacity-50 border border-zinc-300"
          >
            <svg className="w-5 h-5" viewBox="0 0 24 24"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.1z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></svg>
            {t('auth.google_signin')}
          </button>

          {/* Apple Sign-In */}
          <AppleSignInButton mode="signin" disabled={loading} onError={setError} />

          {/* Passkey Sign-in */}
          {'credentials' in navigator && (
            <button
              type="button"
              onClick={handlePasskeyLogin}
              disabled={loading}
              className="w-full py-3 bg-zinc-800 text-white font-bold rounded-xl border border-zinc-700 hover:border-yellow-500/30 hover:bg-zinc-750 transition-all flex items-center justify-center gap-2 disabled:opacity-50"
            >
              <Fingerprint className="w-5 h-5 text-yellow-500" />
              {t('auth.passkey_signin')}
            </button>
          )}

          <div className="text-center pt-2 space-y-2">
            {onForgotPassword && (
              <button
                type="button"
                onClick={onForgotPassword}
                className="text-sm text-zinc-500 hover:text-yellow-500 transition-colors block mx-auto"
              >
                {t('auth.forgot_password')}
              </button>
            )}
            <button
              type="button"
              onClick={onSwitchToRegister}
              className="text-sm text-zinc-400 hover:text-yellow-500 transition-colors inline-flex items-center gap-1"
            >
              <UserPlus className="w-3 h-3" />
              {t('auth.no_account')}
            </button>
          </div>
        </form>
      </div>
    </motion.div>
  );
}

function bufferToBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  bytes.forEach(b => binary += String.fromCharCode(b));
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=/g, '');
}
