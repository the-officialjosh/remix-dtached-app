import { useState, useMemo } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';
import {
  HelpCircle, Search, ChevronDown, Users, Shield, Trophy,
  UserPlus, CreditCard, Calendar, Settings, KeyRound, Mail,
  ClipboardList, ArrowRight,
  type LucideIcon
} from 'lucide-react';

// ─── Types ───

interface FAQItem {
  q: string;
  a: string;
}

interface FAQCategory {
  key: string;
  icon: LucideIcon;
  label: string;
  items: FAQItem[];
}

interface GettingStartedCard {
  icon: LucideIcon;
  title: string;
  description: string;
  steps: string[];
  accent: string;
}

// ─── Content ───

const gettingStarted: Record<string, GettingStartedCard[]> = {
  en: [
    {
      icon: Users,
      title: 'For Players',
      description: 'Get on the field in 3 steps',
      accent: 'cyan',
      steps: [
        'Create an account and choose "Player" as your role',
        'Get an invite code from your coach for the right division',
        'Enter the code on the Join Team page to request to join',
      ],
    },
    {
      icon: Shield,
      title: 'For Coaches',
      description: 'Set up and manage your team',
      accent: 'yellow',
      steps: [
        'Apply as a coach through the Contact page or Coach Application form',
        'Once approved, log in and go to your Coach Dashboard',
        'Manage your roster, divisions, and invite codes from the Divisions tab',
      ],
    },
    {
      icon: Settings,
      title: 'For Admins',
      description: 'Platform management essentials',
      accent: 'purple',
      steps: [
        'Access the Admin Dashboard from the header when logged in as admin',
        'Manage teams, users, events, and coach applications from the sidebar',
        'Use Feature Visibility settings to control what visitors see',
      ],
    },
  ],
  fr: [
    {
      icon: Users,
      title: 'Pour les joueurs',
      description: 'Rejoignez le terrain en 3 étapes',
      accent: 'cyan',
      steps: [
        'Créez un compte et choisissez « Joueur » comme rôle',
        'Obtenez un code d\'invitation de votre entraîneur pour la bonne division',
        'Entrez le code sur la page Rejoindre une équipe pour demander à rejoindre',
      ],
    },
    {
      icon: Shield,
      title: 'Pour les entraîneurs',
      description: 'Configurez et gérez votre équipe',
      accent: 'yellow',
      steps: [
        'Postulez en tant qu\'entraîneur via la page Contact ou le formulaire de candidature',
        'Une fois approuvé, connectez-vous et accédez à votre tableau de bord',
        'Gérez votre effectif, divisions et codes d\'invitation depuis l\'onglet Divisions',
      ],
    },
    {
      icon: Settings,
      title: 'Pour les administrateurs',
      description: 'Gestion essentielle de la plateforme',
      accent: 'purple',
      steps: [
        'Accédez au tableau de bord admin depuis l\'en-tête lorsque connecté en tant qu\'admin',
        'Gérez les équipes, utilisateurs, événements et candidatures depuis la barre latérale',
        'Utilisez les paramètres de visibilité pour contrôler ce que les visiteurs voient',
      ],
    },
  ],
};

