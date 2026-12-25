import { useEffect, useState } from 'react';
import { BACKEND_ORIGIN } from '../../api/client';
import { EVENT_SHOWCASE, FEST_META, SCHEDULE_ITEMS, formatTime12, roundLabel } from '../../data/eventConfig';

// Use the site's existing offline program only when a public endpoint is unavailable.
const range = r => r.time || [r.startTime, r.endTime].filter(Boolean).map(formatTime12).join(' – ');
const category = event => event.information?.category ||
  (['Marketing', 'Personality Contest', 'Connection'].includes(event.title.split(' - ')[0]) ? 'Non-Technical' : 'Technical');

export function useProgram() {
  const [events, setEvents] = useState(null);
  const [schedule, setSchedule] = useState(null);
  useEffect(() => {
    const controller = new AbortController();
    // Let the hero render without the shared client's full-page request overlay.
    async function read(path, apply) {
      try {
        const response = await fetch(BACKEND_ORIGIN + '/api/public/' + path, { signal: controller.signal });
        if (response.ok) apply(await response.json());
      } catch {
        // The bundled festival program remains visible offline.
      }
    }
    read('events', data => { if (Array.isArray(data)) setEvents(data); });
    read('schedule', data => { if (Array.isArray(data?.rounds)) setSchedule(data); });
    return () => controller.abort();
  }, []);

  const rounds = schedule?.rounds ?? (events ? events.flatMap(e =>
    (e.rounds || []).map(r => ({ ...r, eventTitle: e.title }))) : SCHEDULE_ITEMS);
  const order = new Map(EVENT_SHOWCASE.map((event, i) => [event.title, i]));
  const listings = (events ?? EVENT_SHOWCASE).map(event => {
    const slots = (event.rounds ?? rounds.filter(r => (r.eventTitle || r.event) === event.title))
      .map(r => ({ stage: r.roundType || r.round, time: range(r), venue: r.venueName || r.venue }));
    return {
      ...event, slots, category: category(event), description: event.description || event.desc,
      head: event.eventHead?.fullName || event.information?.head || 'To be announced',
      // The fallback's display IDs are not necessarily the IDs in the database.
      register: '/register?event=' + encodeURIComponent(events ? event.id : event.title),
      details: events ? '/events/' + event.id : null,
    };
  }).sort((a, b) => (order.get(a.title) ?? Infinity) - (order.get(b.title) ?? Infinity));
  return { listings, timeline: groupRounds(rounds, schedule?.lunchBreak || FEST_META.lunchBreak) };
}

function minutes(label) {
  const match = /^(\d+):(\d+)\s*(AM|PM)/i.exec(label);
  if (!match) return Infinity;
  return (Number(match[1]) % 12 + (match[3].toUpperCase() === 'PM' ? 12 : 0)) * 60 + Number(match[2]);
}

function groupRounds(rounds, lunch) {
  const groups = new Map();
  for (const r of rounds) {
    const time = range(r);
    const stage = roundLabel(r.roundType || r.round);
    const key = time + stage;
    if (!groups.has(key)) groups.set(key, { time, stage, names: [] });
    groups.get(key).names.push(r.eventTitle || r.event);
  }
  groups.set('lunch', { time: lunch, stage: 'Lunch break', names: [] });
  return [...groups.values()].sort((a, b) => minutes(a.time) - minutes(b.time));
}
