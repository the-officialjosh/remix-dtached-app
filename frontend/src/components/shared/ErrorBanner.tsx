import { AlertTriangle } from 'lucide-react';

interface ErrorBannerProps {
  message: string;
  className?: string;
}

export function ErrorBanner({ message, className = '' }: ErrorBannerProps) {
  return (
    <div className={`flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-xs text-red-400 ${className}`}>
      <AlertTriangle className="w-4 h-4 shrink-0" />
      <p>{message}</p>
    </div>
  );
}