const faqData: Record<string, FAQCategory[]> = {
  en: [
    {
      key: 'account',
      icon: KeyRound,
      label: 'Account & Security',
      items: [
        { q: 'How do I create an account?', a: 'Click "Sign Up" in the header, fill in your details, and choose your role (Player or Coach). You\'ll receive a confirmation email to verify your address.' },
        { q: 'I forgot my password. How do I reset it?', a: 'Go to the Login page and click "Forgot Password". Enter your email and we\'ll send you a secure reset link valid for 1 hour.' },
        { q: 'What is Two-Factor Authentication (2FA)?', a: '2FA adds an extra layer of security. After enabling it in Settings → Security, you\'ll need to enter a 6-digit code from your authenticator app each time you log in.' },
        { q: 'Can I change my email address?', a: 'Currently, email changes require contacting support at info@dtachedsports.com. We\'ll verify your identity before making the change.' },
        { q: 'What are Passkeys?', a: 'Passkeys let you sign in using your device\'s biometrics (fingerprint or face) instead of a password. Set them up in Settings → Security.' },
      ],
    },
    {
      key: 'players',
      icon: UserPlus,
      label: 'Players & Teams',
      items: [
        { q: 'How do I join a team?', a: 'Your coach will give you a division-specific invite code. Go to the Join Team page (or use the link your coach shares) and enter the code. Your request will be sent to the coach for approval.' },
        { q: 'What are divisions?', a: 'Divisions (Elite, 18U, 16U, 14U) are age/skill categories within a team. Each division has its own invite code. You can join multiple divisions if applicable.' },
        { q: 'How do I update my player profile?', a: 'Go to your Dashboard and click on your profile section. You can update your photo, position, jersey number, height, weight, and other details.' },
        { q: 'Can I be on multiple teams?', a: 'Currently, players are assigned to one team. If you need to transfer, your coach or an admin can initiate a transfer request.' },
        { q: 'How do free agent listings work?', a: 'If you register without a team invite code, you\'re listed as a free agent. Coaches can browse free agents and send you match requests.' },
      ],
    },
    {
      key: 'coaches',
      icon: ClipboardList,
      label: 'Coach & Team Management',
      items: [
        { q: 'How do I apply to become a coach?', a: 'Submit a coach application through the Contact page or the dedicated Coach Application form when logged in. An admin will review and approve your application.' },
        { q: 'How do invite codes work now?', a: 'Invite codes are managed per division, not per team. Go to your Coach Dashboard → Divisions tab to view, copy, or regenerate invite codes for each division.' },
        { q: 'How do I add staff to my team?', a: 'Share your Team Tag (found in your dashboard) with assistant coaches. They can use it to join your team staff. You can then assign them roles.' },
        { q: 'Can I lock my roster?', a: 'Yes. From your Coach Dashboard, you can lock the roster to prevent new join requests. Unlock it anytime to accept new players.' },
        { q: 'How do I manage player payments?', a: 'The Payments tab in your Coach Dashboard shows outstanding balances per player. Players pay through Stripe when registering for events.' },
      ],
    },
    {
      key: 'events',
      icon: Calendar,
      label: 'Events & Registration',
      items: [
        { q: 'How do I register for an event?', a: 'Go to the Events page, select an event, choose your divisions, and complete the payment through Stripe. You\'ll receive a confirmation email.' },
        { q: 'Can I register for multiple divisions?', a: 'Yes! During registration, you can select one or more divisions. Each additional division adds to the registration fee.' },
        { q: 'How do I cancel a registration?', a: 'Contact info@dtachedsports.com with your registration details. Refund policies vary by event — check the event description for details.' },
        { q: 'What payment methods are accepted?', a: 'We accept all major credit and debit cards through Stripe (Visa, Mastercard, Amex). All payments are processed securely.' },
      ],
    },
    {
      key: 'payments',
      icon: CreditCard,
      label: 'Payments & Billing',
      items: [
        { q: 'How does payment work?', a: 'Payments are processed securely through Stripe when you register for events. We never store your full card number.' },
        { q: 'I have an outstanding balance. What do I do?', a: 'Outstanding balances appear in your dashboard. Click the alert banner to go to the Payments section and complete your payment.' },
        { q: 'Can I get a refund?', a: 'Refund policies depend on the specific event. Contact info@dtachedsports.com with your event name and registration details to request a refund.' },
        { q: 'Is my payment information secure?', a: 'Absolutely. All payments go through Stripe, a PCI-DSS Level 1 certified payment processor. We never see or store your card details.' },
      ],
    },
  ],
  fr: [
    {
      key: 'account',
      icon: KeyRound,
      label: 'Compte et sécurité',
      items: [
        { q: 'Comment créer un compte ?', a: 'Cliquez sur « S\'inscrire » dans l\'en-tête, remplissez vos informations et choisissez votre rôle (Joueur ou Entraîneur). Vous recevrez un courriel de confirmation.' },
        { q: 'J\'ai oublié mon mot de passe. Comment le réinitialiser ?', a: 'Allez sur la page de connexion et cliquez sur « Mot de passe oublié ». Entrez votre courriel et nous vous enverrons un lien de réinitialisation sécurisé valable 1 heure.' },
        { q: 'Qu\'est-ce que l\'authentification à deux facteurs (2FA) ?', a: 'La 2FA ajoute une couche de sécurité supplémentaire. Après l\'avoir activée dans Paramètres → Sécurité, vous devrez entrer un code à 6 chiffres de votre application d\'authentification à chaque connexion.' },
        { q: 'Puis-je changer mon adresse courriel ?', a: 'Actuellement, les changements de courriel nécessitent de contacter le support à info@dtachedsports.com. Nous vérifierons votre identité avant d\'effectuer le changement.' },
        { q: 'Que sont les clés d\'accès (Passkeys) ?', a: 'Les clés d\'accès vous permettent de vous connecter en utilisant la biométrie de votre appareil (empreinte digitale ou visage) au lieu d\'un mot de passe. Configurez-les dans Paramètres → Sécurité.' },
      ],
    },
    {
      key: 'players',
      icon: UserPlus,
      label: 'Joueurs et équipes',
      items: [
        { q: 'Comment rejoindre une équipe ?', a: 'Votre entraîneur vous donnera un code d\'invitation spécifique à la division. Allez sur la page Rejoindre une équipe et entrez le code. Votre demande sera envoyée à l\'entraîneur pour approbation.' },
        { q: 'Que sont les divisions ?', a: 'Les divisions (Élite, 18U, 16U, 14U) sont des catégories d\'âge/compétence au sein d\'une équipe. Chaque division a son propre code d\'invitation. Vous pouvez rejoindre plusieurs divisions.' },
        { q: 'Comment mettre à jour mon profil de joueur ?', a: 'Allez sur votre tableau de bord et cliquez sur votre section profil. Vous pouvez mettre à jour votre photo, position, numéro de maillot, taille, poids et autres détails.' },
        { q: 'Puis-je être dans plusieurs équipes ?', a: 'Actuellement, les joueurs sont assignés à une équipe. Si vous devez transférer, votre entraîneur ou un admin peut initier une demande de transfert.' },
        { q: 'Comment fonctionnent les agents libres ?', a: 'Si vous vous inscrivez sans code d\'invitation, vous êtes listé comme agent libre. Les entraîneurs peuvent parcourir les agents libres et vous envoyer des demandes.' },
      ],
    },
    {
      key: 'coaches',
      icon: ClipboardList,
      label: 'Gestion d\'équipe',
      items: [
        { q: 'Comment devenir entraîneur ?', a: 'Soumettez une candidature via la page Contact ou le formulaire dédié lorsque connecté. Un administrateur examinera et approuvera votre candidature.' },
        { q: 'Comment fonctionnent les codes d\'invitation maintenant ?', a: 'Les codes d\'invitation sont gérés par division, pas par équipe. Allez dans votre tableau de bord → onglet Divisions pour voir, copier ou régénérer les codes pour chaque division.' },
        { q: 'Comment ajouter du personnel à mon équipe ?', a: 'Partagez votre Tag d\'équipe (trouvé dans votre tableau de bord) avec les entraîneurs adjoints. Ils peuvent l\'utiliser pour rejoindre votre personnel.' },
        { q: 'Puis-je verrouiller mon effectif ?', a: 'Oui. Depuis votre tableau de bord, vous pouvez verrouiller l\'effectif pour empêcher de nouvelles demandes. Déverrouillez-le à tout moment pour accepter de nouveaux joueurs.' },
        { q: 'Comment gérer les paiements des joueurs ?', a: 'L\'onglet Paiements montre les soldes impayés par joueur. Les joueurs paient via Stripe lors de l\'inscription aux événements.' },
      ],
    },
    {
      key: 'events',
      icon: Calendar,
      label: 'Événements et inscription',
      items: [
        { q: 'Comment m\'inscrire à un événement ?', a: 'Allez sur la page Événements, sélectionnez un événement, choisissez vos divisions et complétez le paiement via Stripe. Vous recevrez un courriel de confirmation.' },
        { q: 'Puis-je m\'inscrire à plusieurs divisions ?', a: 'Oui ! Lors de l\'inscription, vous pouvez sélectionner une ou plusieurs divisions. Chaque division supplémentaire ajoute au frais d\'inscription.' },
        { q: 'Comment annuler une inscription ?', a: 'Contactez info@dtachedsports.com avec vos détails d\'inscription. Les politiques de remboursement varient selon l\'événement.' },
        { q: 'Quels modes de paiement sont acceptés ?', a: 'Nous acceptons toutes les cartes de crédit et débit majeures via Stripe (Visa, Mastercard, Amex). Tous les paiements sont traités de manière sécurisée.' },
      ],
    },
    {
      key: 'payments',
      icon: CreditCard,
      label: 'Paiements et facturation',
      items: [
        { q: 'Comment fonctionne le paiement ?', a: 'Les paiements sont traités de manière sécurisée via Stripe lors de l\'inscription aux événements. Nous ne stockons jamais votre numéro de carte complet.' },
        { q: 'J\'ai un solde impayé. Que faire ?', a: 'Les soldes impayés apparaissent dans votre tableau de bord. Cliquez sur la bannière d\'alerte pour aller à la section Paiements et compléter votre paiement.' },
        { q: 'Puis-je obtenir un remboursement ?', a: 'Les politiques de remboursement dépendent de l\'événement. Contactez info@dtachedsports.com avec le nom de l\'événement et vos détails d\'inscription.' },
        { q: 'Mes informations de paiement sont-elles sécurisées ?', a: 'Absolument. Tous les paiements passent par Stripe, un processeur certifié PCI-DSS Niveau 1. Nous ne voyons ni ne stockons jamais vos détails de carte.' },
      ],
    },
  ],
};

