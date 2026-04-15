import { cn } from '../../lib/utils';

interface SectionHeaderProps {
  /** Small uppercase eyebrow label rendered above the title. */
  label: string;
  /** Main heading text. */
  title: string;
  /** Optional supporting paragraph rendered below the title. */
  description?: string;
  /** Horizontal alignment of the header block. Defaults to 'center'. */
  align?: 'left' | 'center';
  /** Optional class names appended to the outer wrapper. */
  className?: string;
}

/**
 * Landing-page section header — eyebrow label + bold athletic title +
 * optional description. Used to introduce content sections on the
 * marketing surface (e.g. "What to Expect", "How It Works").
 */
export default function SectionHeader({
  label,
  title,
  description,
  align = 'center',
  className,
}: SectionHeaderProps) {
  const isCenter = align === 'center';
  return (
    <div
      className={cn(
        isCenter ? 'text-center mx-auto max-w-2xl' : 'text-left',
        className,
      )}
    >
      <p className="font-heading font-bold text-yellow-500 uppercase tracking-[0.3em] text-[10px] mb-3">
        {label}
      </p>
      <h2 className="font-heading text-4xl md:text-5xl font-black text-content-heading tracking-tighter italic uppercase">
        {title}
      </h2>
      {description && (
        <p className="font-body text-content-muted mt-3 text-sm md:text-base">
          {description}
        </p>
      )}
    </div>
  );
}
