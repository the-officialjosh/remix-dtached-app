export const uniformTranslations: Record<string, { fr: string; en: string }> = {
  // --- Tab / Nav ---
  'uniform.tab.label': { fr: 'Uniformes', en: 'Uniforms' },
  'uniform.hub.heading': { fr: 'Demandes d\u2019uniformes', en: 'Uniform Requests' },
  'uniform.hub.empty.title': { fr: 'Pas encore de demande', en: 'No request yet' },
  'uniform.hub.empty.cta': { fr: 'Commencer une demande', en: 'Start a request' },
  'uniform.hub.empty.assistant': { fr: 'Seul l\u2019entra\u00eeneur principal peut cr\u00e9er une demande.', en: 'Only the head coach can create a request.' },

  // --- Wizard chrome ---
  'uniform.wizard.step_of': { fr: '\u00c9tape {current} sur {total}', en: 'Step {current} of {total}' },
  'uniform.wizard.next': { fr: 'Suivant', en: 'Next' },
  'uniform.wizard.back': { fr: 'Retour', en: 'Back' },
  'uniform.wizard.submit': { fr: 'Soumettre la demande', en: 'Submit request' },
  'uniform.wizard.saving': { fr: 'Sauvegarde\u2026', en: 'Saving\u2026' },
  'uniform.wizard.saved': { fr: 'Brouillon enregistr\u00e9', en: 'Draft saved' },

  // --- Step 1 ---
  'uniform.step1.title': { fr: 'Coordonn\u00e9es et livraison', en: 'Contact & shipping' },
  'uniform.step1.shipping.street': { fr: 'Adresse', en: 'Street address' },
  'uniform.step1.shipping.apt': { fr: 'Appartement', en: 'Apt / Unit' },
  'uniform.step1.shipping.city': { fr: 'Ville', en: 'City' },
  'uniform.step1.shipping.province': { fr: 'Province', en: 'Province' },
  'uniform.step1.shipping.postal': { fr: 'Code postal', en: 'Postal code' },
  'uniform.step1.first_event': { fr: 'Date du premier \u00e9v\u00e9nement', en: 'First event date' },

  // --- Step 2 ---
  'uniform.step2.title': { fr: 'Identit\u00e9 visuelle', en: 'Team branding' },
  'uniform.step2.primary': { fr: 'Couleur principale', en: 'Primary color' },
  'uniform.step2.secondary': { fr: 'Couleur secondaire', en: 'Secondary color' },
  'uniform.step2.logo.use_team': { fr: 'Utiliser le logo de l\u2019\u00e9quipe', en: 'Use team logo' },
  'uniform.step2.logo.upload': { fr: 'T\u00e9l\u00e9verser un nouveau logo', en: 'Upload a new logo' },
  'uniform.step2.logo.hint': { fr: 'PDF, SVG, AI, PSD, JPG, PNG \u2014 50 Mo max', en: 'PDF, SVG, AI, PSD, JPG, PNG \u2014 50 MB max' },

  // --- Step 3 ---
  'uniform.step3.title': { fr: 'Design', en: 'Design' },
  'uniform.step3.path.standard': { fr: 'Mod\u00e8le standard', en: 'Standard template' },
  'uniform.step3.path.standard.hint': { fr: '4 \u00e0 6 semaines ouvrables', en: '4\u20136 business weeks' },
  'uniform.step3.path.custom': { fr: 'Design sur mesure', en: 'Custom design' },
  'uniform.step3.path.custom.hint': { fr: '6 \u00e0 8 semaines ouvrables', en: '6\u20138 business weeks' },
  'uniform.step3.in_hand': { fr: 'Livraison estim\u00e9e : {start} \u2013 {end}', en: 'Estimated in-hand: {start} \u2013 {end}' },
  'uniform.step3.font': { fr: 'Police', en: 'Font' },
  'uniform.step3.names_on_back': { fr: 'Noms au dos des maillots', en: 'Names on the back of jerseys' },
  'uniform.step3.design_notes': { fr: 'Notes pour l\u2019\u00e9quipe de design', en: 'Design notes' },
  'uniform.step3.inspiration': { fr: 'Images d\u2019inspiration', en: 'Inspiration files' },
  'uniform.step3.warning_event_before': { fr: 'L\u2019\u00e9v\u00e9nement est avant la livraison estim\u00e9e. Contactez-nous.', en: 'Your event is before our estimated delivery. Please contact us.' },

  // --- Step 4 ---
  'uniform.step4.title': { fr: 'Roster', en: 'Roster' },
  'uniform.step4.count': { fr: '{count} joueurs sur cette commande', en: '{count} players on this order' },
  'uniform.step4.col.name': { fr: 'Nom', en: 'Name' },
  'uniform.step4.col.number': { fr: 'Num\u00e9ro', en: 'Number' },
  'uniform.step4.col.jersey_size': { fr: 'Taille maillot', en: 'Jersey size' },
  'uniform.step4.col.shorts_size': { fr: 'Taille short', en: 'Shorts size' },
  'uniform.step4.add_guest': { fr: 'Ajouter un invit\u00e9', en: 'Add guest' },
  'uniform.step4.empty': { fr: 'Au moins un joueur requis', en: 'At least one player is required' },

  // --- Status card ---
  'uniform.status.pending.title': { fr: 'En attente de devis', en: 'Awaiting quote' },
  'uniform.status.pending.body': { fr: 'Votre demande a \u00e9t\u00e9 re\u00e7ue. Notre \u00e9quipe enverra un devis sous 2 jours ouvrables.', en: 'Your request is in. Our team will send a quote within 2 business days.' },
  'uniform.status.quoted.title': { fr: 'Devis pr\u00eat', en: 'Quote ready' },
  'uniform.status.paid.title': { fr: 'Pay\u00e9', en: 'Paid' },
  'uniform.status.in_production.title': { fr: 'En production', en: 'In production' },
  'uniform.status.shipped.title': { fr: 'Exp\u00e9di\u00e9', en: 'Shipped' },
  'uniform.status.delivered.title': { fr: 'Livr\u00e9', en: 'Delivered' },
  'uniform.status.cancelled.title': { fr: 'Annul\u00e9', en: 'Cancelled' },

  // --- Admin ---
  'uniform.admin.hub.heading': { fr: 'Demandes d\u2019uniformes', en: 'Uniform requests' },
  'uniform.admin.filter.all': { fr: 'Toutes', en: 'All' },
  'uniform.admin.filter.pending': { fr: '\u00c0 coter', en: 'Needs quote' },
  'uniform.admin.filter.quoted': { fr: 'Cot\u00e9es', en: 'Quoted' },
  'uniform.admin.filter.paid': { fr: 'Pay\u00e9es', en: 'Paid' },
  'uniform.admin.filter.in_production': { fr: 'En production', en: 'In production' },
  'uniform.admin.filter.shipped': { fr: 'Exp\u00e9di\u00e9es', en: 'Shipped' },
  'uniform.admin.filter.delivered': { fr: 'Livr\u00e9es', en: 'Delivered' },
  'uniform.admin.drawer.tab.overview': { fr: 'Aper\u00e7u', en: 'Overview' },
  'uniform.admin.drawer.tab.roster': { fr: 'Roster', en: 'Roster' },
  'uniform.admin.drawer.tab.files': { fr: 'Fichiers', en: 'Files' },
  'uniform.admin.drawer.tab.status': { fr: 'Historique', en: 'History' },
};
