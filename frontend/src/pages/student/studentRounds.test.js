import test from 'node:test';
import assert from 'node:assert/strict';
import { formatStudentRound } from '../../data/eventConfig.js';

test('student dashboard renders Spring round summaries as text', () => {
  const round = {
    roundType: 'PRELIMS', date: '2027-01-20', startTime: '10:30',
    endTime: '12:00', venue: 'CS Lab 4', building: 'CS Block',
  };
  assert.equal(formatStudentRound(round), 'Prelims · 20 Jan 2027 · 10:30 AM – 12:00 PM · CS Lab 4, CS Block');
  assert.equal(formatStudentRound({ roundType: 'FINALS', venue: 'Auditorium', building: '' }), 'Finals · Auditorium');
  assert.equal(formatStudentRound('Schedule pending'), 'Schedule pending');
  assert.equal(formatStudentRound(null), '');
});
