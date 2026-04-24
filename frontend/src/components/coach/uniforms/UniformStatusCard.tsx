import { Clock, FileCheck, CreditCard, Factory, Truck, PackageCheck, XCircle } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';

const ICON: Record<UniformRequestDto['status'], LucideIcon> = {
  DRAFT: Clock,
  PENDING: Clock,
  QUOTED: FileCheck,
  PAID: CreditCard,
  IN_PRODUCTION: Factory,
  SHIPPED: Truck,
  DELIVERED: PackageCheck,
  CANCELLED: XCircle,
  QUOTE_DECLINED: XCircle,
};

export function UniformStatusCard({ req }: { req: UniformRequestDto }) {
  const { t } = useLanguage();
  const Icon = ICON[req.status];
  const titleKey = `uniform.status.${req.status.toLowerCase()}.title`;
  const bodyKey = `uniform.status.${req.status.toLowerCase()}.body`;

  return (
    <div className="rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-5">
      <div className="flex items-center gap-3 mb-2">
        <Icon className="w-5 h-5 text-yellow-500" />
        <h3 className="font-black uppercase italic tracking-tighter">{t(titleKey)}</h3>
      </div>
      <p className="text-sm text-zinc-300">{t(bodyKey)}</p>
      {req.status === 'QUOTED' && req.quoteAmountCents !== null && (
        <div className="mt-4 flex items-center justify-between">
          <span className="text-2xl font-bold">
            ${(req.quoteAmountCents / 100).toFixed(2)} {req.quoteCurrency}
          </span>
        </div>
      )}
    </div>
  );
}
