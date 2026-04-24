/**
 * Shared payment translations used across coach and admin surfaces (issue #825).
 *
 * TODO: French translations below are copies of the English text — they need
 * proper French localisation by a native speaker before the next release.
 * Issue #825 defers full FR copy to the i18n pass.
 */
export const paymentsTranslations: Record<string, { fr: string; en: string }> = {

  // ─── Payment status labels (shared across coach + admin) ─────────────────
  // These complement the existing payment.status.* keys in coach.ts — those
  // remain for backward compat; these new keys use the `payments.` namespace.
  'payments.status.pending':           { fr: 'En Attente',             en: 'Pending' },
  'payments.status.succeeded':         { fr: 'Réussi',                  en: 'Succeeded' },
  'payments.status.completed':         { fr: 'Complété',                en: 'Completed' },
  'payments.status.failed':            { fr: 'Échoué',                  en: 'Failed' },
  'payments.status.refunded':          { fr: 'Remboursé',               en: 'Refunded' },
  'payments.status.partially_refunded':{ fr: 'Partiellement Remboursé', en: 'Partially Refunded' },
  'payments.status.disputed':          { fr: 'Contesté',                en: 'Disputed' },
  'payments.status.unknown':           { fr: 'Inconnu',                 en: 'Unknown' },
  // Registration-layer statuses (RegistrationPaymentStatus enum: UNPAID | PAID | REFUNDED)
  // Used in the coach event-registration list (issue #846).
  // TODO: French needs a native-speaker review.
  'payments.status.paid':              { fr: 'Payé',                    en: 'Paid' },
  'payments.status.unpaid':            { fr: 'Non Payé',                en: 'Unpaid' },
  // Note: payment.status.* keys (singular) also exist in coach.ts for backward compatibility.

  // ─── Dashboard headings ───────────────────────────────────────────────────
  'payments.dashboard.title':     { fr: 'Tableau de Bord Paiements', en: 'Payments Dashboard' },
  'payments.dashboard.subtitle':  { fr: 'Transactions pour vos événements', en: 'Transactions for your events' },

  // ─── Totals card ──────────────────────────────────────────────────────────
  'payments.totals.revenue':      { fr: 'Revenus Totaux',   en: 'Total Revenue' },
  'payments.totals.pending':      { fr: 'En Attente',       en: 'Pending' },
  'payments.totals.failed':       { fr: 'Échoués',          en: 'Failed' },
  'payments.totals.refunded':     { fr: 'Remboursés',       en: 'Refunded' },
  'payments.totals.completed':    { fr: 'Complétés',        en: 'Completed' },
  'payments.totals.total':        { fr: 'Total',            en: 'Total' },

  // ─── Transaction table headers ────────────────────────────────────────────
  'payments.table.headers.date':    { fr: 'Date',       en: 'Date' },
  'payments.table.headers.team':    { fr: 'Équipe',     en: 'Team' },
  'payments.table.headers.player':  { fr: 'Joueur',     en: 'Player' },
  'payments.table.headers.event':   { fr: 'Événement',  en: 'Event' },
  'payments.table.headers.type':    { fr: 'Type',       en: 'Type' },
  'payments.table.headers.amount':  { fr: 'Montant',    en: 'Amount' },
  'payments.table.headers.status':  { fr: 'Statut',     en: 'Status' },

  // ─── Refund banner ────────────────────────────────────────────────────────
  'payments.refund.bannerLabel':    { fr: 'Motif du remboursement', en: 'Refund reason' },
  'payments.refund.refundedOn':     { fr: 'Remboursé le',          en: 'Refunded on' },

  // ─── Empty / error states ─────────────────────────────────────────────────
  'payments.empty':        { fr: 'Aucun paiement à afficher.', en: 'No payments to display.' },
  'payments.load_error':   { fr: 'Impossible de charger les paiements.', en: 'Failed to load payments.' },

  // ─── Filter labels ────────────────────────────────────────────────────────
  'payments.filter.all':       { fr: 'Tous',          en: 'All' },
  'payments.filter.completed': { fr: 'Complétés',     en: 'Completed' },
  'payments.filter.pending':   { fr: 'En Attente',    en: 'Pending' },
  'payments.filter.refunded':  { fr: 'Remboursés',    en: 'Refunded' },
};
