import { isPresent } from '../../../lib/utils';
import { useState } from 'react';
import { AlertTriangle, CheckCircle, XCircle } from 'lucide-react';
import { Modal } from '../../shared/Modal';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';

interface CancellationResult {
  totalRegistrations: number;
  refundedCount: number;
  skippedCount: number;
  errors: string[];
}

export interface EventCancelAndRefundModalProps {
  open: boolean;
  eventId: number;
  eventName: string;
  registrationCount: number;
  onClose: () => void;
  onSuccess: () => void;
  showToast: (message: string, type?: 'success' | 'error' | 'info') => void;
}

export function EventCancelAndRefundModal({
  open,
  eventId,
  eventName,
  registrationCount,
  onClose,
  onSuccess,
  showToast,
}: EventCancelAndRefundModalProps) {
  const { t } = useLanguage();
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState<CancellationResult | null>(null);

  const handleSubmit = async () => {
    setSubmitting(true);
    try {
      const res = await api.admin.cancelEventAndRefund(eventId);
      setResult(res as CancellationResult);
      showToast(t('admin.events.cancelRefund.success'));
      onSuccess();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : t('admin.events.cancelRefund.error');
      showToast(msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleClose = () => {
    setResult(null);
    onClose();
  };

  return (
    <Modal open={open} onClose={handleClose} size="sm">
      <div className="p-6 space-y-5">
        {!isPresent(result) ? (
          <>
            <div className="flex items-center gap-3">
              <div className="p-2 bg-red-500/10 border border-red-500/20 rounded-xl">
                <AlertTriangle className="w-5 h-5 text-red-400" />
              </div>
              <div>
                <h3 className="text-sm font-black text-white uppercase tracking-tight">
                  {t('admin.events.cancelRefund.confirmTitle')}
                </h3>
                <p className="text-xs text-zinc-500 mt-0.5 truncate max-w-[200px]">{eventName}</p>
              </div>
            </div>

            <div className="bg-red-500/5 border border-red-500/20 rounded-xl px-4 py-3">
              <p className="text-xs text-red-300 leading-relaxed">
                {t('admin.events.cancelRefund.warning')}
              </p>
              <p className="text-[10px] text-zinc-500 mt-2">
                {registrationCount} registration(s) affected
              </p>
            </div>

            <div className="flex gap-3 pt-1">
              <button
                type="button"
                onClick={handleSubmit}
                disabled={submitting}
                className="flex-1 px-4 py-2.5 bg-red-500 text-white font-black uppercase text-xs tracking-widest rounded-xl hover:bg-red-400 transition-all disabled:opacity-40"
              >
                {submitting
                  ? t('admin.events.cancelRefund.submitting')
                  : t('admin.events.cancelRefund.submit')}
              </button>
              <button
                type="button"
                onClick={handleClose}
                disabled={submitting}
                className="px-4 py-2.5 bg-zinc-800/60 text-zinc-400 font-bold uppercase text-xs tracking-widest rounded-xl hover:text-white hover:bg-zinc-700/60 border border-zinc-700/40 transition-all disabled:opacity-40"
              >
                {t('admin.events.cancel')}
              </button>
            </div>
          </>
        ) : (
          <>
            <div className="flex items-center gap-3">
              {result.errors.length === 0 ? (
                <div className="p-2 bg-green-500/10 border border-green-500/20 rounded-xl">
                  <CheckCircle className="w-5 h-5 text-green-400" />
                </div>
              ) : (
                <div className="p-2 bg-orange-500/10 border border-orange-500/20 rounded-xl">
                  <XCircle className="w-5 h-5 text-orange-400" />
                </div>
              )}
              <h3 className="text-sm font-black text-white uppercase tracking-tight">
                {t('admin.events.cancelRefund.resultTitle')}
              </h3>
            </div>

            <div className="bg-zinc-800/40 border border-zinc-700/50 rounded-xl px-4 py-3 space-y-1">
              <p className="text-xs text-zinc-300">
                {t('admin.events.cancelRefund.resultLine')
                  .replace('{refunded}', String(result.refundedCount))
                  .replace('{skipped}', String(result.skippedCount))
                  .replace('{errors}', String(result.errors.length))
                  .replace('{total}', String(result.totalRegistrations))}
              </p>
              {result.errors.length > 0 && (
                <ul className="mt-2 space-y-0.5">
                  {result.errors.map((e, i) => (
                    <li key={i} className="text-[10px] text-red-400 font-mono">
                      {e}
                    </li>
                  ))}
                </ul>
              )}
            </div>

            <button
              type="button"
              onClick={handleClose}
              className="w-full px-4 py-2.5 bg-zinc-800/60 text-zinc-300 font-bold uppercase text-xs tracking-widest rounded-xl hover:text-white hover:bg-zinc-700/60 border border-zinc-700/40 transition-all"
            >
              {t('admin.events.cancelRefund.done')}
            </button>
          </>
        )}
      </div>
    </Modal>
  );
}
