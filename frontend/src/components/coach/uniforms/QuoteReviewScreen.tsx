import { isPresent } from '../../../lib/utils';
import { useState } from 'react';
import { FileCheck, Loader2 } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { paymentsApi } from '../../../lib/api/payment';
import type { UniformRequestDto } from '../../../lib/api/uniform';

interface Props {
  request: UniformRequestDto;
}

export function QuoteReviewScreen({ request }: Props) {
  const { t } = useLanguage();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isPresent(request.quoteAmountCents)) return null;

  async function handlePay() {
    setError(null);
    setLoading(true);
    try {
      const res = await paymentsApi.checkoutUniformRequest(request.id);
      if (res?.url) {
        window.location.assign(res.url);
      } else {
        setError(t('uniform.coach.quote.error'));
        setLoading(false);
      }
    } catch (err) {
      const msg = err instanceof Error ? err.message : t('uniform.coach.quote.error');
      setError(msg);
      setLoading(false);
    }
  }

  const dollars = (request.quoteAmountCents / 100).toFixed(2);
  const currency = request.quoteCurrency ?? 'CAD';

  return (
    <div className="rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-5 space-y-4">
      <div className="flex items-center gap-3">
        <FileCheck className="w-5 h-5 text-yellow-500" />
        <h3 className="font-black uppercase italic tracking-tighter">
          {t('uniform.coach.quote.heading')}
        </h3>
      </div>

      <div className="flex items-baseline justify-between">
        <span className="text-sm text-zinc-400">{t('uniform.coach.quote.amount')}</span>
        <span className="text-3xl font-bold">
          ${dollars} {currency}
        </span>
      </div>

      {request.quoteNotes && (
        <div className="space-y-1">
          <p className="text-xs uppercase text-zinc-500">
            {t('uniform.coach.quote.notes_title')}
          </p>
          <p className="text-sm text-zinc-300 whitespace-pre-wrap">
            {request.quoteNotes}
          </p>
        </div>
      )}

      {error && (
        <p role="alert" className="rounded border border-red-800/60 bg-red-900/20 px-3 py-2 text-sm text-red-300">
          {error}
        </p>
      )}

      <button
        type="button"
        onClick={handlePay}
        disabled={loading}
        className="w-full flex items-center justify-center gap-2 rounded bg-yellow-500 px-4 py-3 font-bold text-on-accent disabled:opacity-60"
      >
        {loading ? (
          <>
            <Loader2 className="w-4 h-4 animate-spin" />
            {t('uniform.coach.quote.redirecting')}
          </>
        ) : (
          t('uniform.coach.quote.pay')
        )}
      </button>
    </div>
  );
}
