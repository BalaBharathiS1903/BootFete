export const EVENT_META = {
  name: 'BOOTFETE',
  tagline: 'National Level MCA Technical Symposium',
  department: 'Master of Computer Application',
  college: 'Bishop Heber College, Trichy',
  date: '20/01/2027',
  time: '09:00 AM – 05:00 PM',
  venue: 'CS Block, Bishop Heber College, Trichy',
  email: import.meta.env.VITE_CONTACT_EMAIL || 'mca.bootfete@bhc.edu.in',
  phone: '+91 98765 43210',
  googleFormUrl: 'https://forms.gle/wjAsALxRKRmx4yL86',
  mapLink: 'https://maps.google.com/?q=Bishop+Heber+College+Trichy'
};

export const SCHEDULE_ITEMS = [
  { time: '09:00 AM', title: 'Registration', color: 'bg-pastel-purple' },
  { time: '09:30 AM', title: 'Inauguration', color: 'bg-pastel-cyan' },
  { time: '10:00 AM', title: 'Technical Events', color: 'bg-pastel-orange' },
  { time: '12:30 PM', title: 'Lunch', color: 'bg-pastel-yellow' },
  { time: '01:30 PM', title: 'Non-Technical Events', color: 'bg-pastel-purple' },
  { time: '03:30 PM', title: 'Cultural Activities', color: 'bg-pastel-cyan' },
  { time: '04:30 PM', title: 'Prize Distribution', color: 'bg-pastel-yellow' }
];

export const ABOUT_FEATURES = [
  'Innovation and Creativity.',
  'Learning and Collaboration.',
  'Competition and Recognition.'
];

export const EVENT_SHOWCASE = [
  {
    id: 1,
    title: 'Debugging',
    category: 'Technical',
    coordinatorName: 'Dr. KMA',
    description: 'Track down tricky syntax, logic, and runtime bugs under timed competition.',
    color: 'bg-pastel-purple',
    image: 'https://images.unsplash.com/photo-1517245386807-bb43f82c33c4?auto=format&fit=crop&w=800&q=80',
    fee: 100,
    eventTime: '09:30 AM – 11:00 AM'
  },
  {
    id: 2,
    title: 'Personality Contest',
    category: 'Stage & Soft Skills',
    coordinatorName: 'Dr. TR',
    description: 'Showcase communication, leadership, stage presence, and rapid Q&A confidence.',
    color: 'bg-pastel-cyan',
    image: 'https://images.unsplash.com/photo-1523580494863-6f3031224c94?auto=format&fit=crop&w=800&q=80',
    fee: 100,
    eventTime: '10:00 AM – 12:00 PM'
  },
  {
    id: 3,
    title: 'Quiz',
    category: 'Buzzer Round',
    coordinatorName: 'Dr. AM',
    description: 'Fast-paced tech and CS fundamentals quiz with prelims and live stage finals.',
    color: 'bg-pastel-orange',
    image: 'https://images.unsplash.com/photo-1515187029135-18ee286d815b?auto=format&fit=crop&w=800&q=80',
    fee: 0,
    eventTime: '11:00 AM – 12:30 PM'
  },
  {
    id: 4,
    title: 'Marketing',
    category: 'Strategy',
    coordinatorName: 'Dr. VR',
    description: 'Pitch innovative tech product campaigns, branding ideas, and market strategies.',
    color: 'bg-pastel-yellow',
    image: 'https://images.unsplash.com/photo-1540575467063-178a50c2df87?auto=format&fit=crop&w=800&q=80',
    fee: 100,
    eventTime: '11:30 AM – 01:00 PM'
  },
  {
    id: 5,
    title: 'Software Contest',
    category: 'Programming',
    coordinatorName: 'Dr. PC',
    description: 'Build and demonstrate working software solutions to real-world problem statements.',
    color: 'bg-pastel-cyan',
    image: 'https://images.unsplash.com/photo-1504384308090-c894fdcc538d?auto=format&fit=crop&w=800&q=80',
    fee: 150,
    eventTime: '01:30 PM – 03:30 PM'
  },
  {
    id: 6,
    title: 'Web Design',
    category: 'Design',
    coordinatorName: 'Dr. AFD',
    description: 'Craft responsive, modern web interfaces from a live creative prompt.',
    color: 'bg-pastel-purple',
    image: 'https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=800&q=80',
    fee: 100,
    eventTime: '01:30 PM – 03:00 PM'
  },
  {
    id: 7,
    title: 'Connection',
    category: 'Fun & Logic',
    coordinatorName: 'Dr. MSM',
    description: 'Connect visual clues, tech terms, and lateral-thinking puzzles with your team.',
    color: 'bg-pastel-yellow',
    image: 'https://images.unsplash.com/photo-1492684223066-81342ee5ff30?auto=format&fit=crop&w=800&q=80',
    fee: 50,
    eventTime: '02:30 PM – 04:00 PM'
  },
  {
    id: 8,
    title: 'AI integrated Event (To be introduced)',
    category: 'AI Innovation',
    coordinatorName: 'Dr. ML',
    description: 'Next-generation AI challenge combining prompt engineering and smart automation.',
    color: 'bg-pastel-orange',
    image: 'https://images.unsplash.com/photo-1531482615713-2afd69097998?auto=format&fit=crop&w=800&q=80',
    fee: 150,
    eventTime: '03:00 PM – 04:30 PM'
  }
];

