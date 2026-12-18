export const FEST_META = {
  name: 'BOOTFETE',
  tagline: 'Department of Master of Computer Application',
  department: 'Master of Computer Application',
  college: 'Bishop Heber College, Trichy',
  dateLabel: 'Jan 20, 2027',
  date: '20/01/2027',
  isoStart: '2027-01-20T10:30:00+05:30',
  time: '10:30 AM – 04:10 PM',
  lunchBreak: '12:30 PM – 01:30 PM',
  venue: 'CS Block & Multipurpose Auditorium, Bishop Heber College, Trichy',
  email: 'admin@bootfete.edu.in',
  phone: '0431-2770136',
  mapLink: 'https://maps.google.com/?q=Bishop+Heber+College+Trichy',
  heroImage: '/assets/hero-bootfete.webp',
  heroAlt: 'Abstract frosted glass cubes, obsidian slate UI cards, and geometric code nodes for BOOTFETE 2027',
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
    alt: 'Frosted debugger window illustration with syntax lines and mint checkmark for Debugging event',
  },
  'web design': {
    image: '/assets/event-web-design.webp',
    alt: 'Layered frosted desktop and mobile wireframe illustration for Web Design event',
  },
  quiz: {
    image: '/assets/event-quiz.webp',
    alt: 'Minimal geometric quiz cards and stopwatch dial illustration for Quiz event',
  },
  'ai event': {
    image: '/assets/event-ai-event.webp',
    alt: 'Crystalline neural network nodes and light beams illustration for AI Event',
  },
  'software contest': {
    image: '/assets/event-software-contest.webp',
    alt: 'Isometric modular software blocks connected to a code window for Software Contest',
  },
  'personality contest': {
    image: '/assets/event-personality-contest.webp',
    alt: 'Silver-slate geometric podium and microphone inside frosted ring for Personality Contest',
  },
  marketing: {
    image: '/assets/event-marketing.webp',
    alt: 'Floating analytics bar chart card and megaphone illustration for Marketing event',
  },
  connection: {
    image: '/assets/event-connection.webp',
    alt: 'Interlocking frosted puzzle nodes and bridge links illustration for Connection event',
  },
};

export function getEventVisual(title) {
  const key = String(title || '').trim().toLowerCase();
  return (
    EVENT_ASSET_MAP[key] || {
      image: '/assets/hero-bootfete.webp',
      alt: `${title || 'BOOTFETE'} competition illustration`,
    }
  );
}

export const SCHEDULE_ITEMS = [
  { event: 'Debugging', round: 'PRELIMS', time: '10:30 AM – 11:00 AM', venue: 'CS Lab 4', type: 'INDIVIDUAL' },
  { event: 'Web Design', round: 'PRELIMS', time: '10:30 AM – 11:00 AM', venue: 'CS Lab 4', type: 'TEAM' },
  { event: 'Quiz', round: 'PRELIMS', time: '10:30 AM – 11:00 AM', venue: 'CS 202', type: 'TEAM' },
  { event: 'AI Event', round: 'PRELIMS', time: '10:30 AM – 11:00 AM', venue: 'Multipurpose Auditorium', type: 'INDIVIDUAL' },
  { event: 'Debugging', round: 'FINALS', time: '11:00 AM – 12:00 PM', venue: 'CS Lab 4', type: 'INDIVIDUAL' },
  { event: 'Web Design', round: 'FINALS', time: '11:00 AM – 12:00 PM', venue: 'CS Lab 4', type: 'TEAM' },
  { event: 'Software Contest', round: 'PRELIMS', time: '12:00 PM – 12:30 PM', venue: 'CS Lab 4', type: 'TEAM' },
  { event: 'Personality Contest', round: 'PRELIMS', time: '12:00 PM – 12:30 PM', venue: 'CS 204', type: 'INDIVIDUAL' },
  { event: 'Marketing', round: 'PRELIMS', time: '12:00 PM – 12:30 PM', venue: 'CS 202', type: 'TEAM' },
  { event: 'Connection', round: 'PRELIMS', time: '12:00 PM – 12:30 PM', venue: 'CS 203', type: 'TEAM' },
  { event: 'Quiz', round: 'FINALS', time: '01:30 PM – 02:30 PM', venue: 'Multipurpose Auditorium', type: 'TEAM' },
  { event: 'Software Contest', round: 'FINALS', time: '02:30 PM – 03:20 PM', venue: 'CS Lab 4', type: 'TEAM' },
  { event: 'Personality Contest', round: 'FINALS', time: '02:30 PM – 03:20 PM', venue: 'Multipurpose Auditorium', type: 'INDIVIDUAL' },
  { event: 'Connection', round: 'FINALS', time: '02:30 PM – 03:20 PM', venue: 'GJ Block Seminar Hall', type: 'TEAM' },
  { event: 'Marketing', round: 'FINALS', time: '03:20 PM – 04:10 PM', venue: 'Multipurpose Auditorium', type: 'TEAM' },
];

