/**
 * Shared time-ago utility for displaying relative timestamps.
 * Clamps negative diffs to "Just now" to prevent "-238m ago" bugs
 * caused by server/client clock skew.
 */
export function timeAgo(dateStr: string): string {
  if (!dateStr) return '';
  // Server sends LocalDateTime without timezone — treat as UTC
  const normalized = dateStr.endsWith('Z') || dateStr.includes('+') || dateStr.includes('-', 10)
    ? dateStr
    : dateStr + 'Z';
  const diff = Math.max(0, Date.now() - new Date(normalized).getTime());
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  if (days < 30) return `${days}d ago`;
  const months = Math.floor(days / 30);
  if (months < 12) return `${months}mo ago`;
  const years = Math.floor(days / 365);
  return `${years}y ago`;
}