export const SPONSORS = [
  { role: 'Title Sponsor', label: 'Title Partner Slot' },
  { role: 'Gold Sponsor', label: 'Gold Partner Slot' },
  { role: 'Silver Sponsor', label: 'Silver Partner Slot' },
  { role: 'Event Partner', label: 'Event Partner Slot' },
  { role: 'Technology Partner', label: 'Tech Partner Slot' }
];

export const HIGHLIGHTS = [
  'Exciting Technical Events',
  'Expert Sessions',
  'Innovation Showcase',
  'Interactive Workshops',
  'Networking Opportunities',
  'Exciting Prizes'
];

export const HIGHLIGHT_PILLARS = [
  { num: '01', title: 'Learn Something New.', desc: 'Gain hands-on exposure from live challenges and peer demos.' },
  { num: '02', title: 'Showcase Your Talent.', desc: 'Compete on stage and earn recognition across campuses.' },
  { num: '03', title: 'Connect With Innovators.', desc: 'Collaborate with fellow MCA & CS students and alumni.' }
];

export const GALLERY_ITEMS = [
  {
    title: 'Hackathon Sprint',
    caption: 'Students collaborating during the 24-hour coding & prototype round',
    image: 'https://images.unsplash.com/photo-1504384308090-c894fdcc538d?auto=format&fit=crop&w=900&q=80',
    tall: true
  },
  {
    title: 'Technical Conference',
    caption: 'Keynote and technical paper presentations in the auditorium',
    image: 'https://images.unsplash.com/photo-1540575467063-178a50c2df87?auto=format&fit=crop&w=900&q=80',
    tall: false
  },
  {
    title: 'Project Exhibition',
    caption: 'Live student project demos at CS Block',
    image: 'https://images.unsplash.com/photo-1531482615713-2afd69097998?auto=format&fit=crop&w=900&q=80',
    tall: false
  },
  {
    title: 'Cultural Celebration',
    caption: 'Stage lights and cultural performances during the evening session',
    image: 'https://images.unsplash.com/photo-1492684223066-81342ee5ff30?auto=format&fit=crop&w=900&q=80',
    tall: true
  },
  {
    title: 'Team Collaboration',
    caption: 'Cross-college teams brainstorming UI/UX solutions',
    image: 'https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=900&q=80',
    tall: false
  },
  {
    title: 'Campus & Award Ceremony',
    caption: 'Celebrating winners at Bishop Heber College, Trichy',
    image: 'https://images.unsplash.com/photo-1523580494863-6f3031224c94?auto=format&fit=crop&w=900&q=80',
    tall: false
  }
];

export const REVIEWS = [
  {
    name: 'Sneha V. (Sample)',
    designation: "M.Sc CS · St. Joseph's College, Trichy",
    quote: 'Smooth check-in, super sharp problem statements, and the CS Block labs were well organized.',
    color: 'bg-pastel-purple',
    avatar: 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?auto=format&fit=crop&w=160&q=80',
    tilt: -3
  },
  {
    name: 'Mohammed A. (Sample)',
    designation: 'MCA · NIT Trichy',
    quote: 'The UI/UX Design Jam felt like a real product sprint. Loved the instant email pass!',
    color: 'bg-pastel-yellow',
    avatar: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?auto=format&fit=crop&w=160&q=80',
    tilt: 2.5
  },
  {
    name: 'Kaviya R. (Sample)',
    designation: 'B.Sc CS · Bharathidasan University',
    quote: 'Best MCA symposium we attended. Tech Quiz buzzer rounds kept the whole auditorium electric.',
    color: 'bg-pastel-cyan',
    avatar: 'https://images.unsplash.com/photo-1438761681033-6461ffad8d80?auto=format&fit=crop&w=160&q=80',
    tilt: -2
  },
  {
    name: 'Praveen S. (Sample)',
    designation: 'II MCA · Bishop Heber College',
    quote: 'Zero chaos during registration and quick results. Already hyped for BOOTFETE 2027!',
    color: 'bg-pastel-purple',
    avatar: 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&w=160&q=80',
    tilt: 3
  }
];

export const VIDEO_EXPERIENCE = {
  title: 'Experience BOOTFETE 2027',
  description: 'A glimpse into campus collaboration, technical demos, and stage highlights at Bishop Heber College.',
  poster: 'https://images.unsplash.com/photo-1515187029135-18ee286d815b?auto=format&fit=crop&w=1400&q=80',
  videoUrl: 'https://assets.mixkit.co/videos/preview/mixkit-group-of-students-working-on-a-laptop-41645-large.mp4'
};
