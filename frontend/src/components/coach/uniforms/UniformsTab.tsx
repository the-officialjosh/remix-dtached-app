import { useState } from 'react';
import { Shirt } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto } from '../../../lib/api/uniform';
import { UniformWizard } from './UniformWizard';
import { UniformStatusCard } from './UniformStatusCard';

interface Props {
  teamId: number;
  teamLogoUrl: string | null;
  isHeadCoach: boolean;
}

export function UniformsTab({ teamId, teamLogoUrl, isHeadCoach }: Props) {
  const { t } = useLanguage();
  const [req, setReq] = useState<UniformRequestDto | null>(null);
  const [opening, setOpening] = useState(false);

  const openWizard = async () => {
    setOpening(true);
    try {
      const draft = await api.uniforms.getOrCreateDraft(teamId);
      setReq(draft);
    } finally {
      setOpening(false);
    }
  };

  if (!req) {
    return (
      <div className="p-6 text-center">
        <Shirt className="w-12 h-12 text-zinc-500 mx-auto mb-3" />
        <h3 className="font-black uppercase italic tracking-tighter text-xl">
          {t('uniform.hub.empty.title')}
        </h3>
        {isHeadCoach ? (
          <button
            type="button"
            onClick={openWizard}
            disabled={opening}
            className="mt-4 px-4 py-2 rounded-md bg-yellow-500 text-on-accent font-bold disabled:opacity-60"
          >
            {t('uniform.hub.empty.cta')}
          </button>
        ) : (
          <p className="mt-3 text-sm text-zinc-400">{t('uniform.hub.empty.assistant')}</p>
        )}
      </div>
    );
  }

  if (req.status === 'DRAFT') {
    return (
      <UniformWizard
        initialDraft={req}
        teamLogoUrl={teamLogoUrl}
        onSubmitted={(saved) => setReq(saved)}
      />
    );
  }

  return (
    <div className="p-4">
      <UniformStatusCard req={req} />
    </div>
  );
}
