import { useEffect } from 'react';
import { api } from '../lib/api';

type ShowToast = (message: string, type: 'success' | 'error' | 'info' | 'warning') => void;
type SetActiveTab = (tab: string) => void;
type SetResetToken = (token: string | null) => void;

/**
 * Handles URL side-effects triggered on mount:
 *  - Email confirmation token  (?token=...)
 *  - Password reset token      (?reset_token=... or /reset-password?token=...)
 *
 * Consume the URL parameters once, then clear them from history.
 */
export function useEmailConfirmationHandler(
  showToast: ShowToast,
  setActiveTab: SetActiveTab,
  setResetToken: SetResetToken,
) {
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const resetTokenParam =
      params.get('reset_token') ||
      (window.location.pathname.includes('reset-password') ? params.get('token') : null);
    const token = params.get('token');

    if (token && !resetTokenParam) {
      api.auth.confirmEmail(token)
        .then(() => {
          showToast('Email confirmed successfully!', 'success');
        })
        .catch(() => {
          showToast('Email confirmation failed or expired.', 'error');
        });
      // Clean URL
      window.history.replaceState({}, '', window.location.pathname);
    }

    // Handle password reset token from URL
    if (resetTokenParam) {
      setResetToken(resetTokenParam);
      setActiveTab('reset-password');
      window.history.replaceState({}, '', '/');
    }
  }, [setActiveTab, setResetToken, showToast]);
}

/**
 * Handles Stripe payment redirect query params on mount:
 *  - ?payment=success  → success toast + navigate to dashboard
 *  - ?payment=cancelled → info toast + navigate to dashboard
 *
 * Consume the URL parameters once, then clear them from history.
 */
export function useStripeRedirectHandler(
  showToast: ShowToast,
  setActiveTab: SetActiveTab,
) {
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const paymentStatus = params.get('payment');
    if (paymentStatus === 'success') {
      showToast('Payment successful! Your account has been updated.', 'success');
      setActiveTab('dashboard');
      window.history.replaceState({}, '', '/dashboard');
    } else if (paymentStatus === 'cancelled') {
      showToast('Payment was cancelled. No charge was made.', 'info');
      setActiveTab('dashboard');
      window.history.replaceState({}, '', '/dashboard');
    }
  }, [setActiveTab, showToast]);
}
