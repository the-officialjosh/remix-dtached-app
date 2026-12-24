import { isPresent } from '../../../lib/utils';
import { useMemo, useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { uniformsApi, type UniformRequestDto } from '../../../lib/api/uniform';

interface Props {
  request: UniformRequestDto;
  onQuoted: (updated: UniformRequestDto) => void;
}

const CAN_QUOTE_STATUSES: UniformRequestDto['status'][] = ['PENDING', 'QUOTED'];

export function QuoteTab({ request, onQuoted }: Props) {
  const { t } = useLanguage();

  const canQuote = CAN_QUOTE_STATUSES.includes(request.status);

  const initialAmountDollars = useMemo(() => {
    if (!isPresent(request.quoteAmountCents)) return '';
    return (request.quoteAmountCents / 100).toFixed(2);
  }, [request.quoteAmountCents]);

  const [amountDollars, setAmountDollars] = useState<string>(initialAmountDollars);
  const [currency, setCurrency] = useState<string>(request.quoteCurrency ?? 'CAD');
  // Prefill existing notes so a revise that only edits the amount doesn't
  // silently blank them out.
  const [notes, setNotes] = useState<string>(request.quoteNotes ?? '');
  const [submitting, setSubmitting] = useState(false);
  const [message, setMessage] = useState<{ kind: 'success' | 'error'; text: string } | null>(null);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setMessage(null);

    const dollarsNum = Number.parseFloat(amountDollars);
    if (!Number.isFinite(dollarsNum) || dollarsNum <= 0) {
      setMessage({ kind: 'error', text: t('uniform.admin.quote.amount_required') });
      return;
    }
    const amountCents = Math.round(dollarsNum * 100);

    setSubmitting(true);
    try {
      const updated = await uniformsApi.sendQuote(request.id, {
        amountCents,
        currency,
        quoteNotes: notes.trim() ? notes.trim() : undefined,
      });
      setMessage({ kind: 'success', text: t('uniform.admin.quote.success') });
      onQuoted(updated);
    } catch (err) {
      const text = err instanceof Error ? err.message : t('uniform.admin.quote.error');
      setMessage({ kind: 'error', text });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4 text-sm">
      <h4 className="font-black uppercase italic tracking-tighter text-base">
        {t('uniform.admin.quote.title')}
      </h4>

      {isPresent(request.quoteAmountCents) && (
        <p className="text-xs text-zinc-400">
          {t('uniform.admin.quote.current_quote')
            .replace('{amount}', (request.quoteAmountCents / 100).toFixed(2))
            .replace('{currency}', request.quoteCurrency ?? 'CAD')}
        </p>
      )}

      {!canQuote && (
        <p className="rounded border border-yellow-800/60 bg-yellow-900/20 px-3 py-2 text-yellow-300">
          {t('uniform.admin.quote.status_blocked')}
        </p>
      )}

      <div>
        <label htmlFor="quote-amount" className="block text-zinc-400 mb-1">
          {t('uniform.admin.quote.amount')}
        </label>
        <input
          id="quote-amount"
          type="number"
          inputMode="decimal"
          step="0.01"
          min="0"
          value={amountDollars}
          onChange={(e) => setAmountDollars(e.target.value)}
          disabled={!canQuote || submitting}
          className="w-full rounded bg-zinc-900/60 border border-zinc-800 px-3 py-2 text-white"
          required
        />
        <p className="mt-1 text-xs text-zinc-500">{t('uniform.admin.quote.amount.hint')}</p>
      </div>

      <div>
        <label htmlFor="quote-currency" className="block text-zinc-400 mb-1">
          {t('uniform.admin.quote.currency')}
        </label>
        <select
          id="quote-currency"
          value={currency}
          onChange={(e) => setCurrency(e.target.value)}
          disabled={!canQuote || submitting}
          className="w-full rounded bg-zinc-900/60 border border-zinc-800 px-3 py-2 text-white"
        >
          <option value="CAD">CAD</option>
          <option value="USD">USD</option>
        </select>
      </div>

      <div>
        <label htmlFor="quote-notes" className="block text-zinc-400 mb-1">
          {t('uniform.admin.quote.notes')}
        </label>
        <textarea
          id="quote-notes"
          value={notes}
          onChange={(e) => setNotes(e.target.value)}
          disabled={!canQuote || submitting}
          rows={4}
          maxLength={2000}
          className="w-full rounded bg-zinc-900/60 border border-zinc-800 px-3 py-2 text-white"
        />
        <p className="mt-1 text-xs text-zinc-500">{t('uniform.admin.quote.notes.hint')}</p>
      </div>

      {message && (
        <p
          role={message.kind === 'error' ? 'alert' : 'status'}
          className={
            message.kind === 'error'
              ? 'rounded border border-red-800/60 bg-red-900/20 px-3 py-2 text-red-300'
              : 'rounded border border-emerald-800/60 bg-emerald-900/20 px-3 py-2 text-emerald-300'
          }
        >
          {message.text}
        </p>
      )}

      <button
        type="submit"
        disabled={!canQuote || submitting}
        className="w-full rounded bg-yellow-500 px-4 py-2 font-bold text-on-accent disabled:opacity-50"
      >
        {submitting ? t('uniform.admin.quote.submitting') : t('uniform.admin.quote.submit')}
      </button>
    </form>
  );
}
