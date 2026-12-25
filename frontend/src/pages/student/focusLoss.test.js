import test from 'node:test';
import assert from 'node:assert/strict';
import { createFocusLossGate } from './focusLoss.js';

test('blur and hidden are one incident until the exam is visible and focused', () => {
  const gate = createFocusLossGate();
  assert.equal(gate.leave(), true);
  assert.equal(gate.leave(), false);
  gate.resume(true, false);
  assert.equal(gate.leave(), false);
  gate.resume(false, true);
  assert.equal(gate.leave(), false);
  gate.resume(true, true);
  assert.equal(gate.leave(), true);
});
