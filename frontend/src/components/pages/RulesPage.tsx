import type { LucideIcon } from 'lucide-react';
import {
  BadgeCheck,
  Ban,
  Clock3,
  Handshake,
  Shield,
  Target,
  Trophy,
  Users,
  Zap,
} from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';

type Language = 'fr' | 'en';

interface LocalizedText {
  fr: string;
  en: string;
}

interface RuleGroup {
  title?: LocalizedText;
  items: LocalizedText[];
}

interface RuleSection {
  id: string;
  title: LocalizedText;
  icon: LucideIcon;
  groups: RuleGroup[];
}

const getCopy = (copy: LocalizedText, language: Language) => copy[language];

const keyRules: LocalizedText[] = [
  { fr: 'COMPETITION', en: 'COMPETE' },
  { fr: 'PLAISIR', en: 'FUN' },
  { fr: 'RESPECT', en: 'RESPECT' },
];

const ruleSections: RuleSection[] = [
  {
    id: 'general',
    title: { fr: 'GENERAL', en: 'GENERAL' },
    icon: Shield,
    groups: [
      {
        items: [
          {
            fr: 'Chaque possession commence a la ligne de 40 verges, vers la zone des buts.',
            en: 'Each possession starts on the 40-yard line going in.',
          },
          {
            fr: 'Il y aura un tirage au sort avant chaque match pour determiner la 1re possession de la premiere journee.',
            en: 'There will be a coin flip before each game for 1st possession on day one.',
          },
          {
            fr: 'Les premiers essais sont obtenus en franchissant la ligne de 25 verges puis celle de 10 verges.',
            en: 'First downs are made by crossing the 25-yard line and the 10-yard line.',
          },
          {
            fr: 'Lorsqu un joueur est touche avec deux mains sous le cou ou au-dessus de la cheville, il est considere au sol.',
            en: 'When a player is touched with two hands below the neck or above the ankle, he is considered down.',
          },
          {
            fr: 'Le quart a 4,0 secondes pour lancer. Les arbitres feront 3 chops et le 4e chop correspondra au sifflet. Le chronometre de 4 secondes commence au snap. Un chronometre peut aussi etre utilise pour verification.',
            en: 'QB will have 4.0 seconds to throw. Refs will 3-chop and the 4th chop is the whistle. The four-second clock starts on the snap of the ball. A stopwatch may be used for verification.',
          },
          {
            fr: 'Chaque equipe aura droit a deux (2) blitz par match, incluant la prolongation. L arbitre en chef et le Field General en feront le suivi.',
            en: 'Each team will have two (2) blitz per game, including overtime. The head referee and field general will track them.',
          },
          {
            fr: 'La course par l offensive est permise.',
            en: 'Running by the offense is permitted.',
          },
          {
            fr: 'Il n y a pas de jeux non chronometres, sauf pour le point transforme si une equipe marque un toucher a l expiration du temps.',
            en: 'There are no untimed downs with the exception of the extra point if a team scores a touchdown as game time expires.',
          },
          {
            fr: 'Le Field General peut arreter le chronometre afin d assurer la bonne application des regles prevues ici.',
            en: 'The Field General can stop the clock to ensure proper application of the rules outlined herein.',
          },
        ],
      },
    ],
  },
  {
    id: 'teams',
    title: { fr: 'EQUIPES, ENTRAINEURS ET RESPONSABLES DE MATCH', en: 'TEAMS, COACHES & GAME MANAGERS' },
    icon: Users,
    groups: [
      {
        items: [
          {
            fr: 'Le nombre maximal de joueurs par equipe est de quinze (15). Les bracelets ne seront pas remis sur place.',
            en: 'Maximum number of players on one team is fifteen (15). Bands will not be issued.',
          },
          {
            fr: 'Les joueurs doivent demeurer sur leur ligne de cote pendant le match.',
            en: 'Players must remain on their sideline during the game.',
          },
          {
            fr: 'Les joueurs et les entraineurs doivent respecter les equipes qui jouent. Ne vous echauffez pas sur leur ligne de cote.',
            en: 'Players and coaches must respect the teams that are playing. Do not warm up on their sideline.',
          },
          {
            fr: 'Veuillez surveiller votre propre ligne de cote en gardant les joueurs a distance pendant le match et en ramassant tous les dechets apres votre partie.',
            en: 'Please police your own sideline by keeping players back during the game and cleaning up all trash after your game.',
          },
          {
            fr: 'Maximum de deux (2) entraineurs par equipe et une (1) personne media avec camera.',
            en: 'Maximum of two (2) coaches per team and one media person with a camera.',
          },
          {
            fr: 'Un entraineur offensif et au maximum deux joueurs peuvent se trouver sur le terrain pendant le jeu, et les joueurs doivent etre a un genou. La premiere fois donne un avertissement. La deuxieme fois entraine un delai de jeu et une perte d essai. Aucun entraineur defensif ne peut etre sur le terrain en aucun temps.',
            en: 'One offensive coach and no more than two players can be on the field during play, and players must be on one knee. First time is a warning. Second time, delay of game will be assessed and it is a loss of down. No defensive coaches can be on the field at any time.',
          },
          {
            fr: 'L offensive ne peut pas s installer sur le terrain tant que l equipe adverse n a pas atteint la ligne de 15 verges. Penalite: delai de jeu et perte d essai.',
            en: 'The offense cannot set up on the field until the opposing team reaches the 15-yard line. Penalty is delay of game and a loss of down.',
          },
          {
            fr: 'Chaque match aura au moins trois (2) arbitres et un Field General. Les entraineurs sont responsables de signer la feuille de pointage finale apres chaque rencontre.',
            en: 'Each game will have at least three (2) referees and a Field General. Coaches are responsible for signing the final game score sheet after each contest.',
          },
          {
            fr: 'Les Field Generals sont responsables du maintien de l ordre pendant le match et de l application correcte des regles. L arbitre en chef et/ou le Field General doit annoncer le pointage aux deux equipes a mesure que les points sont accordes.',
            en: 'Field Generals are in charge of maintaining order during the game and ensuring these rules are enforced properly. The Head Official and/or Field General is responsible for yelling the score to both teams as points are awarded.',
          },
          {
            fr: 'Tous les joueurs doivent porter un bracelet pour etre admissibles a la competition.',
            en: 'All players must have a wristband to be eligible to compete.',
          },
        ],
      },
    ],
  },
  {
    id: 'celebrations',
    title: { fr: 'CELEBRATIONS', en: 'CELEBRATIONS' },
    icon: Handshake,
    groups: [
      {
        items: [
          {
            fr: 'Les celebrations sont encouragees. Cependant, l intimidation verbale n est pas toleree.',
            en: 'We encourage celebrations. However, we do not tolerate taunting.',
          },
          {
            fr: 'Gardez cela amusant et rapide afin de ne pas retarder inutilement le jeu.',
            en: 'Keep it fun and keep it quick so as not to unnecessarily delay game play.',
          },
        ],
      },
    ],
  },
  {
    id: 'fighting',
    title: { fr: 'LES BAGARRES NE SERONT PAS TOLEREES', en: 'FIGHTING WILL NOT BE TOLERATED' },
    icon: Ban,
    groups: [
      {
        items: [
          {
            fr: 'Si un joueur donne un coup de poing, il est expulse immediatement et ne peut pas revenir au tournoi.',
            en: 'If a player throws a punch, he is ejected immediately and cannot return for the tournament.',
          },
          {
            fr: 'Si les bancs se vident et qu une bagarre eclate, les deux equipes seront expulsees et ne pourront pas revenir.',
            en: 'If the team benches clear and it results in a fight, both teams will be ejected and cannot return.',
          },
          {
            fr: 'Si un joueur frappe retaliant sans lancer de coup, il devra s asseoir pour une serie.',
            en: 'If a player who is punched retaliates but does not swing back, that player will be required to sit out a series.',
          },
          {
            fr: 'Si un joueur est frappe et riposte en lancant un coup, il sera expulse pour le match.',
            en: 'If a player is punched and swings back, he will be ejected for the game.',
          },
          {
            fr: 'Chaque equipe est responsable de ses partisans, de ses entraineurs et de ses joueurs.',
            en: 'Each team is responsible for its fans, coaches, and players.',
          },
        ],
      },
    ],
  },
  {
    id: 'registration',
    title: { fr: 'INSCRIPTION DES JOUEURS, BRACELET ET VERIFICATION DE L AGE', en: 'PLAYER REGISTRATION, WRISTBAND, AND AGE VERIFICATION' },
    icon: BadgeCheck,
    groups: [
      {
        title: { fr: 'Inscription et bracelet avant l evenement', en: 'Pre-Event Player Registration and Banding' },
        items: [
          {
            fr: 'Tous les joueurs doivent etre inscrits dans le roster d equipe en ligne avant le tournoi.',
            en: 'All players must be registered in the online team roster prior to the tournament.',
          },
          {
            fr: 'Lors de l inscription, chaque joueur recevra un bracelet d identification unique qui devra etre porte pendant toute la duree de l evenement.',
            en: 'Upon registration, each player will be issued a unique identification band, which must be worn throughout the duration of the event.',
          },
          {
            fr: 'Les joueurs ne peuvent retirer leur bracelet d identification en aucun temps. Le non-respect de cette regle peut obliger une nouvelle certification.',
            en: 'Players are not permitted to remove the identification band under any circumstances. Failure to comply may result in recertification being required.',
          },
        ],
      },
      {
        title: { fr: 'Verification de l age et admissibilite', en: 'Age Verification and Eligibility' },
        items: [
          {
            fr: 'L admissibilite d age pour les tournois est determinee selon l age du joueur au 1er janvier de l annee de l evenement.',
            en: 'Age eligibility for tournaments is determined based on the player’s age as of January 1st of the event year.',
          },
          {
            fr: 'Exemple: participer au tournoi 15U signifie que les joueurs ne doivent pas avoir plus de 15 ans au 1er janvier de l annee de l evenement.',
            en: 'Example: Attending the 15U tournament means players must be no older than 15 years of age on January 1st of the event year.',
          },
        ],
      },
      {
        title: { fr: 'Verification des pieces d identite a l admission des equipes', en: 'Identification Verification at Team Admission' },
        items: [
          {
            fr: 'A l arrivee sur le site, les joueurs doivent presenter deux (2) pieces d identite pour verification.',
            en: 'Upon arrival at the venue, players must present two (2) forms of ID for verification purposes.',
          },
          {
            fr: 'Exemples: toute piece d identite gouvernementale, certificat de naissance avec piece photo, permis de conduire ou carte etudiante.',
            en: 'Examples include any government-issued ID, a birth certificate along with a picture ID, driver license, or student card.',
          },
          {
            fr: 'Les pieces presentees doivent correspondre aux informations inscrites dans le roster d equipe en ligne.',
            en: 'The ID provided must match the information registered in the online team roster.',
          },
        ],
      },
      {
        title: { fr: 'Presence des joueurs et pointage de presence', en: 'Player Presence and Check-In' },
        items: [
          {
            fr: 'Les joueurs doivent s enregistrer aupres des marqueurs avant le debut de chaque match.',
            en: 'Players must check in with the scorekeepers before the start of each game.',
          },
          {
            fr: 'Les marqueurs verifieront la presence et l admissibilite du joueur selon le roster d equipe en ligne.',
            en: 'Scorekeepers will verify the player’s presence and eligibility based on the online team roster.',
          },
          {
            fr: 'Seuls les joueurs inscrits au roster d equipe en ligne et presents au pointage de presence sont admissibles a jouer.',
            en: 'Only players listed in the online team roster and present for check-in are eligible to play in the game.',
          },
        ],
      },
      {
        title: { fr: 'Effet d une inscription incomplete', en: 'Effect of Incomplete Registration' },
        items: [
          {
            fr: 'Si moins que le nombre requis de joueurs d une equipe sont inscrits au roster en ligne avant l evenement, seuls ces joueurs inscrits seront admissibles.',
            en: 'If fewer than the required number of players from a team are registered in the online team roster prior to the event, only those registered players are eligible to participate.',
          },
          {
            fr: 'Exemple: si seulement 9 joueurs d une equipe sont inscrits en ligne, seuls ces 9 joueurs pourront jouer, meme si d autres joueurs sont presents.',
            en: 'Example: if only 9 players from a team are registered online, only those 9 players are eligible to play, even if more players are present.',
          },
        ],
      },
      {
        title: { fr: 'Conformite et franc-jeu', en: 'Compliance and Fair Play' },
        items: [
          {
            fr: 'Les entraineurs, gerants et joueurs sont responsables du respect de toutes les procedures d inscription, de bracelet et de verification de l age.',
            en: 'Coaches, team managers, and players are responsible for complying with all registration, banding, and age verification procedures.',
          },
          {
            fr: 'Le respect de l integrite des processus d inscription, de bracelet et de verification de l age est essentiel pour assurer une competition equitable.',
            en: 'Upholding the integrity of player registration, banding, and age verification processes is essential to ensuring fair competition.',
          },
        ],
      },
    ],
  },
  {
    id: 'eligibility',
    title: { fr: 'ADMISSIBILITE DES JOUEURS', en: 'PLAYERS ELIGIBILITY' },
    icon: Trophy,
    groups: [
      {
        items: [
          {
            fr: 'A la station d inscription, chaque participant devra se presenter. Veuillez arriver une heure avant le debut du match afin de laisser le temps a l inscription.',
            en: 'At the registration station, each participant will have to check in. Please arrive one hour prior to the start of the game to provide time for registration.',
          },
          {
            fr: 'Tous les joueurs recevront leur bracelet lors de l inscription. Ne retirez pas le bracelet, sinon une nouvelle certification sera requise.',
            en: 'All players will be banded during registration. Do not remove the band or recertification will be required.',
          },
          {
            fr: 'Exemple: participer au tournoi 15U signifie que les joueurs ne doivent pas avoir plus de 15 ans au 1er janvier de l annee de l evenement et doivent pouvoir demontrer leur age avec 2 pieces d identite.',
            en: 'Example: Attending the 15U tournament means players must be no older than 15 years of age on January 1st of the event year and must be able to demonstrate age with 2 pieces of ID.',
          },
          {
            fr: 'Exemples: toute piece d identite gouvernementale, certificat de naissance avec piece photo ou carte etudiante.',
            en: 'Examples include any government-issued ID, a birth certificate along with a picture ID, or student cards.',
          },
        ],
      },
    ],
  },
  {
    id: 'operations',
    title: { fr: 'OPERATIONS DE TERRAIN ET CONDUITE', en: 'FIELD OPERATIONS AND CONDUCT GUIDELINES' },
    icon: Target,
    groups: [
      {
        title: { fr: 'Exigences de personnel', en: 'Staffing Requirements' },
        items: [
          {
            fr: 'Un minimum de deux (2) arbitres pour officier le match.',
            en: 'A minimum of two (2) referees to officiate the game.',
          },
          {
            fr: 'Un (1) marqueur assigne pour suivre les statistiques du match.',
            en: 'One (1) scorekeeper assigned to track game statistics.',
          },
          {
            fr: 'Un (1) gestionnaire de match responsable de la logistique et des problemes qui surviennent.',
            en: 'One (1) game manager responsible for overseeing game logistics and addressing issues that arise.',
          },
          {
            fr: 'Un (1) therapeute sportif disponible pour fournir une assistance medicale au besoin.',
            en: 'One (1) sports therapist available to provide medical assistance if needed.',
          },
        ],
      },
      {
        title: { fr: 'Respect du personnel et des operateurs de match', en: 'Respect for Staff and Game Operators' },
        items: [
          {
            fr: 'Les joueurs et les entraineurs doivent faire preuve de respect envers tout le personnel et les operateurs de match en tout temps.',
            en: 'Players and coaches must demonstrate respect for all staff and game operators at all times.',
          },
          {
            fr: 'Aucune forme de violence, de harcelement ou de manque de respect envers le personnel ou les operateurs de match ne sera toleree.',
            en: 'Any form of violence, harassment, or disrespect toward staff or game operators will not be tolerated.',
          },
          {
            fr: 'Les joueurs et les entraineurs doivent suivre les instructions et les decisions des arbitres et autres officiels.',
            en: 'Players and coaches are expected to follow the instructions and decisions made by referees and other game officials.',
          },
        ],
      },
    ],
  },
  {
    id: 'equipment',
    title: { fr: 'EQUIPEMENT', en: 'EQUIPMENT' },
    icon: Shield,
    groups: [
      {
        items: [
          {
            fr: '1. Tous les joueurs doivent porter l uniforme officiel de 7c7, soit un chandail de la couleur designee par l equipe.',
            en: '1. All players must wear the official 7on7 uniform, consisting of a jersey with the same color designated by the team.',
          },
          {
            fr: '2. Tous les joueurs doivent porter un protecteur buccal en tout temps sur le terrain. Les ballons doivent etre adaptes a l age.',
            en: '2. All players must wear mouth guards at all times while on the field. Game balls should be age specific.',
          },
          {
            fr: '3. Les joueurs doivent porter des crampons. Les crampons avec metal apparent sont interdits et doivent etre retires.',
            en: '3. Players must wear cleats. Cleats with exposed metal are never allowed and must be removed.',
          },
          {
            fr: '4. Les joueurs peuvent se taper les avant-bras, les mains et les doigts. Ils peuvent porter des gants, coudieres et genouilleres. Les ortheses avec metal apparent sont interdites.',
            en: '4. Players may tape their forearms, hands, and fingers. Players may wear gloves, elbow pads, and knee pads. Braces with exposed metal are not allowed.',
          },
          {
            fr: '5. Les joueurs doivent retirer tous les bijoux et les casquettes a palette rigide. Les tuques d hiver sont permises.',
            en: '5. Players must remove all jewelry and hard-billed hats. Winter beanies are allowed.',
          },
          {
            fr: '6. Les joueurs peuvent porter un casque souple et des lunettes de soleil, mais ils doivent etre bien attaches en tout temps sur le terrain.',
            en: '6. Players may wear soft shell helmets and sunglasses, but they must be secured at all times while on the field.',
          },
          {
            fr: '7. Les chandails doivent etre rentres dans le short ou le pantalon s ils depassent la ligne de la ceinture.',
            en: '7. Players’ jerseys must be tucked into shorts or pants if they hang below the belt line.',
          },
          {
            fr: '8. Les joueurs doivent porter un short ou un pantalon sans poches. Les shorts ou pantalons avec passants ou poches doivent etre tapes. Les matchs ne seront pas retardes pour permettre a un joueur de couvrir ses poches.',
            en: '8. Players must wear shorts or pants that do not have pockets. Shorts or pants with belt loops or pockets must be taped. Games will not be delayed for a player to tape up pockets.',
          },
          {
            fr: '10. Les ballons de football seront fournis.',
            en: '10. Footballs will be provided.',
          },
        ],
      },
    ],
  },
  {
    id: 'timing',
    title: { fr: 'DUREE DES MATCHS ET POLITIQUE DE RETARD', en: 'GAME TIMES AND LATE POLICY' },
    icon: Clock3,
    groups: [
      {
        items: [
          {
            fr: 'Chaque match dure 25 minutes.',
            en: 'Each game will last 25 minutes.',
          },
          {
            fr: 'Chronometre continu, sans temps d arret.',
            en: 'Running clock with no timeouts.',
          },
          {
            fr: 'Veuillez arriver au moins 30 minutes avant l heure prevue du match.',
            en: 'Please arrive at least 30 minutes before scheduled game time.',
          },
          {
            fr: 'Les equipes doivent etre sur place et pretes a commencer a l heure. Le chronometre debute a l heure originale du match ou a l heure precisee par le directeur de l evenement.',
            en: 'Teams must be onsite and ready to start on time. The game clock starts at the original scheduled game time or the game time specified by the event Director.',
          },
          {
            fr: 'Apres cinq minutes de retard, 7 points seront accordes a l equipe presente a l heure et cette equipe aura la premiere possession.',
            en: 'Five minutes late means 7 points will be awarded to the team that is present on time and that team will possess the ball first.',
          },
          {
            fr: 'Apres dix minutes de retard, l equipe perdra par forfait. Une victoire par forfait donne un score final de 7-0.',
            en: 'Ten minutes late means the team will forfeit the game. A win by forfeit results in a 7-0 final score.',
          },
          {
            fr: 'L inscription ne sera pas une raison pour retarder les matchs. Les heures de match sont finales et les equipes doivent etre au terrain pretes a jouer a l heure prevue.',
            en: 'Registration will not be a reason to hold up games. Game times are final and teams must be at the field ready to compete by game time.',
          },
          {
            fr: 'Si un toucher est marque alors que le temps expire, l equipe qui marque aura droit a une tentative de point transforme.',
            en: 'If a touchdown is scored and time runs out, the scoring team will be allowed an extra point attempt.',
          },
          {
            fr: 'L arbitre en chef gardera le temps et se trouvera pres du caucus offensif. C est lui qui donnera le sifflet de depart du chronometre.',
            en: 'The head official will keep the time and will be located by the offensive huddle. The head official will blow the whistle to start the clock.',
          },
        ],
      },
    ],
  },
  {
    id: 'offense',
    title: { fr: 'OFFENSIVE', en: 'OFFENSE' },
    icon: Trophy,
    groups: [
      {
        items: [
          {
            fr: 'L offensive commence a la ligne de 40 verges avec le choix de l un ou l autre des hash marks. Les premiers essais sont a la ligne de 25 verges puis de 10 verges. Une fois le premier essai obtenu a l interieur de la ligne de 10 verges, l equipe dispose de trois (3) essais pour marquer.',
            en: 'Offense will start on the 40-yard line with the option of using either hash. First downs will be at the 25-yard line and 10-yard line. Once the first down is achieved inside the 10-yard line, you will have three (3) downs to score.',
          },
          {
            fr: 'L offensive a trois (3) essais pour obtenir un premier essai.',
            en: 'Offense has three (3) downs to gain a first down.',
          },
          {
            fr: 'Chaque equipe doit avoir un centre pour effectuer le snap. Si un centre est utilise, il n est pas admissible a attraper une passe.',
            en: 'Each team must possess a center to snap the ball. If using a center, he is ineligible to catch a pass.',
          },
          {
            fr: 'Apres un toucher, l offensive peut tenter un (1) point de la ligne de 5 verges ou deux (2) points de la ligne de 10 verges. Le ballon peut etre place sur un hash ou au centre.',
            en: 'After a score, the offense can go for one (1) point at the 5-yard line or two (2) points at the 10-yard line. The offense may place the ball either on the hash or the middle.',
          },
          {
            fr: 'L equipe offensive peut courir sur n importe quel essai. Toutes les formes de courses et de handoffs sont permises.',
            en: 'The offensive team may run the ball on any down. All forms of runs and handoffs are permitted.',
          },
          {
            fr: 'Le premier joueur a recevoir le ballon du centre est considere comme le quart et ne peut pas courir. Le deuxieme joueur a posseder le ballon devient le porteur et n a pas le droit de lancer ni de faire une laterale.',
            en: 'The first player to receive the ball from the center is considered the QB and cannot run. The second player to possess the ball is the runner and is not allowed to throw or lateral the ball.',
          },
          {
            fr: 'Aucun bloc. Cela entraine une penalite de 5 verges depuis la ligne de melee precedente et une perte d essai.',
            en: 'No blocking. This results in a 5-yard penalty from the previous line of scrimmage and a loss of down.',
          },
          {
            fr: 'Un snap shotgun echappe est une balle morte, une perte d essai, et le ballon retourne a la ligne de melee initiale. Tous les echappes sont morts a l endroit ou ils tombent.',
            en: 'A fumbled shotgun snap is a dead ball, a loss of down, and the ball returns to the original line of scrimmage. All fumbles are dead where they lay.',
          },
          {
            fr: 'L equipe offensive est responsable de recuperer et de retourner le ballon au point precedent ou a la nouvelle ligne de melee.',
            en: 'The offensive team is responsible for retrieving and returning the ball to the previous spot or the new line of scrimmage.',
          },
          {
            fr: 'Toutes les formations offensives doivent etre legales. L alignement des receveurs doit respecter la boite des tackles.',
            en: 'All offensive formations must be legal sets. Receivers’ alignment should respect the tackle box.',
          },
          {
            fr: 'Un seul joueur peut etre en motion et les waggles sont interdits.',
            en: 'Only one player can motion and waggles are not permitted.',
          },
          {
            fr: 'Toutes les substitutions offensives doivent entrer par l arriere de l offensive.',
            en: 'All offensive substitutions must enter through the back of the offense.',
          },
          {
            fr: 'Le quart peut seulement franchir la ligne de melee en courant s il y a blitz.',
            en: 'Quarterback can only run past the line of scrimmage if being blitzed.',
          },
        ],
      },
    ],
  },
  {
    id: 'scoring',
    title: { fr: 'POINTAGE', en: 'SCORING' },
    icon: Target,
    groups: [
      {
        items: [
          {
            fr: 'Six (6) points pour un toucher.',
            en: 'Six (6) points for a touchdown.',
          },
          {
            fr: 'Un (1) point pour un converti de la ligne de 5 verges.',
            en: 'One (1) point for a PAT from the 5-yard line.',
          },
          {
            fr: 'Deux (2) points pour un converti de la ligne de 10 verges.',
            en: 'Two (2) points for a PAT from the 10-yard line.',
          },
          {
            fr: 'Deux (2) points pour un arret defensif.',
            en: 'Two (2) points for a defensive stop.',
          },
          {
            fr: 'Trois (3) points pour une interception. Il n y a pas de retour ni de pick six.',
            en: 'Three (3) points for an interception. There are no runbacks or pick six scores.',
          },
          {
            fr: 'Un revirement sur une tentative de point transforme est une balle morte, y compris sur interception, et aucun point n est accorde.',
            en: 'Turnover on a PAT is a dead ball, including interception, and no points will be given.',
          },
          {
            fr: 'S il y a un arret defensif ou une interception alors qu il n y a plus de temps au chronometre, la defense recoit quand meme deux (2) points pour l arret defensif et trois (3) points pour l interception.',
            en: 'If there is a defensive stop or an interception with no time on the clock, the defense will still be awarded two (2) points for the defensive stop and three (3) points for the interception.',
          },
          {
            fr: 'Les pointages officiels seront tenus par le marqueur sur le terrain.',
            en: 'Official scores will be kept by the scorekeeper on the field.',
          },
        ],
      },
    ],
  },
  {
    id: 'blitz',
    title: { fr: 'BLITZ', en: 'BLITZ' },
    icon: Zap,
    groups: [
      {
        items: [
          {
            fr: 'Deux (2) blitz par match.',
            en: 'Two (2) blitz per game.',
          },
          {
            fr: 'Chaque equipe dispose de blitz a utiliser pendant le match et en prolongation.',
            en: 'Each team has blitzes to be used during game play and during overtime.',
          },
          {
            fr: 'Si une equipe blitz, il n y a plus de compte de 4 secondes. Le quart peut scrambler et courir au-dela de la ligne de melee initiale.',
            en: 'If a team blitzes, there will be no 4-second count. The QB can scramble and can run past the original line of scrimmage.',
          },
          {
            fr: 'Le blitz peut etre utilise partout sur le terrain, et l equipe qui blitz peut envoyer autant de joueurs qu elle le souhaite.',
            en: 'The blitz can be used at any part of the field, and the blitzing team can blitz as many players as they choose.',
          },
          {
            fr: 'Si une equipe blitz et qu il y a une penalite defensive sur le jeu, l equipe qui blitz perd ce blitz.',
            en: 'If a team blitzes and there is a defensive penalty on the play, the blitzing team will forfeit that blitz.',
          },
          {
            fr: 'S il y a une penalite offensive sur le jeu, l equipe qui blitz peut accepter la penalite. Si la penalite est acceptee, l equipe qui blitz conserve son blitz.',
            en: 'If there is an offensive penalty on the play, the blitzing team can accept the penalty. If the penalty is accepted, the blitzing team will maintain its blitz.',
          },
        ],
      },
    ],
  },
  {
    id: 'overtime',
    title: { fr: 'BRIS D EGALITE / PROLONGATION', en: 'TIE BREAKER / OVERTIME RULES' },
    icon: Trophy,
    groups: [
      {
        items: [
          {
            fr: 'Tout match se terminant a egalite ira en prolongation.',
            en: 'Any game that ends in a tie will result in overtime.',
          },
          {
            fr: 'L arbitre choisira l equipe qui appellera le tirage au sort en prolongation, a sa discretion.',
            en: 'The referee will select a team to call the coin toss in overtime at his or her discretion.',
          },
          {
            fr: 'Le gagnant du tirage au sort choisira s il veut commencer en offensive ou en defensive.',
            en: 'The winner of the coin flip will select whether they want to be first on offense or defense.',
          },
          {
            fr: 'Le ballon sera place a la ligne de 10 verges. Chaque equipe aura trois tentatives vers la zone des buts.',
            en: 'The ball will be marked on the 10-yard line. Each team has three attempts at the end zone.',
          },
          {
            fr: 'Seul le pointage offensif compte en prolongation.',
            en: 'Only offensive scoring will count in overtime.',
          },
          {
            fr: 'Apres la premiere prolongation, les deux equipes doivent tenter deux (2) points depuis la ligne de 10 verges apres un toucher.',
            en: 'After the first overtime, both teams must go for two (2) points from the 10-yard line after a touchdown.',
          },
          {
            fr: 'Si un match se rend en deuxieme prolongation, l equipe qui a eu le ballon en deuxieme lors de la premiere prolongation recevra le ballon en premier lors de la deuxieme. Les equipes changent de nouveau lors de la troisieme prolongation.',
            en: 'If a game goes into a second overtime, the team that got the ball second in the first overtime will receive the ball first in the second overtime. Teams switch again in the third overtime.',
          },
          {
            fr: 'Veuillez noter que toutes les regles de prolongation s appliquent seulement pendant les series eliminatoires.',
            en: 'Please note that all overtime rules only apply during playoffs.',
          },
        ],
      },
    ],
  },
  {
    id: 'documents',
    title: { fr: 'DOCUMENTS REQUIS & IDENTIFICATION', en: 'REQUIRED DOCUMENTS & IDENTIFICATION' },
    icon: Shield,
    groups: [
      {
        items: [
          {
            fr: 'Une piece d\'identite officielle avec photo delivree par le gouvernement est requise a l\'enregistrement pour verifier l\'age de chaque participant.',
            en: 'A valid government-issued photo ID is required at check-in to verify the age of every participant.',
          },
          {
            fr: 'La decharge medicale doit etre signee avant la participation. Disponible dans les parametres du joueur.',
            en: 'The medical waiver must be signed before participation. Available in player settings.',
          },
        ],
      },
    ],
  },
];

