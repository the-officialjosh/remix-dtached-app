import React, { useState } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { LogIn, UserPlus, Mail, Lock, AlertCircle, Fingerprint, Shield } from 'lucide-react';
import { api } from '../../lib/apiService';
import { API_URL } from '../../lib/api';

interface LoginPageProps {
  onSwitchToRegister: () => void;
  onForgotPassword?: () => void;
}

export default function LoginPage({ onSwitchToRegister, onForgotPassword }: LoginPageProps) {
  const { login } = useAuth();
  const { t } = useLanguage();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  // 2FA state
  const [show2fa, setShow2fa] = useState(false);
  const [tfaEmail, setTfaEmail] = useState('');
  const [tfaCode, setTfaCode] = useState('');
  const [tfaLoading, setTfaLoading] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      // Try login — check if 2FA is required
      const res = await fetch(`${API_URL}/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.toLowerCase().trim(), password }),
      });

      if (!res.ok) {
        const err = await res.json().catch(() => ({ message: 'Login failed' }));
        throw new Error(err.message || 'Invalid email or password');
      }

      const data = await res.json();

      if (data.requires2fa) {
        // Show 2FA code input
        setTfaEmail(data.email);
        setShow2fa(true);
        setLoading(false);
        return;
      }

      // Normal login — use AuthContext
      await login(email, password);
    } catch (err: any) {
      setError(err.message || t('auth.login_failed'));
    } finally {
      setLoading(false);
    }
  };

  const handle2faVerify = async () => {
    setTfaLoading(true);
    setError('');
    try {
      const data = await api.twoFactor.authenticate({ email: tfaEmail, code: tfaCode });
      // Got a token — complete login
      if ((data as any).token) {
        localStorage.setItem('dtached_token', (data as any).token);
        window.location.reload();
      }
    } catch (err: any) {
      setError(err.message || 'Invalid 2FA code');
    } finally {
      setTfaLoading(false);
    }
  };

  const handlePasskeyLogin = async () => {
    setError('');
    setLoading(true);
    try {
      // Get authentication options
      const options = await api.passkeys.loginBegin();

      const publicKeyOptions: PublicKeyCredentialRequestOptions = {
        challenge: Uint8Array.from(
          atob((options as any).challenge.replace(/-/g, '+').replace(/_/g, '/')),
          c => c.charCodeAt(0)
        ),
        rpId: (options as any).rpId,
        timeout: (options as any).timeout || 60000,
        userVerification: 'required',
        allowCredentials: [],
      };

      const assertion = await navigator.credentials.get({ publicKey: publicKeyOptions }) as PublicKeyCredential;
      if (!assertion) throw new Error('No assertion');

      const response = assertion.response as AuthenticatorAssertionResponse;

      // Send to server
      const result = await api.passkeys.loginFinish({
        id: bufferToBase64Url(assertion.rawId),
        challenge: (options as any).challenge,
        signCount: new DataView(response.authenticatorData.slice(33, 37)).getUint32(0, false),
      }) as any;

      if (result.token) {
        localStorage.setItem('dtached_token', result.token);
        window.location.reload();
      }
    } catch (err: any) {
      if (err.name !== 'NotAllowedError') {
        setError(err.message || 'Passkey login failed');
      }
    } finally {
      setLoading(false);
    }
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
            <h1 className="text-3xl font-black text-white tracking-tight">Two-Factor Auth</h1>
            <p className="text-zinc-500 mt-2">Enter the 6-digit code from your authenticator app</p>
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
                placeholder="000000"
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
              {tfaLoading ? 'Verifying...' : 'Verify'}
            </button>

            <button
              onClick={() => { setShow2fa(false); setTfaCode(''); setError(''); }}
              className="w-full text-center text-sm text-zinc-500 hover:text-white transition-colors"
            >
              Back to login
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
                placeholder="your@email.com"
                required
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.password_label')}</label>
            <div className="relative">
              <Lock className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full pl-12 pr-4 py-3 bg-zinc-800 border border-zinc-700 rounded-xl text-white placeholder-zinc-500 focus:border-yellow-500/50 focus:outline-none transition-colors"
                placeholder="••••••"
                required
                minLength={8}
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {loading ? t('auth.signing_in') : t('auth.sign_in')}
          </button>

          {/* Passkey Sign-in */}
          {'credentials' in navigator && (
            <button
              type="button"
              onClick={handlePasskeyLogin}
              disabled={loading}
              className="w-full py-3 bg-zinc-800 text-white font-bold rounded-xl border border-zinc-700 hover:border-yellow-500/30 hover:bg-zinc-750 transition-all flex items-center justify-center gap-2 disabled:opacity-50"
            >
              <Fingerprint className="w-5 h-5 text-yellow-500" />
              Sign in with Passkey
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