// ─── Component ───

export default function HelpPage() {
  const { language } = useLanguage();
  const lang = language === 'fr' ? 'fr' : 'en';

  const [search, setSearch] = useState('');
  const [openItems, setOpenItems] = useState<Record<string, boolean>>({});

  const categories = faqData[lang];
  const startCards = gettingStarted[lang];

  // Filter FAQ by search
  const filteredCategories = useMemo(() => {
    if (!search.trim()) return categories;
    const q = search.toLowerCase();
    return categories
      .map(cat => ({
        ...cat,
        items: cat.items.filter(
          item => item.q.toLowerCase().includes(q) || item.a.toLowerCase().includes(q)
        ),
      }))
      .filter(cat => cat.items.length > 0);
  }, [categories, search]);

  const toggleItem = (key: string) => {
    setOpenItems(prev => ({ ...prev, [key]: !prev[key] }));
  };

  const accentMap: Record<string, string> = {
    cyan: 'border-cyan-500/20 bg-cyan-500/5',
    yellow: 'border-yellow-500/20 bg-yellow-500/5',
    purple: 'border-purple-500/20 bg-purple-500/5',
  };
  const iconAccentMap: Record<string, string> = {
    cyan: 'bg-cyan-500/10 text-cyan-400',
    yellow: 'bg-yellow-500/10 text-yellow-500',
    purple: 'bg-purple-500/10 text-purple-400',
  };

  return (
    <div className="max-w-4xl mx-auto px-4 py-16 space-y-14">

      {/* ── Hero ── */}
      <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="text-center space-y-4">
        <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-4">
          <HelpCircle className="w-8 h-8 text-yellow-500" />
        </div>
        <h1 className="text-4xl md:text-5xl font-black text-white uppercase tracking-tighter italic">
          {lang === 'fr' ? 'Centre d\'aide' : 'Help Center'}
        </h1>
        <p className="text-zinc-500 text-lg max-w-2xl mx-auto">
          {lang === 'fr'
            ? 'Trouvez des réponses rapides à vos questions sur Dtached.'
            : 'Find quick answers to your questions about Dtached.'}
        </p>

        {/* Search */}
        <div className="relative max-w-md mx-auto mt-6">
          <Search className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          <input
            type="text"
            value={search}
            onChange={e => setSearch(e.target.value)}
            placeholder={lang === 'fr' ? 'Rechercher dans l\'aide...' : 'Search help articles...'}
            className="w-full pl-11 pr-4 py-3 bg-zinc-900/50 border border-zinc-800/50 rounded-xl text-sm text-white placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50 transition-colors"
          />
        </div>
      </motion.div>

      {/* ── Getting Started ── */}
      {!search.trim() && (
        <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.1 }}>
          <h2 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.2em] mb-5">
            {lang === 'fr' ? 'Commencer' : 'Getting Started'}
          </h2>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {startCards.map((card, idx) => (
              <motion.div
                key={idx}
                initial={{ opacity: 0, y: 15 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.1 + idx * 0.05 }}
                className={`rounded-2xl border p-5 space-y-3 ${accentMap[card.accent]}`}
              >
                <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${iconAccentMap[card.accent]}`}>
                  <card.icon className="w-5 h-5" />
                </div>
                <div>
                  <h3 className="text-sm font-black text-white uppercase tracking-tight">{card.title}</h3>
                  <p className="text-[11px] text-zinc-500 mt-0.5">{card.description}</p>
                </div>
                <ol className="space-y-2">
                  {card.steps.map((step, i) => (
                    <li key={i} className="flex gap-2.5 text-xs text-zinc-400 leading-relaxed">
                      <span className="w-5 h-5 rounded-full bg-zinc-800 text-zinc-500 text-[10px] font-black flex items-center justify-center shrink-0 mt-0.5">
                        {i + 1}
                      </span>
                      {step}
                    </li>
                  ))}
                </ol>
              </motion.div>
            ))}
          </div>
        </motion.div>
      )}

      {/* ── FAQ ── */}
      <div className="space-y-6">
        <h2 className="text-[10px] font-black text-zinc-400 uppercase tracking-[0.2em]">
          {lang === 'fr' ? 'Questions fréquentes' : 'Frequently Asked Questions'}
        </h2>

        {filteredCategories.length === 0 && (
          <div className="text-center py-12">
            <p className="text-zinc-500 text-sm">
              {lang === 'fr' ? 'Aucun résultat trouvé.' : 'No results found.'}
            </p>
          </div>
        )}

        {filteredCategories.map((cat, catIdx) => (
          <motion.div
            key={cat.key}
            initial={{ opacity: 0, y: 15 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.05 * catIdx }}
            className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl overflow-hidden"
          >
            {/* Category Header */}
            <div className="flex items-center gap-3 px-5 py-4 border-b border-zinc-800/30">
              <div className="w-8 h-8 rounded-lg bg-yellow-500/10 flex items-center justify-center">
                <cat.icon className="w-4 h-4 text-yellow-500" />
              </div>
              <h3 className="text-sm font-black text-white uppercase tracking-tight">{cat.label}</h3>
              <span className="ml-auto text-[10px] font-bold text-zinc-600 uppercase">
                {cat.items.length} {cat.items.length === 1 ? (lang === 'fr' ? 'question' : 'question') : (lang === 'fr' ? 'questions' : 'questions')}
              </span>
            </div>

            {/* Items */}
            <div className="divide-y divide-zinc-800/30">
              {cat.items.map((item, i) => {
                const itemKey = `${cat.key}-${i}`;
                const isOpen = openItems[itemKey] ?? false;
                return (
                  <div key={i}>
                    <button
                      onClick={() => toggleItem(itemKey)}
                      className="w-full flex items-center gap-3 px-5 py-4 text-left hover:bg-zinc-800/20 transition-colors cursor-pointer"
                    >
                      <span className="text-sm text-zinc-300 font-medium flex-1">{item.q}</span>
                      <ChevronDown className={`w-4 h-4 text-zinc-500 transition-transform duration-200 shrink-0 ${isOpen ? 'rotate-180' : ''}`} />
                    </button>
                    <AnimatePresence>
                      {isOpen && (
                        <motion.div
                          initial={{ height: 0, opacity: 0 }}
                          animate={{ height: 'auto', opacity: 1 }}
                          exit={{ height: 0, opacity: 0 }}
                          transition={{ duration: 0.2 }}
                          className="overflow-hidden"
                        >
                          <p className="px-5 pb-4 text-sm text-zinc-500 leading-relaxed">{item.a}</p>
                        </motion.div>
                      )}
                    </AnimatePresence>
                  </div>
                );
              })}
            </div>
          </motion.div>
        ))}
      </div>

      {/* ── Still Need Help? ── */}
      {!search.trim() && (
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.3 }}
          className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-8 text-center space-y-4"
        >
          <div className="inline-flex items-center justify-center w-12 h-12 rounded-xl bg-yellow-500/10">
            <Mail className="w-6 h-6 text-yellow-500" />
          </div>
          <h3 className="text-xl font-black text-white uppercase tracking-tight italic">
            {lang === 'fr' ? 'Besoin d\'aide supplémentaire ?' : 'Still Need Help?'}
          </h3>
          <p className="text-zinc-500 text-sm max-w-md mx-auto">
            {lang === 'fr'
              ? 'Notre équipe est là pour vous aider. Contactez-nous et nous vous répondrons dans les plus brefs délais.'
              : 'Our team is here to help. Reach out and we\'ll get back to you as soon as possible.'}
          </p>
          <a
            href="/contact"
            className="inline-flex items-center gap-2 px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-colors"
          >
            {lang === 'fr' ? 'Nous contacter' : 'Contact Us'}
            <ArrowRight className="w-4 h-4" />
          </a>
        </motion.div>
      )}
    </div>
  );
}
