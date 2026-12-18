import { test } from 'node:test';
import assert from 'node:assert/strict';
import { registrationAnswers, selectionError } from './registrationAnswers.js';
import { examRequest } from './admin/examRequest.js';

test('only active questions are submitted and identical labels stay separate per event', () => {
  const fields = { 1: [{ label: 'Topic' }], 2: [{ label: 'Topic' }, { label: 'Notes' }] };
  const answers = { 1: { 'q:Topic': ' Science ' }, 2: { 'q:Topic': 'Film', 'q:Old': 'remove' } };
  assert.deepEqual(registrationAnswers([1, 2], fields, answers), {
    1: { Topic: 'Science' }, 2: { Topic: 'Film', Notes: '' },
  });
  assert.deepEqual(registrationAnswers([2], fields, answers), { 2: { Topic: 'Film', Notes: '' } });
});

test('event selection blocks mixed types and clashes, but allows back-to-back rounds', () => {
  const solo = (startTime, endTime) => ({
    eventType: 'INDIVIDUAL', rounds: [{ roundDate: '2027-01-20', startTime, endTime }],
  });
  const first = solo('09:00', '10:00');
  assert.match(selectionError([first], { eventType: 'TEAM' }), /separately/);
  assert.match(selectionError([first], solo('09:45', '11:00')), /Clashes with another event at 09:00/);
  assert.equal(selectionError([first], solo('10:00', '11:00')), '');
});

const live = { title: 'Final', description: '', eventId: 1, questionBankId: 3, testMode: 'LIVE',
  passingMarks: '', maxViolations: 9, proctoringEnabled: false };

test('live exams always wait for an admin and enforce three strikes', () => {
  const request = examRequest(live);
  assert.equal(request.active, false);
  assert.equal(request.passingMarks, null);
  assert.equal(request.maxViolations, 3);
  assert.equal(request.proctoringEnabled, true);
  assert.equal(request.scheduledStartAt, null);
});

test('only unscheduled practice can start on creation', () => {
  const practice = { ...live, testMode: 'PRACTICE' };
  assert.equal(examRequest(practice).active, true);
  assert.equal(examRequest(practice).proctoringEnabled,true);
  assert.equal(examRequest(practice).maxViolations,3);
  for (const mode of [practice, live]) {
    const scheduled = examRequest({ ...mode, examDate: '2027-01-20', scheduledStartTime: '13:15' });
    assert.equal(scheduled.active, false);
    assert.equal(scheduled.scheduledStartAt, '2027-01-20T13:15:00');
  }
});
