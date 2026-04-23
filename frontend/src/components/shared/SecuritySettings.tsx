import React, { useState, useEffect } from 'react';
import { api } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';
import { Shield, Fingerprint, Plus, Trash2, Loader2, CheckCircle, XCircle, LogOut, AlertTriangle } from 'lucide-react';
import { motion } from 'motion/react';

interface Passkey {
  id: number;
  displayName: string;
  createdAt: string;
}

export default function SecuritySettings() {
  const { t } = useLanguage();
  const { logout } = useAuth();
  const [twoFaEnabled, setTwoFaEnabled] = useState(false);
  const [setupData, setSetupData] = useState<{ secret: string; qrCode: string } | null>(null);
  const [totpCode, setTotpCode] = useState('');
  const [passkeys, setPasskeys] = useState<Passkey[]>([]);
  const [message, setMessage] = useState<{ text: string; success: boolean } | null>(null);
  const [loading, setLoading] = useState(true);
  const [revoking, setRevoking] = useState(false);
  const [confirmRevoke, setConfirmRevoke] = useState(false);

  const revokeAllSessions = async () => {
    setRevoking(true);
    try {
      await api.auth.revokeSessions();
      setMessage({ text: 'All sessions revoked. Logging you out…', success: true });
      // Current JWT is now invalid, so log out after a brief delay
      setTimeout(() => logout(), 1500);
    } catch {
      setMessage({ text: 'Failed to revoke sessions', success: false });
      setConfirmRevoke(false);
    } finally {
      setRevoking(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const loadData = async () => {
    try {
      const [tfStatus, pkList] = await Promise.all([
        api.twoFactor.status(),
        api.passkeys.list()
      ]);
      setTwoFaEnabled(tfStatus.enabled);
      setPasskeys(pkList);
    } catch {
      // Not critical
    } finally {
      setLoading(false);
    }
  };

  const setup2FA = async () => {
    try {
      const data = await api.twoFactor.setup();
      setSetupData(data);
      setMessage(null);
    } catch {
      setMessage({ text: 'Failed to setup 2FA', success: false });
    }
  };

  const verify2FA = async () => {
    try {
      const result = await api.twoFactor.verify({ code: totpCode });
      if (result.success) {
        setTwoFaEnabled(true);
        setSetupData(null);
        setTotpCode('');
        setMessage({ text: '2FA enabled successfully!', success: true });
      } else {
        setMessage({ text: 'Invalid code. Try again.', success: false });
      }
    } catch {
      setMessage({ text: 'Failed to verify code', success: false });
    }
  };

  const disable2FA = async () => {
    try {
      await api.twoFactor.disable();
      setTwoFaEnabled(false);
      setMessage({ text: '2FA disabled', success: true });
    } catch {
      setMessage({ text: 'Failed to disable 2FA', success: false });
    }
  };

  const registerPasskey = async () => {
    try {
      // Server returns Yubico's PublicKeyCredentialCreationOptions shape
      // with base64url-encoded challenge / user.id / excludeCredentials ids.
      const options = await api.passkeys.registerBegin();

      const userInfo = options.user as { id: string; name: string; displayName: string };
      const rawExclude = (options.excludeCredentials as Array<{ type: string; id: string; transports?: string[] }> | undefined) || [];
      const publicKeyOptions: PublicKeyCredentialCreationOptions = {
        challenge: base64UrlToBuffer(options.challenge as string),
        rp: options.rp as PublicKeyCredentialRpEntity,
        user: {
          id: base64UrlToBuffer(userInfo.id),
          name: userInfo.name,
          displayName: userInfo.displayName,
        },
        pubKeyCredParams: options.pubKeyCredParams as PublicKeyCredentialParameters[],
        timeout: (options.timeout as number) || 60000,
        attestation: (options.attestation as AttestationConveyancePreference) || 'none',
        authenticatorSelection: options.authenticatorSelection as AuthenticatorSelectionCriteria,
        excludeCredentials: rawExclude.map(c => ({
          type: 'public-key' as const,
          id: base64UrlToBuffer(c.id),
          transports: c.transports as AuthenticatorTransport[] | undefined,
        })),
      };

      const credential = await navigator.credentials.create({ publicKey: publicKeyOptions }) as PublicKeyCredential;
      if (!credential) throw new Error('No credential created');

      const response = credential.response as AuthenticatorAttestationResponse;

      // Build the standard WebAuthn registration response JSON for Yubico
      // to verify on the server.
      const responseJson = JSON.stringify({
        id: credential.id,
        rawId: bufferToBase64Url(credential.rawId),
        type: credential.type,
        response: {
          attestationObject: bufferToBase64Url(response.attestationObject),
          clientDataJSON: bufferToBase64Url(response.clientDataJSON),
          transports: response.getTransports?.() || [],
        },
        clientExtensionResults: credential.getClientExtensionResults(),
      });

      await api.passkeys.registerFinish({
        responseJson,
        displayName: 'Passkey ' + new Date().toLocaleDateString(),
      });

      setMessage({ text: 'Passkey registered!', success: true });
      loadData();
    } catch (err: unknown) {
      setMessage({ text: err instanceof Error ? err.message : 'Passkey registration failed', success: false });
    }
  };

  const base64UrlToBuffer = (b64url: string): ArrayBuffer => {
    const b64 = b64url.replace(/-/g, '+').replace(/_/g, '/');
    const padded = b64 + '='.repeat((4 - b64.length % 4) % 4);
    const bytes = Uint8Array.from(atob(padded), c => c.charCodeAt(0));
    return bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer;
  };

  const deletePasskey = async (id: number) => {
    try {
      await api.passkeys.delete(id);
      setPasskeys(p => p.filter(pk => pk.id !== id));
      setMessage({ text: 'Passkey removed', success: true });
    } catch {
      setMessage({ text: 'Failed to remove passkey', success: false });
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center py-20">
        <Loader2 className="w-6 h-6 animate-spin text-yellow-500" />
      </div>
    );
  }

  return (
    <div className="space-y-8">
      {/* Message Banner */}
      {message && (
        <motion.div
          initial={{ opacity: 0, y: -10 }}
          animate={{ opacity: 1, y: 0 }}
          className={`flex items-center gap-2 px-4 py-3 rounded-xl text-sm font-medium ${
            message.success ? 'bg-green-500/10 text-green-400 border border-green-500/20'
            : 'bg-red-500/10 text-red-400 border border-red-500/20'
          }`}
        >
          {message.success ? <CheckCircle className="w-4 h-4" /> : <XCircle className="w-4 h-4" />}
          {message.text}
        </motion.div>
      )}

      {/* Two-Factor Authentication */}
      <section className="bg-zinc-900/50 border border-zinc-800 rounded-2xl overflow-hidden">
        <div className="p-6 border-b border-zinc-800 flex items-center gap-3">
          <Shield className="w-5 h-5 text-yellow-500" />
          <div>
            <h3 className="text-white font-semibold">Two-Factor Authentication</h3>
            <p className="text-zinc-500 text-sm">Add an extra layer of security with an authenticator app</p>
          </div>
          <div className="ml-auto">
            {twoFaEnabled ? (
              <span className="px-3 py-1 bg-green-500/10 text-green-400 text-xs font-bold rounded-full border border-green-500/20">
                ENABLED
              </span>
            ) : (
              <span className="px-3 py-1 bg-zinc-800 text-zinc-500 text-xs font-bold rounded-full">
                DISABLED
              </span>
            )}
          </div>
        </div>

        <div className="p-6">
          {twoFaEnabled ? (
            <button
              onClick={disable2FA}
              className="px-4 py-2 bg-red-500/10 text-red-400 text-sm font-medium rounded-xl border border-red-500/20 hover:bg-red-500/20 transition-colors"
            >
              Disable 2FA
            </button>
          ) : setupData ? (
            <div className="space-y-4">
              <p className="text-zinc-400 text-sm">
                Scan this QR code with Google Authenticator, Authy, or any TOTP app:
              </p>
              {setupData.qrCode && (
                <div className="bg-zinc-100 p-4 rounded-xl w-fit">
                  <img src={setupData.qrCode} alt="QR Code" className="w-48 h-48" />
                </div>
              )}
              <p className="text-zinc-500 text-xs">
                Manual key: <code className="text-zinc-300 bg-zinc-800 px-2 py-0.5 rounded">{setupData.secret}</code>
              </p>
              <div className="flex items-center gap-3">
                <input
                  type="text"
                  value={totpCode}
                  onChange={e => setTotpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder={t('form.placeholder.code_6_digits_label')}
                  className="w-40 px-4 py-2 bg-zinc-800 border border-zinc-700 rounded-xl text-white text-center text-lg tracking-[0.3em] font-mono focus:border-yellow-500 focus:outline-none"
                  maxLength={6}
                />
                <button
                  onClick={verify2FA}
                  disabled={totpCode.length !== 6}
                  className="px-4 py-2 bg-yellow-500 text-black text-sm font-bold rounded-xl disabled:opacity-40 hover:bg-yellow-400 transition-colors"
                >
                  Verify & Enable
                </button>
              </div>
            </div>
          ) : (
            <button
              onClick={setup2FA}
              className="px-4 py-2 bg-yellow-500/10 text-yellow-500 text-sm font-medium rounded-xl border border-yellow-500/20 hover:bg-yellow-500/20 transition-colors"
            >
              Set Up 2FA
            </button>
          )}
        </div>
      </section>

      {/* Passkeys */}
      <section className="bg-zinc-900/50 border border-zinc-800 rounded-2xl overflow-hidden">
        <div className="p-6 border-b border-zinc-800 flex items-center gap-3">
          <Fingerprint className="w-5 h-5 text-yellow-500" />
          <div>
            <h3 className="text-white font-semibold">Passkeys</h3>
            <p className="text-zinc-500 text-sm">Sign in with biometrics (Face ID, Touch ID, Windows Hello)</p>
          </div>
          <button
            onClick={registerPasskey}
            className="ml-auto flex items-center gap-1.5 px-3 py-1.5 bg-yellow-500/10 text-yellow-500 text-xs font-bold rounded-xl border border-yellow-500/20 hover:bg-yellow-500/20 transition-colors"
          >
            <Plus className="w-3.5 h-3.5" />
            Add Passkey
          </button>
        </div>

        <div className="p-6">
          {passkeys.length === 0 ? (
            <p className="text-zinc-500 text-sm">No passkeys registered. Add one for faster sign-in.</p>
          ) : (
            <div className="space-y-3">
              {passkeys.map(pk => (
                <div key={pk.id} className="flex items-center justify-between p-3 bg-zinc-800/50 rounded-xl border border-zinc-700/50">
                  <div className="flex items-center gap-3">
                    <Fingerprint className="w-4 h-4 text-zinc-400" />
                    <div>
                      <p className="text-white text-sm font-medium">{pk.displayName}</p>
                      <p className="text-zinc-500 text-xs">Added {new Date(pk.createdAt).toLocaleDateString()}</p>
                    </div>
                  </div>
                  <button
                    onClick={() => deletePasskey(pk.id)}
                    className="p-1.5 text-zinc-500 hover:text-red-400 hover:bg-red-500/10 rounded-lg transition-colors"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>
      </section>

      {/* Session Management */}
      <section className="bg-zinc-900/50 border border-zinc-800 rounded-2xl overflow-hidden">
        <div className="p-6 border-b border-zinc-800 flex items-center gap-3">
          <LogOut className="w-5 h-5 text-yellow-500" />
          <div>
            <h3 className="text-white font-semibold">Session Management</h3>
            <p className="text-zinc-500 text-sm">Sign out of all devices and browsers</p>
          </div>
        </div>

        <div className="p-6">
          {!confirmRevoke ? (
            <button
              onClick={() => setConfirmRevoke(true)}
              className="flex items-center gap-2 px-4 py-2 bg-red-500/10 text-red-400 text-sm font-medium rounded-xl border border-red-500/20 hover:bg-red-500/20 transition-colors"
            >
              <LogOut className="w-4 h-4" />
              Log Out Everywhere
            </button>
          ) : (
            <div className="space-y-3">
              <div className="flex items-start gap-2 px-4 py-3 bg-amber-500/10 border border-amber-500/20 rounded-xl">
                <AlertTriangle className="w-4 h-4 text-amber-400 mt-0.5 shrink-0" />
                <p className="text-amber-400 text-sm">
                  This will sign you out of <strong>all devices</strong>, including this one. You'll need to log in again.
                </p>
              </div>
              <div className="flex items-center gap-3">
                <button
                  onClick={revokeAllSessions}
                  disabled={revoking}
                  className="flex items-center gap-2 px-4 py-2 bg-red-500 text-white text-sm font-bold rounded-xl hover:bg-red-600 transition-colors disabled:opacity-50"
                >
                  {revoking ? <Loader2 className="w-4 h-4 animate-spin" /> : <LogOut className="w-4 h-4" />}
                  {revoking ? 'Revoking…' : 'Confirm Log Out Everywhere'}
                </button>
                <button
                  onClick={() => setConfirmRevoke(false)}
                  className="px-4 py-2 text-zinc-400 text-sm hover:text-white transition-colors"
                >
                  Cancel
                </button>
              </div>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}

function bufferToBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  bytes.forEach(b => binary += String.fromCharCode(b));
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=/g, '');
}
