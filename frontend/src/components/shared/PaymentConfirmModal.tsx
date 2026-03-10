import React, { useState } from 'react';
import { X, CreditCard, Shield, AlertTriangle } from 'lucide-react';
import { calculateTax } from '../../lib/tax';

interface PaymentConfirmModalProps {
  open: boolean;
  onClose: () => void;
  onConfirm: () => Promise<void>;
  title: string;
  description: string;
  priceCents: number;
  province?: string;
}

export default function PaymentConfirmModal({
  open,
  onClose,
  onConfirm,
  title,
  description,
  priceCents,
  province = 'QC',
}: PaymentConfirmModalProps) {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const tax = calculateTax(priceCents, province);

  const formatCurrency = (cents: number) => `$${(cents / 100).toFixed(2)}`;

  const handleConfirm = async () => {
    setLoading(true);
    setError('');
    try {
      await onConfirm();
    } catch (err: any) {
      setError(err.message || 'Payment failed. Please try again.');
      setLoading(false);
    }
  };

  if (!open) return null;

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center">
      {/* Backdrop */}
      <div className="absolute inset-0 bg-black/70 backdrop-blur-sm" onClick={onClose} />

      {/* Modal */}
      <div className="relative bg-zinc-900 border border-zinc-700 rounded-3xl w-full max-w-md mx-4 shadow-2xl overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-5 border-b border-zinc-800">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center">
              <CreditCard className="w-5 h-5 text-yellow-500" />
            </div>
            <div>
              <h3 className="text-white font-black text-lg uppercase tracking-tight">{title}</h3>
              <p className="text-[10px] text-zinc-500 mt-0.5">{description}</p>
            </div>
          </div>
          <button onClick={onClose} className="p-2 text-zinc-500 hover:text-white transition-colors rounded-xl hover:bg-zinc-800">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Price Breakdown */}
        <div className="px-6 py-5 space-y-3">
          <div className="space-y-2">
            <div className="flex justify-between text-sm">
              <span className="text-zinc-400">Subtotal</span>
              <span className="text-white font-bold">{formatCurrency(tax.subtotalCents)}</span>
            </div>
            {tax.lines.map((line, i) => (
              <div key={i} className="flex justify-between text-sm">
                <span className="text-zinc-500">{line.name}</span>
                <span className="text-zinc-300">{formatCurrency(line.amountCents)}</span>
              </div>
            ))}
          </div>

          <div className="border-t border-zinc-800 pt-3 flex justify-between">
            <span className="text-white font-bold text-lg">Total</span>
            <span className="text-yellow-500 font-black text-xl">{formatCurrency(tax.totalCents)}</span>
          </div>

          <div className="flex items-center gap-2 bg-zinc-800/50 border border-zinc-800 px-3 py-2.5 rounded-xl mt-2">
            <Shield className="w-4 h-4 text-green-400 shrink-0" />
            <p className="text-[10px] text-zinc-500">Secure checkout powered by Stripe. All payments are non-refundable per organizational policy.</p>
          </div>
        </div>

        {/* Error */}
        {error && (
          <div className="px-6 pb-2">
            <div className="flex items-center gap-2 bg-red-500/10 border border-red-500/20 px-3 py-2.5 rounded-xl">
              <AlertTriangle className="w-4 h-4 text-red-400 shrink-0" />
              <p className="text-xs text-red-400">{error}</p>
            </div>
          </div>
        )}

        {/* Actions */}
        <div className="px-6 py-5 border-t border-zinc-800 flex gap-3">
          <button
            onClick={onClose}
            disabled={loading}
            className="flex-1 px-4 py-3 bg-zinc-800 text-zinc-400 font-bold text-xs uppercase rounded-xl hover:bg-zinc-700 hover:text-white transition-all disabled:opacity-50"
          >
            Cancel
          </button>
          <button
            onClick={handleConfirm}
            disabled={loading}
            className="flex-1 px-4 py-3 bg-yellow-500 text-black font-black text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center justify-center gap-2"
          >
            {loading ? (
              <>
                <div className="w-4 h-4 border-2 border-black/20 border-t-black rounded-full animate-spin" />
                Processing...
              </>
            ) : (
              <>
                <CreditCard className="w-4 h-4" />
                Pay {formatCurrency(tax.totalCents)}
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
