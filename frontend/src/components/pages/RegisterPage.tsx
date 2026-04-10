import React, { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { UserPlus, LogIn, Mail, Lock, User, AlertCircle, Shield, Trophy, Zap, CheckCircle, ChevronDown, Clipboard } from 'lucide-react';
import { API_URL } from '../../lib/api';

interface RegisterPageProps {
  onSwitchToLogin: () => void;
}

function getPasswordStrength(pw: string): number {
  if (!pw) return 0;
  let score = 0;
  if (pw.length >= 8) score++;
  if (pw.length >= 10) score++;
  if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) score++;
  if (/[0-9]/.test(pw)) score++;
  if (/[^A-Za-z0-9]/.test(pw)) score++;
  if (score <= 1) return 1;
  if (score <= 3) return 2;
  return 3;
}

const strengthColors = ['', 'bg-red-500', 'bg-yellow-500', 'bg-green-500'];
const strengthLabels = ['', 'Weak', 'Good', 'Strong'];

export default function RegisterPage({ onSwitchToLogin }: RegisterPageProps) {
  const { register, socialLogin, token } = useAuth();
  const { t } = useLanguage();
  const [form, setForm] = useState({
    email: '',
    password: '',
    firstName: '',
    lastName: '',
  });
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [googleLoading, setGoogleLoading] = useState(false);

  // Coach fork state
  const [isCoach, setIsCoach] = useState(false);
  const [staffTag, setStaffTag] = useState('');

  const handleGoogleSignup = async () => {
    setError('');
    setGoogleLoading(true);
    try {
      await socialLogin('google');
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Google sign-up failed');
    } finally {
      setGoogleLoading(false);
    }
  };

  const strength = getPasswordStrength(form.password);
  const passwordsMatch = form.password === confirmPassword;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (!passwordsMatch) {
      setError(t('auth.passwords_no_match'));
      return;
    }
    setLoading(true);
    try {
      await register(form);

      // If coach with team tag, try to join immediately after registration
      if (isCoach && staffTag.trim()) {

        if (token) {
          try {
            await fetch(`${API_URL}/teams/join-by-tag`, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
              body: JSON.stringify({ teamTag: staffTag.trim().toUpperCase() }),
            });
          } catch {
            // Team join failed — they can still do it from their dashboard
          }
        }
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('auth.registration_failed'));
    } finally {
      setLoading(false);
    }
  };

  const update = (field: string, value: string) =>
    setForm((prev) => ({ ...prev, [field]: value }));

  const benefits = [
    { icon: Trophy, text: t('auth.benefit_stats') },
    { icon: Zap, text: t('auth.benefit_live') },
    { icon: Shield, text: t('auth.benefit_team') },
  ];

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex items-center justify-center min-h-[60vh] py-8"
    >
      <div className="w-full max-w-4xl grid grid-cols-1 lg:grid-cols-5 gap-8">
        {/* Left — Benefits Panel */}
        <div className="lg:col-span-2 hidden lg:flex flex-col justify-center space-y-8">
          <div>
            <h2 className="text-3xl font-black text-white tracking-tighter italic uppercase mb-3">{t('auth.join_community')}</h2>
            <p className="text-sm text-zinc-400 leading-relaxed">{t('auth.join_desc')}</p>
          </div>

          <div className="space-y-4">
            {benefits.map((b, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, x: -20 }}
                animate={{ opacity: 1, x: 0 }}
                transition={{ delay: 0.3 + i * 0.1 }}
                className="flex items-center gap-3 p-4 bg-zinc-900/40 border border-zinc-800 rounded-xl"
              >
                <div className="w-10 h-10 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center shrink-0">
                  <b.icon className="w-5 h-5 text-yellow-500" />
                </div>
                <p className="text-sm text-zinc-300 font-medium">{b.text}</p>
              </motion.div>
            ))}
          </div>

          <div className="flex items-center gap-3">
            <div className="flex -space-x-2">
              {[1, 2, 3, 4].map(i => (
                <div key={i} className="w-8 h-8 rounded-full bg-zinc-800 border-2 border-zinc-900 flex items-center justify-center text-[9px] font-bold text-zinc-400">
                  {String.fromCharCode(64 + i)}
                </div>
              ))}
            </div>
            <p className="text-xs text-zinc-500 font-medium">{t('auth.athletes_joined')}</p>
          </div>
        </div>

        {/* Right — Form */}
        <div className="lg:col-span-3">
          <div className="text-center mb-6">
            <div className="inline-flex items-center justify-center w-14 h-14 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-4">
              <UserPlus className="w-7 h-7 text-yellow-500" />
            </div>
            <h1 className="text-2xl font-black text-white tracking-tight">{t('auth.create_account')}</h1>
            <p className="text-zinc-500 mt-1 text-sm">{t('auth.join_platform')}</p>
          </div>

          <form onSubmit={handleSubmit} className="bg-zinc-900/60 border border-zinc-800 rounded-2xl p-6 md:p-8 space-y-4 backdrop-blur-sm">
            {/* Gradient top edge */}
            <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-yellow-500/30 to-transparent rounded-t-2xl" />

            {error && (
              <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
                <AlertCircle className="w-4 h-4 flex-shrink-0" />
                {error}
              </div>
            )}

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.first_name')}</label>
                <div className="relative">
                  <User className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                  <input
                    type="text"
                    value={form.firstName}
                    onChange={(e) => update('firstName', e.target.value)}
                    className="w-full pl-12 pr-4 py-3 bg-zinc-800/60 border border-zinc-700/50 rounded-xl text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
                    placeholder={t('auth.first_name')}
                    required
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.last_name')}</label>
                <input
                  type="text"
                  value={form.lastName}
                  onChange={(e) => update('lastName', e.target.value)}
                  className="w-full px-4 py-3 bg-zinc-800/60 border border-zinc-700/50 rounded-xl text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
                  placeholder={t('auth.last_name')}
                  required
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.email_label')}</label>
              <div className="relative">
                <Mail className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <input
                  type="email"
                  value={form.email}
                  onChange={(e) => update('email', e.target.value)}
                  className="w-full pl-12 pr-4 py-3 bg-zinc-800/60 border border-zinc-700/50 rounded-xl text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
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
                  value={form.password}
                  onChange={(e) => update('password', e.target.value)}
                  className="w-full pl-12 pr-4 py-3 bg-zinc-800/60 border border-zinc-700/50 rounded-xl text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
                  placeholder={t('auth.min_chars')}
                  required
                  minLength={8}
                />
              </div>
              {form.password.length > 0 && (
                <div className="flex items-center gap-2 mt-2">
                  <div className="flex gap-1 flex-1">
                    {[1, 2, 3].map((level) => (
                      <div
                        key={level}
                        className={`h-1 flex-1 rounded-full transition-all duration-300 ${
                          strength >= level ? strengthColors[strength] : 'bg-zinc-700'
                        }`}
                      />
                    ))}
                  </div>
                  <span className={`text-[10px] font-bold uppercase tracking-widest ${
                    strength === 1 ? 'text-red-400' : strength === 2 ? 'text-yellow-400' : 'text-green-400'
                  }`}>{strengthLabels[strength]}</span>
                </div>
              )}
            </div>

            <div>
              <label className="block text-xs font-bold text-zinc-400 uppercase tracking-widest mb-2">{t('auth.confirm_password')}</label>
              <div className="relative">
                <Lock className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                <input
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  className={`w-full pl-12 pr-12 py-3 bg-zinc-800/60 border rounded-xl text-white placeholder-zinc-600 focus:outline-none transition-colors ${
                    confirmPassword.length > 0
                      ? passwordsMatch
                        ? 'border-green-500/50'
                        : 'border-red-500/50'
                      : 'border-zinc-700/50 focus:border-yellow-500/50'
                  }`}
                  placeholder={t('auth.confirm_password')}
                  required
                  minLength={8}
                />
                {confirmPassword.length > 0 && passwordsMatch && (
                  <CheckCircle className="absolute right-4 top-1/2 -translate-y-1/2 w-4 h-4 text-green-500" />
                )}
              </div>
            </div>

            {/* Coach Fork */}
            <div className="border border-zinc-800 rounded-xl overflow-hidden">
              <button
                type="button"
                onClick={() => setIsCoach(!isCoach)}
                className="w-full flex items-center justify-between px-4 py-3 text-left hover:bg-zinc-800/30 transition-colors"
              >
                <div className="flex items-center gap-2">
                  <Clipboard className="w-4 h-4 text-amber-500" />
                  <span className="text-xs font-bold text-zinc-400 uppercase tracking-widest">Are you a coach?</span>
                </div>
                <ChevronDown className={`w-4 h-4 text-zinc-500 transition-transform ${isCoach ? 'rotate-180' : ''}`} />
              </button>
              <AnimatePresence>
                {isCoach && (
                  <motion.div
                    initial={{ height: 0, opacity: 0 }}
                    animate={{ height: 'auto', opacity: 1 }}
                    exit={{ height: 0, opacity: 0 }}
                    className="overflow-hidden"
                  >
                    <div className="px-4 pb-4 space-y-3 border-t border-zinc-800 pt-3">
                      <p className="text-xs text-zinc-400">
                        If your team has been approved, enter the <strong className="text-white">Staff Team Tag</strong> shared by the Head Coach.
                      </p>
                      <div className="relative">
                        <Clipboard className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
                        <input
                          type="text"
                          value={staffTag}
                          onChange={(e) => setStaffTag(e.target.value)}
                          className="w-full pl-12 pr-4 py-3 bg-zinc-800/60 border border-zinc-700/50 rounded-xl text-white font-mono uppercase tracking-widest placeholder-zinc-600 focus:border-amber-500/50 focus:outline-none transition-colors"
                          placeholder="e.g. DTX-9SYSMG"
                        />
                      </div>
                      <div className="flex items-center gap-4">
                        <div className="flex-1 border-t border-zinc-800" />
                        <span className="text-[10px] text-zinc-600 uppercase font-bold tracking-widest">or</span>
                        <div className="flex-1 border-t border-zinc-800" />
                      </div>
                      <p className="text-xs text-zinc-500">
                        Don't have a team tag?{' '}
                        <a href="/contact?type=team-interest" className="text-amber-400 hover:text-amber-300 underline transition-colors">
                          Fill out the team interest form
                        </a>{' '}
                        and we'll get your team set up.
                      </p>
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>

            <button
              type="submit"
              disabled={loading || !passwordsMatch || form.password.length < 8}
              className="w-full py-3.5 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:cursor-not-allowed shadow-[0_0_40px_rgba(234,179,8,0.15)] hover:shadow-[0_0_60px_rgba(234,179,8,0.25)]"
            >
              {loading ? t('auth.creating_account') : t('auth.create_account')}
            </button>

            {/* Social Sign-Up Divider */}
            <div className="flex items-center gap-3">
              <div className="flex-1 h-px bg-zinc-800" />
              <span className="text-xs text-zinc-600 uppercase tracking-widest font-medium">or</span>
              <div className="flex-1 h-px bg-zinc-800" />
            </div>

            {/* Google Sign-Up */}
            <button
              type="button"
              onClick={handleGoogleSignup}
              disabled={loading || googleLoading}
              className="w-full py-3 bg-zinc-100 text-zinc-900 font-bold rounded-xl hover:bg-zinc-200 transition-all flex items-center justify-center gap-3 disabled:opacity-50 border border-zinc-300"
            >
              <svg className="w-5 h-5" viewBox="0 0 24 24"><path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.1z" fill="#4285F4"/><path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/><path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05"/><path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></svg>
              Sign up with Google
            </button>

            <div className="text-center pt-1">
              <button
                type="button"
                onClick={onSwitchToLogin}
                className="text-sm text-zinc-400 hover:text-yellow-500 transition-colors inline-flex items-center gap-1"
              >
                <LogIn className="w-3 h-3" />
                {t('auth.have_account')}
              </button>
            </div>
          </form>
        </div>
      </div>
    </motion.div>
  );
}
