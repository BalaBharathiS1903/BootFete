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

test('team and solo selections share the same event limit and time checks', () => {
  const solo = (startTime, endTime) => ({
    eventType: 'INDIVIDUAL', rounds: [{ roundDate: '2027-01-20', startTime, endTime }],
  });
  const first = { ...solo('10:30', '11:45:00'), id: 1, title: 'Debugging - BUGQUEST' };
  const team = { ...solo('11:45', '13:00'), id: 2, eventType: 'TEAM' };
  assert.equal(selectionError([first], team), '');
  assert.equal(selectionError([], first, [team]), '');
  assert.equal(selectionError([], team, [team]), 'Already registered for this event');
  assert.equal(selectionError([first], { id: 3 }, [team]), 'Maximum 2 events allowed');
  assert.equal(selectionError([first], solo('11:44:59', '13:00')), 'Time clash with Debugging - BUGQUEST (10:30-11:45)');
  assert.equal(selectionError([first], solo('11:45', '13:00')), '');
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

test('the published program has eleven slots and exactly the expected conflicts', async () => {
  const { EVENT_SHOWCASE, FEST_META } = await import('../data/eventConfig.js');
  assert.equal(FEST_META.time, '10:30 AM – 4:15 PM');
  assert.equal(FEST_META.lunchBreak, '1:00 PM – 2:00 PM');
  assert.equal(EVENT_SHOWCASE.flatMap(e => e.rounds).length, 11);
  const groups = [
    ['BUGQUEST', 'CODEFLUX', 'ADSPARK'],
    ['WEBORA', 'GENIX', 'QUBIX', 'PERSONIA'],
    ['QUBIX', 'LINKTRON'],
  ];
  for (const a of EVENT_SHOWCASE) {
    assert.ok(a.title.endsWith(' - ' + a.nickname));
    for (const b of EVENT_SHOWCASE.filter(e => e.id !== a.id)) {
      const clash = groups.some(g => g.includes(a.nickname) && g.includes(b.nickname));
      assert.equal(Boolean(selectionError([a], b)), clash, a.title + ' / ' + b.title);
    }
  }
});
