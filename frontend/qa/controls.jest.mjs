import { test, expect } from '@jest/globals';
import { examRequest } from '../src/pages/admin/examRequest.js';

const form = { title:'Test', description:'', eventId:1, testMode:'LIVE', maxViolations:9 };
test('a live session uses the three-warning policy and a numeric seat limit', () => {
  expect(examRequest({...form,capacity:'8'})).toMatchObject({capacity:8,maxViolations:3,proctoringEnabled:true,active:false});
});
test('existing unrestricted sessions have no forced capacity', () => {
  expect(examRequest(form)).not.toHaveProperty('capacity');
});
