import test from 'node:test';
import assert from 'node:assert/strict';
import { createAnswerQueue } from './answerQueue.js';

test('flush preserves different questions and waits for newer edits during a write', async () => {
  const sent = [];
  /** @type {() => void} */
  let release = () => { throw new Error('Gate not initialized'); };
  const gate = new Promise(resolve => { release = () => resolve(undefined); });
  const queue = createAnswerQueue(async answer => { sent.push(answer.text); await gate; }, () => {}, assert.fail);
  queue.enqueue({questionId: 1, text: 'first'}, 500);
  queue.enqueue({questionId: 2, text: 'second'}, 500);
  const saving = queue.flush();
  queue.enqueue({questionId: 1, text: 'edited'}, 500);
  const submission = queue.flush();
  assert.deepEqual(sent, ['first']);
  release();
  await Promise.all([saving, submission]);
  assert.deepEqual(sent, ['first', 'edited', 'second']);
});

test('failed writes block submission and remain available for retry', async () => {
  let attempts = 0;
  const queue = createAnswerQueue(async () => { if (!attempts++) throw Error('offline'); }, () => {}, assert.fail);
  queue.enqueue({questionId: 3});
  assert.equal(queue.hasPending(), true);
  await assert.rejects(queue.flush(), /offline/);
  assert.equal(queue.hasPending(), true);
  await queue.flush();
  assert.equal(queue.hasPending(), false);
  assert.equal(attempts, 2);
});
