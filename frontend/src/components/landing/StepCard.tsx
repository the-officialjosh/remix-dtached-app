import { cn } from '../../lib/utils';

interface StepCardProps {
  /** Step number — accepts a number or pre-formatted string (e.g. '01'). */
  number: number | string;
  /** Step title. */
  title: string;
  /** Supporting body copy describing the step. */
  description: string;
  /** Optional class names appended to the outer wrapper. */
  className?: string;
}

/**
 * Landing-page step card — large faded numeral + title + description.
 * Used in a "How It Works" sequence to walk users through onboarding
 * or registration in a few visual beats.
 */
export default function StepCard({
  number,
  title,
  description,
  className,
}: StepCardProps) {
  return (
    <div
      className={cn(
        'relative rounded-2xl border border-edge p-8 text-center space-y-4',
        className,
      )}
    >
      <span className="block font-heading text-5xl font-black italic text-content-heading opacity-20">
        {number}
      </span>
      <h3 className="font-heading text-base font-bold text-content-heading uppercase tracking-wider">
        {title}
      </h3>
      <p className="font-body text-xs text-content-muted leading-relaxed">{description}</p>
    </div>
  );
}
