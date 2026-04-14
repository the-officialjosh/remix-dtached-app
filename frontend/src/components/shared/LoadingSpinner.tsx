const SIZE_MAP = {
  xs: 'w-4 h-4 border-2',
  sm: 'w-5 h-5 border-2',
  md: 'w-6 h-6 border-2',
  lg: 'w-8 h-8 border-2',
  xl: 'w-10 h-10 border-4',
  '2xl': 'w-12 h-12 border-4',
} as const;

type SpinnerSize = keyof typeof SIZE_MAP;

interface LoadingSpinnerProps {
  size?: SpinnerSize;
  className?: string;
}

export function LoadingSpinner({ size = 'md', className = '' }: LoadingSpinnerProps) {
  return (
    <div
      className={`${SIZE_MAP[size]} border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin ${className}`}
    />
  );
}