export const EVENT_SHOWCASE = [
  {
    id: 1,
    title: 'Debugging',
    type: 'INDIVIDUAL',
    desc: 'Track down tricky syntax, logic, and runtime bugs under timed competition.',
    prelims: '10:30 AM – 11:00 AM · CS Lab 4',
    finals: '11:00 AM – 12:00 PM · CS Lab 4',
  },
  {
    id: 2,
    title: 'Web Design',
    type: 'TEAM',
    desc: 'Craft responsive, modern web interfaces from a live creative prompt.',
    prelims: '10:30 AM – 11:00 AM · CS Lab 4',
    finals: '11:00 AM – 12:00 PM · CS Lab 4',
  },
  {
    id: 3,
    title: 'Quiz',
    type: 'TEAM',
    desc: 'Fast-paced tech and CS fundamentals quiz with prelims and auditorium stage finals.',
    prelims: '10:30 AM – 11:00 AM · CS 202',
    finals: '01:30 PM – 02:30 PM · Multipurpose Auditorium',
  },
  {
    id: 4,
    title: 'AI Event',
    type: 'INDIVIDUAL',
    desc: 'Next-generation AI challenge combining prompt engineering and smart automation.',
    prelims: '10:30 AM – 11:00 AM · Multipurpose Auditorium',
    finals: null,
  },
  {
    id: 5,
    title: 'Software Contest',
    type: 'TEAM',
    desc: 'Build and demonstrate working software solutions to real-world problem statements.',
    prelims: '12:00 PM – 12:30 PM · CS Lab 4',
    finals: '02:30 PM – 03:20 PM · CS Lab 4',
  },
  {
    id: 6,
    title: 'Personality Contest',
    type: 'INDIVIDUAL',
    desc: 'Showcase communication, leadership, stage presence, and rapid Q&A confidence.',
    prelims: '12:00 PM – 12:30 PM · CS 204',
    finals: '02:30 PM – 03:20 PM · Multipurpose Auditorium',
  },
  {
    id: 7,
    title: 'Marketing',
    type: 'TEAM',
    desc: 'Pitch innovative tech product campaigns, branding ideas, and market strategies.',
    prelims: '12:00 PM – 12:30 PM · CS 202',
    finals: '03:20 PM – 04:10 PM · Multipurpose Auditorium',
  },
  {
    id: 8,
    title: 'Connection',
    type: 'TEAM',
    desc: 'Connect visual clues, tech terms, and lateral-thinking puzzles with your team.',
    prelims: '12:00 PM – 12:30 PM · CS 203',
    finals: '02:30 PM – 03:20 PM · GJ Block Seminar Hall',
  },
];

export const SPONSORS = [
  { role: 'Academic Host', label: FEST_META.tagline },
  { role: 'Venue Partner', label: 'BHC Multipurpose Auditorium' },
  { role: 'Lab Infrastructure', label: 'CS Lab 4 & Block' },
  { role: 'Event Team', label: 'Event Heads' },
  { role: 'Test Platform', label: 'Proctored Code & Quiz Hub' },
];

export const GALLERY_ITEMS = [
  {
    title: 'Debugging Arena',
    caption: 'Timed code diagnosis inside CS Lab 4.',
    image: '/assets/event-debugging.webp',
    alt: 'Frosted code debugger window illustration',
    tall: true,
  },
  {
    title: 'Web Design Studio',
    caption: 'Responsive interfaces from prompt to screen.',
    image: '/assets/event-web-design.webp',
    alt: 'Desktop and smartphone UI wireframe illustration',
    tall: false,
  },
  {
    title: 'Auditorium Quiz Finals',
    caption: 'Fast CS fundamentals and buzzer showdowns.',
    image: '/assets/event-quiz.webp',
    alt: 'Trivia cards and stopwatch dial illustration',
    tall: false,
  },
  {
    title: 'AI & Automation Track',
    caption: 'Prompt craft and intelligent workflows.',
    image: '/assets/event-ai-event.webp',
    alt: 'Neural network nodes and frosted cards illustration',
    tall: true,
  },
  {
    title: 'Software Architecture Track',
    caption: 'Full-stack team prototypes in CS Lab 4.',
    image: '/assets/event-software-contest.webp',
    alt: 'Modular 3D software architecture blocks illustration',
    tall: false,
  },
  {
    title: 'Marketing Strategy Floor',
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
  const label = { PRELIMS: 'Prelims', FINALS: 'Finals' }[roundType] || roundType;
  const day = date && Number.isFinite(Date.parse(date)) ? roundDate.format(new Date(date)) : date;
  const time = [startTime, endTime].filter(Boolean).map(formatTime12).join(' – ');
  const location = [venue, building].filter(Boolean).join(', ');
  return [label, day, time, location].filter(Boolean).join(' · ');
}
