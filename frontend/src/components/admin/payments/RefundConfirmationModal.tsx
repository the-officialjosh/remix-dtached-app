import { useState } from 'react';
import { AlertTriangle } from 'lucide-react';
import { Modal } from '../../shared/Modal';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';

export interface RefundConfirmationModalProps {
  open: boolean;
  paymentId: number;
  amountCents: number;
  onClose: () => void;
  onSuccess: () => void;
  showToast: (message: string, type?: 'success' | 'error' | 'info') => void;
}

type RefundReason = 'ADMIN_MANUAL' | 'DUPLICATE_CHARGE' | 'PLAYER_REQUESTED';

export function RefundConfirmationModal({
  open,
  paymentId,
  amountCents,
  onClose,
  onSuccess,
  showToast,
}: RefundConfirmationModalProps) {
  const { t } = useLanguage();
  const [customAmount, setCustomAmount] = useState<string>(String(amountCents));
  const [reason, setReason] = useState<RefundReason>('ADMIN_MANUAL');
  const [submitting, setSubmitting] = useState(false);

  const parsedAmount = parseInt(customAmount, 10);
  const isPartial = !isNaN(parsedAmount) && parsedAmount < amountCents;
  const isValid = !isNaN(parsedAmount) && parsedAmount > 0 && parsedAmount <= amountCents;

  const handleSubmit = async () => {
    if (!isValid) return;
    setSubmitting(true);
    try {
      const body = isPartial ? { amountCents: parsedAmount } : undefined;
      await api.payments.adminRefund(paymentId, body);
      showToast(t('admin.refund.success'));
      onSuccess();
      onClose();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : t('admin.refund.error');
      showToast(msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal open={open} onClose={onClose} size="sm">
      <div className="p-6 space-y-5">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-orange-500/10 border border-orange-500/20 rounded-xl">
            <AlertTriangle className="w-5 h-5 text-orange-400" />
          </div>
          <div>
            <h3 className="text-sm font-black text-white uppercase tracking-tight">
              {t('admin.refund.confirmTitle')}
            </h3>
            <p className="text-xs text-zinc-500 mt-0.5">#{paymentId}</p>
          </div>
        </div>

        <p className="text-xs text-zinc-400 leading-relaxed">
          {t('admin.refund.confirmDescription')}
        </p>

        <div className="space-y-3">
          <div>
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest block mb-1">
              {t('admin.refund.amountLabel')}
            </label>
            <input
              type="number"
              min={1}
              max={amountCents}
              value={customAmount}
              onChange={(e) => setCustomAmount(e.target.value)}
              className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-3 py-2 text-white text-sm focus:border-orange-500/60 outline-none transition-colors"
            />
            <p className="text-[10px] text-zinc-600 mt-1">
              {isPartial ? t('admin.refund.partialRefund') : t('admin.refund.fullRefund')} — max {amountCents}
            </p>
          </div>

          <div>
            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest block mb-1">
              {t('admin.refund.reasonLabel')}
            </label>
            <select
              value={reason}
              onChange={(e) => setReason(e.target.value as RefundReason)}
              className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-3 py-2 text-white text-sm focus:border-orange-500/60 outline-none transition-colors"
            >
              <option value="ADMIN_MANUAL">{t('admin.refund.reason.manual')}</option>
              <option value="DUPLICATE_CHARGE">{t('admin.refund.reason.duplicate')}</option>
              <option value="PLAYER_REQUESTED">{t('admin.refund.reason.playerRequested')}</option>
            </select>
          </div>
        </div>

        <div className="flex gap-3 pt-1">
          <button
            type="button"
            onClick={handleSubmit}
            disabled={submitting || !isValid}
            className="flex-1 px-4 py-2.5 bg-orange-500 text-white font-black uppercase text-xs tracking-widest rounded-xl hover:bg-orange-400 transition-all disabled:opacity-40"
          >
            {submitting ? t('admin.refund.submitting') : t('admin.refund.submit')}
          </button>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="px-4 py-2.5 bg-zinc-800/60 text-zinc-400 font-bold uppercase text-xs tracking-widest rounded-xl hover:text-white hover:bg-zinc-700/60 border border-zinc-700/40 transition-all disabled:opacity-40"
          >
            {t('admin.events.cancel')}
          </button>
        </div>
      </div>
    </Modal>
  );
}
