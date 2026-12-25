import test from 'node:test';
import assert from 'node:assert/strict';
import { formatStudentRound } from '../../data/eventConfig.js';

test('student dashboard renders Spring round summaries as text', () => {
  const round = {
    roundType: 'PRELIMS_MAINS', date: '2027-01-20', startTime: '10:30',
    endTime: '11:45', venue: 'Lab', building: '',
  };
  assert.equal(formatStudentRound(round), 'Prelims & Mains · 20 Jan 2027 · 10:30 AM – 11:45 AM · Lab');
  assert.equal(formatStudentRound({ roundType: 'FINALS', venue: 'Multipurpose Auditorium', building: '' }), 'Mains · Multipurpose Auditorium');
  assert.equal(formatStudentRound('Schedule pending'), 'Schedule pending');
  assert.equal(formatStudentRound(null), '');
});
