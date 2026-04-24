import { useRef, useState } from 'react';
import { Upload, X, Check } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';

interface LogoUploaderProps {
  requestId: number;
  existingFile?: { id: number; originalFilename: string; downloadUrl: string };
  kind: 'LOGO' | 'DESIGN_REFERENCE';
  onUploaded: (file: { id: number; originalFilename: string; downloadUrl: string }) => void;
  onRemoved?: (fileId: number) => void;
  maxMb?: number;
}

const ACCEPT = '.pdf,.svg,.ai,.psd,.jpg,.jpeg,.png,.webp,.gif';

export function LogoUploader({
  requestId,
  existingFile,
  kind,
  onUploaded,
  onRemoved,
  maxMb = 50,
}: LogoUploaderProps) {
  const { t } = useLanguage();
  const inputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleFile = async (file: File) => {
    if (file.size > maxMb * 1024 * 1024) {
      setError(t('uniform.step2.logo.hint'));
      return;
    }
    setError(null);
    setUploading(true);
    try {
      const res = await api.uniforms.uploadFile(requestId, file, kind);
      onUploaded({ id: res.id, originalFilename: file.name, downloadUrl: res.downloadUrl });
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setUploading(false);
    }
  };

  if (existingFile) {
    return (
      <div className="flex items-center justify-between rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-3">
        <div className="flex items-center gap-2 text-sm">
          <Check className="w-4 h-4 text-green-400" />
          <span className="truncate">{existingFile.originalFilename}</span>
        </div>
        {onRemoved && (
          <button
            type="button"
            onClick={() => onRemoved(existingFile.id)}
            className="text-zinc-400 hover:text-red-400"
            aria-label="Remove"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>
    );
  }

  return (
    <div>
      <button
        type="button"
        onClick={() => inputRef.current?.click()}
        disabled={uploading}
        className="w-full flex items-center justify-center gap-2 rounded-lg border-2 border-dashed border-zinc-700 py-8 hover:border-yellow-500 transition"
      >
        <Upload className="w-5 h-5" />
        <span>{uploading ? t('uniform.wizard.saving') : t('uniform.step2.logo.upload')}</span>
      </button>
      <input
        ref={inputRef}
        type="file"
        accept={ACCEPT}
        className="hidden"
        onChange={(e) => e.target.files?.[0] && handleFile(e.target.files[0])}
      />
      <p className="mt-2 text-xs text-zinc-500">{t('uniform.step2.logo.hint')}</p>
      {error && <p className="mt-2 text-xs text-red-400">{error}</p>}
    </div>
  );
}
