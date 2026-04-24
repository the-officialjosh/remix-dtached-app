import { useLanguage } from '../../../../lib/LanguageContext';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../../lib/api/uniform';
import { ColorPicker } from '../ColorPicker';
import { LogoUploader } from '../LogoUploader';

interface Step2Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
  teamLogoUrl: string | null;
  reload: () => void;
}

export function Step2Branding({ draft, patch, teamLogoUrl, reload }: Step2Props) {
  const { t } = useLanguage();
  const existingLogo = draft.files?.find((f) => f.kind === 'LOGO');

  return (
    <div className="space-y-6">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl">{t('uniform.step2.title')}</h2>

      <div>
        <p className="text-sm text-zinc-300 mb-2">{t('uniform.step2.primary')} *</p>
        <ColorPicker
          value={draft.primaryColor}
          onChange={(code) => patch({ primaryColor: code })}
          ariaLabel={t('uniform.step2.primary')}
        />
      </div>

      <div>
        <p className="text-sm text-zinc-300 mb-2">{t('uniform.step2.secondary')} *</p>
        <ColorPicker
          value={draft.secondaryColor}
          onChange={(code) => patch({ secondaryColor: code })}
          ariaLabel={t('uniform.step2.secondary')}
        />
      </div>

      <div>
        {teamLogoUrl && !existingLogo && (
          <div className="mb-2 p-3 rounded-lg bg-zinc-900/40 border border-zinc-800/50 flex items-center gap-3">
            <img src={teamLogoUrl} alt="Team logo" className="w-10 h-10 object-contain" />
            <span className="text-sm">{t('uniform.step2.logo.use_team')}</span>
          </div>
        )}
        <LogoUploader
          requestId={draft.id}
          existingFile={existingLogo}
          kind="LOGO"
          onUploaded={reload}
          onRemoved={reload}
        />
      </div>
    </div>
  );
}
