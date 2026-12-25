import { test, expect } from '@playwright/test';

test('department choices are independent and submitted together', async ({ page }) => {
  const events = ['Debugging', 'Marketing', 'Web Design', 'Quiz'].map((title, i) => ({
    id: i + 1, title, isOpen: true, eventType: i === 2 ? 'TEAM' : 'INDIVIDUAL',
    minTeamSize: 2, maxTeamSize: 2,
    rounds: [{ roundDate: '2027-01-20', startTime: i < 2 ? '10:00' : i === 2 ? '11:00' : '13:00',
      endTime: i < 2 ? '11:00' : i === 2 ? '12:00' : '14:00', roundType: 'PRELIMS' }],
  }));
  let payload;
  await page.route('**/api/public/events', route => route.fulfill({ json: events }));
  await page.route('**/api/public/events/*/form', route => route.fulfill({ json: { fields: [] } }));
  await page.route('**/api/public/registrations/department', route => {
    payload = route.request().postDataJSON();
    return route.fulfill({ json: [{ registrations: [{ id: 1, registrationCode: 'R123' }] }] });
  });
  await page.goto('/register');
  await expect(page.getByText('Solo or single team')).toHaveCount(0);
  const college = page.getByLabel('College Name');
  await expect(college.locator('option')).toHaveCount(147);
  await page.getByLabel('Search colleges').fill('heber');
  await college.selectOption('Bishop Heber College');
  await page.getByRole('combobox', { name: 'Shift', exact: true }).selectOption('Shift II');
  await page.getByRole('combobox', { name: 'Department', exact: true }).selectOption('Other');
  await page.getByLabel('Department name').fill('Statistics');
  const choice = name => page.getByRole('checkbox', { name: new RegExp(name) });
  await choice('Debugging').check();
  await expect(choice('Marketing')).toBeDisabled();
  await choice('Web Design').check();
  await expect(choice('Quiz')).toBeDisabled();
  await page.getByRole('button', { name: /Add member/ }).click();
  await choice('Marketing').nth(1).check();
  await choice('Web Design').nth(1).check();
  await page.getByLabel(/Event Details.*Web Design/).nth(1).fill('Partner note');
  for (const i of [0, 1]) {
    await page.getByLabel('Full name').nth(i).fill('Student ' + i);
    await page.getByLabel('Register number').nth(i).fill('REG' + i);
    await page.getByLabel('Email', { exact: true }).nth(i).fill('student' + i + '@example.org');
    await page.getByLabel('Phone', { exact: true }).nth(i).fill('987654321' + i);
  }
  await page.getByText('Review registration', { exact: true }).click();
  await page.getByText('Submit department registration', { exact: true }).click();
  await expect(page.getByText(/R123/)).toBeVisible();
  expect(payload.members.every(m => m.student.college === 'Bishop Heber College')).toBe(true);
  expect(payload.shift).toBe('Shift II');
  expect(payload.members.every(m => m.student.department === 'Statistics')).toBe(true);
  expect(payload.members[1].eventDetails).toEqual({ 3: 'Partner note' });
  expect(payload.members[0].eventDetails).toEqual({});
  expect(payload.members.map(m => m.eventIds)).toEqual([[1, 3], [2, 3]]);
});
