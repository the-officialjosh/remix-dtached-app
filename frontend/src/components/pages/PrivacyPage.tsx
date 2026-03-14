import { Shield, Lock, Eye, Server, UserCheck, Bell, Trash2, Mail } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';

const sections = {
  en: [
    {
      icon: Eye,
      title: 'Information We Collect',
      content: [
        '**Personal Information:** When you register, we collect your name, email address, date of birth, and optional phone number.',
        '**Profile Data:** Player profiles may include position, jersey number, team affiliation, and uploaded photos.',
        '**Payment Data:** If you register for events, Stripe processes payment securely. We do not store full card numbers.',
        '**Usage Data:** We collect anonymized analytics including pages visited, session duration, and device type to improve our platform.',
      ],
    },
    {
      icon: Lock,
      title: 'How We Use Your Information',
      content: [
        'To create and manage your account and player/coach profiles.',
        'To process event registrations, team assignments, and tournament logistics.',
        'To communicate schedules, game updates, and important announcements.',
        'To improve platform performance, fix bugs, and develop new features.',
        'To send optional marketing communications (you can opt out anytime).',
      ],
    },
    {
      icon: Server,
      title: 'Data Storage & Security',
      content: [
        'Your data is stored on secure servers hosted by Railway and AWS infrastructure in North America.',
        'We use JWT-based authentication with encrypted tokens. Passwords are hashed using bcrypt.',
        'Player photos and team banners are stored via AWS S3 with secure access controls.',
        'We conduct regular security reviews and follow industry best practices.',
      ],
    },
    {
      icon: UserCheck,
      title: 'Data Sharing',
      content: [
        'We **never sell** your personal data to third parties.',
        'Limited data may be shared with tournament organizers (team name, roster info) for event management.',
        'We use Stripe for payment processing — their privacy policy applies to payment data.',
        'We may disclose data if required by law or to protect the safety of our users.',
      ],
    },
    {
      icon: Bell,
      title: 'Cookies & Tracking',
      content: [
        'We use localStorage to persist your session, language preferences, and theme settings.',
        'We do not use third-party tracking cookies or advertising pixels.',
        'Analytics data is anonymized and used solely for platform improvements.',
      ],
    },
    {
      icon: Trash2,
      title: 'Your Rights',
      content: [
        '**Access:** You can request a copy of all personal data we hold about you.',
        '**Correction:** You can update your profile information at any time from your dashboard.',
        '**Deletion:** You can request complete deletion of your account and associated data by contacting us.',
        '**Portability:** You can request your data in a machine-readable format.',
        'Requests can be sent to **privacy@dtachedsports.com** and will be processed within 30 days.',
      ],
    },
    {
      icon: Mail,
      title: 'Contact & Updates',
      content: [
        'For privacy inquiries, email us at **privacy@dtachedsports.com**.',
        'We may update this policy from time to time. Significant changes will be communicated via email or in-app notification.',
        'This policy was last updated on **March 13, 2026**.',
      ],
    },
  ],
  fr: [
    {
      icon: Eye,
      title: 'Informations que nous collectons',
      content: [
        '**Informations personnelles :** Lors de l\'inscription, nous collectons votre nom, adresse courriel, date de naissance et numéro de téléphone optionnel.',
        '**Données de profil :** Les profils de joueurs peuvent inclure la position, le numéro de maillot, l\'affiliation d\'équipe et les photos téléchargées.',
        '**Données de paiement :** Si vous vous inscrivez à des événements, Stripe traite le paiement de manière sécurisée. Nous ne stockons pas les numéros de carte complets.',
        '**Données d\'utilisation :** Nous collectons des analyses anonymisées, y compris les pages visitées, la durée de session et le type d\'appareil pour améliorer notre plateforme.',
      ],
    },
    {
      icon: Lock,
      title: 'Comment nous utilisons vos informations',
      content: [
        'Pour créer et gérer votre compte et vos profils de joueur/entraîneur.',
        'Pour traiter les inscriptions aux événements, les affectations d\'équipe et la logistique des tournois.',
        'Pour communiquer les horaires, les mises à jour de matchs et les annonces importantes.',
        'Pour améliorer la performance de la plateforme, corriger les bogues et développer de nouvelles fonctionnalités.',
        'Pour envoyer des communications marketing optionnelles (vous pouvez vous désinscrire à tout moment).',
      ],
    },
    {
      icon: Server,
      title: 'Stockage et sécurité des données',
      content: [
        'Vos données sont stockées sur des serveurs sécurisés hébergés par Railway et l\'infrastructure AWS en Amérique du Nord.',
        'Nous utilisons l\'authentification basée sur JWT avec des jetons chiffrés. Les mots de passe sont hachés avec bcrypt.',
        'Les photos de joueurs et les bannières d\'équipe sont stockées via AWS S3 avec des contrôles d\'accès sécurisés.',
        'Nous effectuons des révisions de sécurité régulières et suivons les meilleures pratiques de l\'industrie.',
      ],
    },
    {
      icon: UserCheck,
      title: 'Partage des données',
      content: [
        'Nous ne **vendons jamais** vos données personnelles à des tiers.',
        'Des données limitées peuvent être partagées avec les organisateurs de tournois (nom d\'équipe, info de liste) pour la gestion d\'événements.',
        'Nous utilisons Stripe pour le traitement des paiements — leur politique de confidentialité s\'applique aux données de paiement.',
        'Nous pouvons divulguer des données si la loi l\'exige ou pour protéger la sécurité de nos utilisateurs.',
      ],
    },
    {
      icon: Bell,
      title: 'Cookies et suivi',
      content: [
        'Nous utilisons localStorage pour conserver votre session, vos préférences de langue et vos paramètres de thème.',
        'Nous n\'utilisons pas de cookies de suivi tiers ou de pixels publicitaires.',
        'Les données analytiques sont anonymisées et utilisées uniquement pour améliorer la plateforme.',
      ],
    },
    {
      icon: Trash2,
      title: 'Vos droits',
      content: [
        '**Accès :** Vous pouvez demander une copie de toutes les données personnelles que nous détenons à votre sujet.',
        '**Correction :** Vous pouvez mettre à jour vos informations de profil à tout moment depuis votre tableau de bord.',
        '**Suppression :** Vous pouvez demander la suppression complète de votre compte et des données associées en nous contactant.',
        '**Portabilité :** Vous pouvez demander vos données dans un format lisible par machine.',
        'Les demandes peuvent être envoyées à **privacy@dtachedsports.com** et seront traitées dans les 30 jours.',
      ],
    },
    {
      icon: Mail,
      title: 'Contact et mises à jour',
      content: [
        'Pour les questions de confidentialité, envoyez-nous un courriel à **privacy@dtachedsports.com**.',
        'Nous pouvons mettre à jour cette politique de temps en temps. Les changements importants seront communiqués par courriel ou notification dans l\'application.',
        'Cette politique a été mise à jour pour la dernière fois le **13 mars 2026**.',
      ],
    },
  ],
};

