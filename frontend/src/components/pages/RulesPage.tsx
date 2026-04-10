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

interface RuleGroup {
  title?: string;
  items: string[];
}

interface RuleSection {
  id: string;
  title: string;
  icon: LucideIcon;
  groups: RuleGroup[];
}

const keyRules = ['COMPETE', 'FUN', 'RESPECT'];

const ruleSections: RuleSection[] = [
  {
    id: 'general',
    title: 'GENERAL',
    icon: Shield,
    groups: [
      {
        items: [
          'Each possession starts on the 40-yard line going in.',
          'There will be a coin flip before each game for 1st possession on day one.',
          'First downs are made by crossing the 25-yard line and the 10-yard line.',
          'When a player is touched with two hands below the neck or above the ankle, he is considered down.',
          'QB will have 4.0 seconds to throw. Refs will 3-chop and the 4th chop is the whistle. The four-second clock starts on the snap of the ball. A stopwatch may be used for verification.',
          'Each team will have two (2) blitz per game, including overtime. The head referee and field general will track them.',
          'Running by the offense is permitted.',
          'There are no untimed downs with the exception of the extra point if a team scores a touchdown as game time expires.',
          'The Field General can stop the clock to ensure proper application of the rules outlined herein.',
        ],
      },
    ],
  },
  {
    id: 'teams',
    title: 'TEAMS, COACHES & GAME MANAGERS',
    icon: Users,
    groups: [
      {
        items: [
          'Maximum number of players on one team is fifteen (15). Bands will not be issued.',
          'Players must remain on their sideline during the game.',
          'Players and coaches must respect the teams that are playing. Do not warm up on their sideline.',
          'Please police your own sideline by keeping players back during the game and cleaning up all trash after your game.',
          'Maximum of two (2) coaches per team and one media person with a camera.',
          'One offensive coach and no more than two players can be on the field during play, and players must be on one knee. First time is a warning. Second time, delay of game will be assessed and it is a loss of down. No defensive coaches can be on the field at any time.',
          'The offense cannot set up on the field until the opposing team reaches the 15-yard line. Penalty is delay of game and a loss of down.',
          'Each game will have at least three (2) referees and a Field General. Coaches are responsible for signing the final game score sheet after each contest.',
          'Field Generals are in charge of maintaining order during the game and ensuring these rules are enforced properly. The Head Official and/or Field General is responsible for yelling the score to both teams as points are awarded.',
          'All players must have a wristband to be eligible to compete.',
        ],
      },
    ],
  },
  {
    id: 'celebrations',
    title: 'CELEBRATIONS',
    icon: Handshake,
    groups: [
      {
        items: [
          'We encourage celebrations. However, we do not tolerate taunting.',
          'Keep it fun and keep it quick so as not to unnecessarily delay game play.',
        ],
      },
    ],
  },
  {
    id: 'fighting',
    title: 'FIGHTING WILL NOT BE TOLERATED',
    icon: Ban,
    groups: [
      {
        items: [
          'If a player throws a punch, he is ejected immediately and cannot return for the tournament.',
          'If the team benches clear and it results in a fight, both teams will be ejected and cannot return.',
          'If a player who is punched retaliates but does not swing back, that player will be required to sit out a series.',
          'If a player is punched and swings back, he will be ejected for the game.',
          'Each team is responsible for its fans, coaches, and players.',
        ],
      },
    ],
  },
  {
    id: 'registration',
    title: 'PLAYER REGISTRATION, WRISTBAND, AND AGE VERIFICATION',
    icon: BadgeCheck,
    groups: [
      {
        title: 'Pre-Event Player Registration and Banding',
        items: [
          'All players must be registered in the online team roster prior to the tournament.',
          'Upon registration, each player will be issued a unique identification band, which must be worn throughout the duration of the event.',
          'Players are not permitted to remove the identification band under any circumstances. Failure to comply may result in recertification being required.',
        ],
      },
      {
        title: 'Age Verification and Eligibility',
        items: [
          'Age eligibility for tournaments is determined based on the player’s age as of January 1st of the event year.',
          'Example: Attending the 15U tournament means players must be no older than 15 years of age on January 1st of the event year.',
        ],
      },
      {
        title: 'Identification Verification at Team Admission',
        items: [
          'Upon arrival at the venue, players must present two (2) forms of ID for verification purposes.',
          'Examples include any government-issued ID, a birth certificate along with a picture ID, driver license, or student card.',
          'The ID provided must match the information registered in the online team roster.',
        ],
      },
      {
        title: 'Player Presence and Check-In',
        items: [
          'Players must check in with the scorekeepers before the start of each game.',
          'Scorekeepers will verify the player’s presence and eligibility based on the online team roster.',
          'Only players listed in the online team roster and present for check-in are eligible to play in the game.',
        ],
      },
      {
        title: 'Effect of Incomplete Registration',
        items: [
          'If fewer than the required number of players from a team are registered in the online team roster prior to the event, only those registered players are eligible to participate.',
          'Example: if only 9 players from a team are registered online, only those 9 players are eligible to play, even if more players are present.',
        ],
      },
      {
        title: 'Compliance and Fair Play',
        items: [
          'Coaches, team managers, and players are responsible for complying with all registration, banding, and age verification procedures.',
          'Upholding the integrity of player registration, banding, and age verification processes is essential to ensuring fair competition.',
        ],
      },
    ],
  },
  {
    id: 'eligibility',
    title: 'PLAYERS ELIGIBILITY',
    icon: Trophy,
    groups: [
      {
        items: [
          'At the registration station, each participant will have to check in. Please arrive one hour prior to the start of the game to provide time for registration.',
          'All players will be banded during registration. Do not remove the band or recertification will be required.',
          'Example: Attending the 15U tournament means players must be no older than 15 years of age on January 1st of the event year and must be able to demonstrate age with 2 pieces of ID.',
          'Examples include any government-issued ID, a birth certificate along with a picture ID, or student cards.',
        ],
      },
    ],
  },
  {
    id: 'operations',
    title: 'FIELD OPERATIONS AND CONDUCT GUIDELINES',
    icon: Target,
    groups: [
      {
        title: 'Staffing Requirements',
        items: [
          'A minimum of two (2) referees to officiate the game.',
          'One (1) scorekeeper assigned to track game statistics.',
          'One (1) game manager responsible for overseeing game logistics and addressing issues that arise.',
          'One (1) sports therapist available to provide medical assistance if needed.',
        ],
      },
      {
        title: 'Respect for Staff and Game Operators',
        items: [
          'Players and coaches must demonstrate respect for all staff and game operators at all times.',
          'Any form of violence, harassment, or disrespect toward staff or game operators will not be tolerated.',
          'Players and coaches are expected to follow the instructions and decisions made by referees and other game officials.',
        ],
      },
    ],
  },
  {
    id: 'equipment',
    title: 'EQUIPMENT',
    icon: Shield,
    groups: [
      {
        items: [
          '1. All players must wear the official 7on7 uniform, consisting of a jersey with the same color designated by the team.',
          '2. All players must wear mouth guards at all times while on the field. Game balls should be age specific.',
          '3. Players must wear cleats. Cleats with exposed metal are never allowed and must be removed.',
          '4. Players may tape their forearms, hands, and fingers. Players may wear gloves, elbow pads, and knee pads. Braces with exposed metal are not allowed.',
          '5. Players must remove all jewelry and hard-billed hats. Winter beanies are allowed.',
          '6. Players may wear soft shell helmets and sunglasses, but they must be secured at all times while on the field.',
          '7. Players’ jerseys must be tucked into shorts or pants if they hang below the belt line.',
          '8. Players must wear shorts or pants that do not have pockets. Shorts or pants with belt loops or pockets must be taped. Games will not be delayed for a player to tape up pockets.',
          '10. Footballs will be provided.',
        ],
      },
    ],
  },
  {
    id: 'timing',
    title: 'GAME TIMES AND LATE POLICY',
    icon: Clock3,
    groups: [
      {
        items: [
          'Each game will last 25 minutes.',
          'Running clock with no timeouts.',
          'Please arrive at least 30 minutes before scheduled game time.',
          'Teams must be onsite and ready to start on time. The game clock starts at the original scheduled game time or the game time specified by the event Director.',
          'Five minutes late means 7 points will be awarded to the team that is present on time and that team will possess the ball first.',
          'Ten minutes late means the team will forfeit the game. A win by forfeit results in a 7-0 final score.',
          'Registration will not be a reason to hold up games. Game times are final and teams must be at the field ready to compete by game time.',
          'If a touchdown is scored and time runs out, the scoring team will be allowed an extra point attempt.',
          'The head official will keep the time and will be located by the offensive huddle. The head official will blow the whistle to start the clock.',
        ],
      },
    ],
  },
  {
    id: 'offense',
    title: 'OFFENSE',
    icon: Trophy,
    groups: [
      {
        items: [
          'Offense will start on the 40-yard line with the option of using either hash. First downs will be at the 25-yard line and 10-yard line. Once the first down is achieved inside the 10-yard line, you will have three (3) downs to score.',
          'Offense has three (3) downs to gain a first down.',
          'Each team must possess a center to snap the ball. If using a center, he is ineligible to catch a pass.',
          'After a score, the offense can go for one (1) point at the 5-yard line or two (2) points at the 10-yard line. The offense may place the ball either on the hash or the middle.',
          'The offensive team may run the ball on any down. All forms of runs and handoffs are permitted.',
          'The first player to receive the ball from the center is considered the QB and cannot run. The second player to possess the ball is the runner and is not allowed to throw or lateral the ball.',
          'No blocking. This results in a 5-yard penalty from the previous line of scrimmage and a loss of down.',
          'A fumbled shotgun snap is a dead ball, a loss of down, and the ball returns to the original line of scrimmage. All fumbles are dead where they lay.',
          'The offensive team is responsible for retrieving and returning the ball to the previous spot or the new line of scrimmage.',
          'All offensive formations must be legal sets. Receivers’ alignment should respect the tackle box.',
          'Only one player can motion and waggles are not permitted.',
          'All offensive substitutions must enter through the back of the offense.',
          'Quarterback can only run past the line of scrimmage if being blitzed.',
        ],
      },
    ],
  },
  {
    id: 'scoring',
    title: 'SCORING',
    icon: Target,
    groups: [
      {
        items: [
          'Six (6) points for a touchdown.',
          'One (1) point for a PAT from the 5-yard line.',
          'Two (2) points for a PAT from the 10-yard line.',
          'Two (2) points for a defensive stop.',
          'Three (3) points for an interception. There are no runbacks or pick six scores.',
          'Turnover on a PAT is a dead ball, including interception, and no points will be given.',
          'If there is a defensive stop or an interception with no time on the clock, the defense will still be awarded two (2) points for the defensive stop and three (3) points for the interception.',
          'Official scores will be kept by the scorekeeper on the field.',
        ],
      },
    ],
  },
  {
    id: 'blitz',
    title: 'BLITZ',
    icon: Zap,
    groups: [
      {
        items: [
          'Two (2) blitz per game.',
          'Each team has blitzes to be used during game play and during overtime.',
          'If a team blitzes, there will be no 4-second count. The QB can scramble and can run past the original line of scrimmage.',
          'The blitz can be used at any part of the field, and the blitzing team can blitz as many players as they choose.',
          'If a team blitzes and there is a defensive penalty on the play, the blitzing team will forfeit that blitz.',
          'If there is an offensive penalty on the play, the blitzing team can accept the penalty. If the penalty is accepted, the blitzing team will maintain its blitz.',
        ],
      },
    ],
  },
  {
    id: 'overtime',
    title: 'TIE BREAKER / OVERTIME RULES',
    icon: Trophy,
    groups: [
      {
        items: [
          'Any game that ends in a tie will result in overtime.',
          'The referee will select a team to call the coin toss in overtime at his or her discretion.',
          'The winner of the coin flip will select whether they want to be first on offense or defense.',
          'The ball will be marked on the 10-yard line. Each team has three attempts at the end zone.',
          'Only offensive scoring will count in overtime.',
          'After the first overtime, both teams must go for two (2) points from the 10-yard line after a touchdown.',
          'If a game goes into a second overtime, the team that got the ball second in the first overtime will receive the ball first in the second overtime. Teams switch again in the third overtime.',
          'Please note that all overtime rules only apply during playoffs.',
        ],
      },
    ],
  },
];

export default function RulesPage() {
  const { t } = useLanguage();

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
                key={rule}
                className="rounded-2xl border border-zinc-800 bg-zinc-900/70 px-5 py-4 text-center"
              >
                <p className="text-lg font-black uppercase tracking-widest text-yellow-400">{rule}</p>
              </div>
            ))}
          </div>

          <div className="rounded-2xl border border-cyan-500/20 bg-cyan-500/10 px-5 py-4 text-sm text-cyan-100">
            {t('rules.official_note')}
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
              {section.title}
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
                {section.title}
              </h2>
            </div>

            <div className="space-y-5">
              {section.groups.map((group, groupIndex) => (
                <div key={`${section.id}-${groupIndex}`} className="space-y-3">
                  {group.title && (
                    <p className="text-xs font-black uppercase tracking-widest text-zinc-500">
                      {group.title}
                    </p>
                  )}
                  <ul className="space-y-3">
                    {group.items.map((item, itemIndex) => (
                      <li
                        key={`${section.id}-${groupIndex}-${itemIndex}`}
                        className="flex gap-3 text-sm leading-7 text-zinc-300"
                      >
                        <span className="mt-2 h-2 w-2 shrink-0 rounded-full bg-yellow-500/70" />
                        <span>{item}</span>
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