export default function RulesPage() {
  const { t, language } = useLanguage();
  const activeLanguage = language as Language;

  return (
    <div className="max-w-6xl mx-auto px-4 py-10 md:py-14 space-y-8">
      <motion.section
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        className="relative overflow-hidden rounded-3xl border border-zinc-800 bg-zinc-950"
      >
        <div className="absolute inset-0 bg-gradient-to-br from-yellow-500/10 via-zinc-950 to-zinc-950" />
        <div className="absolute -left-12 top-0 h-40 w-40 rounded-full bg-yellow-500/10 blur-3xl" />
        <div className="absolute bottom-0 right-0 h-40 w-40 rounded-full bg-cyan-500/10 blur-3xl" />

        <div className="relative space-y-6 p-6 md:p-10">
          <div className="inline-flex items-center gap-2 rounded-full border border-yellow-500/20 bg-yellow-500/10 px-4 py-2 text-xs font-black uppercase tracking-widest text-yellow-400">
            <Shield className="h-4 w-4" />
            {t('rules.badge')}
          </div>

          <div className="space-y-3">
            <p className="text-xs font-black uppercase tracking-widest text-zinc-500">{t('rules.key_rules')}</p>
            <h1 className="text-4xl font-black uppercase italic tracking-tight text-white md:text-6xl">
              {t('rules.title')}
            </h1>
            <p className="max-w-3xl text-sm leading-7 text-zinc-400 md:text-base">
              {t('rules.subtitle')}
            </p>
          </div>

          <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
            {keyRules.map((rule) => (
              <div
                key={rule.en}
                className="rounded-2xl border border-zinc-800 bg-zinc-900/70 px-5 py-4 text-center"
              >
                <p className="text-lg font-black uppercase tracking-widest text-yellow-400">
                  {getCopy(rule, activeLanguage)}
                </p>
              </div>
            ))}
          </div>
        </div>
      </motion.section>

      <motion.section
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.05 }}
        className="rounded-3xl border border-zinc-800 bg-zinc-900/50 p-6"
      >
        <p className="mb-4 text-xs font-black uppercase tracking-widest text-zinc-500">{t('rules.jump_to')}</p>
        <div className="flex flex-wrap gap-2">
          {ruleSections.map((section) => (
            <a
              key={section.id}
              href={`#${section.id}`}
              className="rounded-full border border-zinc-700 bg-zinc-950 px-4 py-2 text-xs font-bold uppercase tracking-wide text-zinc-300 transition-colors hover:border-yellow-500/40 hover:text-yellow-400"
            >
              {getCopy(section.title, activeLanguage)}
            </a>
          ))}
        </div>
      </motion.section>

      <div className="space-y-5">
        {ruleSections.map((section, sectionIndex) => (
          <motion.section
            key={section.id}
            id={section.id}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.08 + sectionIndex * 0.02 }}
            className="scroll-mt-28 rounded-3xl border border-zinc-800 bg-zinc-900/50 p-6 md:p-8"
          >
            <div className="mb-6 flex items-center gap-3">
              <div className="flex h-12 w-12 items-center justify-center rounded-2xl border border-yellow-500/20 bg-yellow-500/10">
                <section.icon className="h-5 w-5 text-yellow-400" />
              </div>
              <h2 className="text-xl font-black uppercase tracking-tight text-white md:text-2xl">
                {getCopy(section.title, activeLanguage)}
              </h2>
            </div>

            <div className="space-y-5">
              {section.groups.map((group, groupIndex) => (
                <div key={`${section.id}-${groupIndex}`} className="space-y-3">
                  {group.title && (
                    <p className="text-xs font-black uppercase tracking-widest text-zinc-500">
                      {getCopy(group.title, activeLanguage)}
                    </p>
                  )}
                  <ul className="space-y-3">
                    {group.items.map((item, itemIndex) => (
                      <li
                        key={`${section.id}-${groupIndex}-${itemIndex}`}
                        className="flex gap-3 text-sm leading-7 text-zinc-300"
                      >
                        <span className="mt-2 h-2 w-2 shrink-0 rounded-full bg-yellow-500/70" />
                        <span>{getCopy(item, activeLanguage)}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </div>
          </motion.section>
        ))}
      </div>
    </div>
  );
}
