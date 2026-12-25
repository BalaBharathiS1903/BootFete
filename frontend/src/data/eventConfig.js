import { EVENT_NAME } from './brand.js';
import program from '../../../backend/src/main/resources/festival.json' with { type: 'json' };

export const roundLabel = type => ({
  PRELIMS: 'Prelims', FINALS: 'Mains', PRELIMS_MAINS: 'Prelims & Mains',
})[type] || type;

const allSlots = program.events.flatMap(event => event.rounds);
const start = allSlots.map(r => r.start).sort()[0];
const end = allSlots.map(r => r.end).sort().at(-1);
const range = (from, to) => [from, to].map(formatTime12).join(' – ');

export const FEST_META = {
  name: EVENT_NAME,
  tagline: 'Department of Master of Computer Application',
  department: 'Master of Computer Application',
  college: 'Bishop Heber College, Trichy',
  dateLabel: 'Jan 20, 2027',
  date: '20/01/2027',
  isoStart: `${program.date}T${start}:00+05:30`,
  time: range(start, end),
  lunchBreak: range(program.lunchStart, program.lunchEnd),
  venue: 'CS Block & Multipurpose Auditorium, Bishop Heber College, Trichy',
  email: 'admin@bootfete.edu.in',
  phone: '0431-2770136',
  mapLink: 'https://maps.google.com/?q=Bishop+Heber+College+Trichy',
  heroImage: '/assets/hero-bootfete.webp',
  heroAlt: `Abstract frosted glass cubes, obsidian slate UI cards, and geometric code nodes for ${EVENT_NAME}`,
};

export const EVENT_META = FEST_META;

export const DEPARTMENTS = [
  'MCA',
  'M.Sc CS',
  'M.Sc Data Science',
  'B.Sc CS',
  'BCA',
  'B.Sc IT',
  'Computer Science',
  'Other',
];

export const YEARS = ['I MCA', 'II MCA', 'I M.Sc', 'II M.Sc', 'I UG', 'II UG', 'III UG'];

export const EVENT_ASSET_MAP = {
  debugging: {
    image: '/assets/event-debugging.webp',
  },
  'web design': {
    image: '/assets/event-web-design.webp',
  },
  quiz: {
    image: '/assets/event-quiz.webp',
  },
  'ai event': {
    image: '/assets/event-ai-event.webp',
  },
  'software contest': {
    image: '/assets/event-software-contest.webp',
  },
  'personality contest': {
    image: '/assets/event-personality-contest.webp',
  },
  marketing: {
    image: '/assets/event-marketing.webp',
  },
  connection: {
    image: '/assets/event-connection.webp',
  },
};

export function getEventVisual(title) {
  const key = String(title || '').split(' - ')[0].trim().toLowerCase();
  return {
      image: EVENT_ASSET_MAP[key]?.image || '/assets/hero-bootfete.webp',
      alt: `${title || EVENT_NAME} competition illustration`,
  };
}

// The same source seeds Spring. API data takes precedence over these offline defaults.
export const EVENT_SHOWCASE = program.events.map((event, index) => ({
  ...event, id: index + 1, title: `${event.title} - ${event.nickname}`,
  rounds: event.rounds.map((slot, id) => ({
    id, roundType: slot.type, roundDate: program.date, startTime: slot.start,
    endTime: slot.end, venueName: slot.venueName,
  })),
}));

export const SCHEDULE_ITEMS = EVENT_SHOWCASE.flatMap(event =>
  event.rounds.map(round => ({ ...round, eventTitle: event.title })));

export const SPONSORS = [
  { role: 'Academic Host', label: FEST_META.tagline },
  { role: 'Venue Partner', label: 'BHC Multipurpose Auditorium' },
  { role: 'Lab Infrastructure', label: 'Lab' },
  { role: 'Event Team', label: 'Event Heads' },
  { role: 'Test Platform', label: 'Proctored Code & Quiz Hub' },
];

export const GALLERY_ITEMS = [
  {
    title: EVENT_SHOWCASE[0].title,
    caption: 'Timed code diagnosis inside Lab.',
    image: '/assets/event-debugging.webp',
    alt: 'Frosted code debugger window illustration',
    tall: true,
  },
  {
    title: EVENT_SHOWCASE[1].title,
    caption: 'Responsive interfaces from prompt to screen.',
    image: '/assets/event-web-design.webp',
    alt: 'Desktop and smartphone UI wireframe illustration',
    tall: false,
  },
  {
    title: EVENT_SHOWCASE[2].title,
    caption: 'Fast CS fundamentals and buzzer showdowns.',
    image: '/assets/event-quiz.webp',
    alt: 'Trivia cards and stopwatch dial illustration',
    tall: false,
  },
  {
    title: EVENT_SHOWCASE[3].title,
    caption: 'Prompt craft and intelligent workflows.',
    image: '/assets/event-ai-event.webp',
    alt: 'Neural network nodes and frosted cards illustration',
    tall: true,
  },
  {
    title: EVENT_SHOWCASE[4].title,
    caption: 'Full-stack team prototypes in Lab.',
    image: '/assets/event-software-contest.webp',
    alt: 'Modular 3D software architecture blocks illustration',
    tall: false,
  },
  {
    title: EVENT_SHOWCASE[6].title,
    caption: 'Campaign analytics and live product pitches.',
    image: '/assets/event-marketing.webp',
    alt: '3D bar chart card and megaphone illustration',
    tall: false,
  },
];

export function formatTime12(hhmm) {
  if (!hhmm) return '';
  const [hStr, mStr] = String(hhmm).split(':');
  const h = Number(hStr);
  const ampm = h >= 12 ? 'PM' : 'AM';
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${mStr} ${ampm}`;
}

const roundDate = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC',
});

export function formatStudentRound(round) {
  if (typeof round === 'string') return round;
  if (!round) return '';
  const { roundType, date, startTime, endTime, venue, building } = round;
  const label = roundLabel(roundType);
  const day = date && Number.isFinite(Date.parse(date)) ? roundDate.format(new Date(date)) : date;
  const time = [startTime, endTime].filter(Boolean).map(formatTime12).join(' – ');
  const location = [venue, building].filter(Boolean).join(', ');
  return [label, day, time, location].filter(Boolean).join(' · ');
}