export default function PrivacyPage() {
  const { language, t } = useLanguage();
  const lang = language === 'fr' ? 'fr' : 'en';
  const data = sections[lang];

  return (
    <div className="max-w-4xl mx-auto px-6 py-16 space-y-12">
      <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="text-center space-y-4">
        <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-4">
          <Shield className="w-8 h-8 text-yellow-500" />
        </div>
        <h1 className="text-4xl md:text-5xl font-black text-white uppercase tracking-tighter italic">
          {lang === 'fr' ? 'Politique de Confidentialité' : 'Privacy Policy'}
        </h1>
        <p className="text-zinc-500 text-lg max-w-2xl mx-auto">
          {lang === 'fr'
            ? 'Chez Dtached, nous prenons votre vie privée au sérieux. Cette politique explique comment nous collectons, utilisons et protégeons vos informations.'
            : 'At Dtached, we take your privacy seriously. This policy explains how we collect, use, and protect your information.'}
        </p>
      </motion.div>

      <div className="space-y-8">
        {data.map((section, idx) => (
          <motion.div
            key={idx}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: idx * 0.05 }}
            className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-6 md:p-8"
          >
            <div className="flex items-center gap-3 mb-4">
              <div className="w-10 h-10 rounded-xl bg-yellow-500/10 flex items-center justify-center">
                <section.icon className="w-5 h-5 text-yellow-500" />
              </div>
              <h2 className="text-xl font-black text-white uppercase tracking-tight">{section.title}</h2>
            </div>
            <ul className="space-y-3">
              {section.content.map((item, i) => (
                <li key={i} className="flex gap-3 text-zinc-400 text-sm leading-relaxed">
                  <span className="text-yellow-500/40 mt-1 shrink-0">•</span>
                  <span dangerouslySetInnerHTML={{ __html: item.replace(/\*\*(.*?)\*\*/g, '<strong class="text-white font-bold">$1</strong>') }} />
                </li>
              ))}
            </ul>
          </motion.div>
        ))}
      </div>
    </div>
  );
}
