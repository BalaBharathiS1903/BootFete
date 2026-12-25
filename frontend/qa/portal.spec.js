import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';
const api = 'http://127.0.0.1:18027/api';
const uid = randomUUID().replaceAll('-','').slice(0,10);

// This suite uses an isolated server and a loopback Mailpit inbox.
const mailbox=process.env.MAILPIT_URL || 'http://127.0.0.1:8025/api/v1';
let adminState;
async function codeFor(request,email,page) {
  const latest=async()=>{
    const {messages}=await (await request.get(mailbox+'/messages?limit=50')).json();
    return messages.find(m=>m.Subject.includes('BOOTFETE 2027 login code') &&
      m.To.some(t=>t.Address.toLowerCase()===email.toLowerCase()))?.ID;
  };
  const previous=await latest();
  if (page) {
    await page.locator('#login-username').fill(email);
    await page.getByRole('button', { name: 'Send OTP', exact: true }).click();
    await expect(page.locator('#login-otp')).toBeFocused();
  } else {
    expect((await request.post(api+'/auth/send-otp',{data:{email}})).ok()).toBeTruthy();
  }
  let id;
  await expect.poll(async()=>Boolean((id=await latest()) && id!==previous)).toBe(true);
  const message=await (await request.get(mailbox+'/message/'+id)).json();
  return message.Text.match(/Your OTP: ([0-9]{6})/)[1];
}

async function adminLogin(page,request) {
  if (adminState) {
    await page.addInitScript(entries=>{
      if (location.origin==='http://127.0.0.1:5187')
        for(const {name,value} of entries) localStorage.setItem(name,value);
    },adminState);
    await page.goto('/admin');
  } else {
    if (!process.env.ADMIN_EMAIL) throw Error('Specify the isolated admin inbox in ADMIN_EMAIL');
    await page.goto('/admin/login');
    await page.locator('#login-otp').fill(await codeFor(request,process.env.ADMIN_EMAIL,page));
    await page.waitForURL('**/admin');
    adminState=(await page.context().storageState()).origins[0].localStorage;
  }
  await expect(page.locator('.admin-content h1')).toHaveText('BOOTFETE2K27 Admin Overview');
  return adminState.find(entry=>entry.name==='bootfete_token').value;
}

test('public sources, responsive branding, and request state', async ({page,request}) => {
  const response = await request.get(api+'/public/events');
  expect(response.ok()).toBeTruthy();
  const events = await response.json();
  expect(events).toHaveLength(8);
  for (const event of events) {
    expect(event.information.documentUrl).toBeUndefined();
    expect(event.information.originalUrl).toBeUndefined();
    expect(event.information.review).toBeUndefined();
    expect(event.staffCoordinator).toBeFalsy();
    if (!['Debugging - BUGQUEST','AI Event - GENIX'].includes(event.title)) expect(event.information.rules.length).toBeGreaterThan(10);
  }
  for (const event of events) {
    await page.goto('/events/'+event.id,{waitUntil:'domcontentloaded'});
    await expect(page.getByRole('heading',{name:'Rules and regulations'})).toBeVisible();
    await expect(page.getByRole('heading',{name:'Category'})).toBeVisible();
    await expect(page.locator('a[href*="docs.google.com/document"]')).toHaveCount(0);
    if (event.staffCoordinatorName) await expect(page.getByText(event.staffCoordinatorName,{exact:true}).first()).toBeVisible();
    if (event.title==='AI Event - GENIX') await expect(page.getByText('Rules have not been supplied yet.')).toBeVisible();
  }
  for (const path of ['/login','/register','/admin/login']) {
    await page.goto(path,{waitUntil:'domcontentloaded'});
    await expect(page.locator('header img[src="/assets/mca.jpg"]')).toBeVisible();
  }
  const quiz = events.find(e => e.title==='Quiz - QUBIX');
  await page.route('**/api/public/events/'+quiz.id, async route => {
    await new Promise(resolve => setTimeout(resolve,900));
    await route.continue();
  });
  await page.goto('/events/'+quiz.id,{waitUntil:'domcontentloaded'});
  await expect(page.locator('[role=status] img[src="/assets/crest.jpg"]').first()).toBeVisible();
  await expect(page.getByText(quiz.eventHead?.fullName || quiz.information.head,{exact:true}).first()).toBeVisible();
  await expect(page.getByText(/tie-breaker/)).toBeVisible();
  for (const width of [390,768,1440]) {
    await page.setViewportSize({width,height:880});
    await expect(page.locator('header img[src="/assets/mca.jpg"]')).toBeVisible();
    await expect(page.locator('footer a[href="tel:04312770136"]')).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBeTruthy();
  }
});

test('admin changes persist through Spring and MySQL', async ({page,request}) => {
  page.on('dialog',d => d.accept());
  await adminLogin(page,request);
  await expect(page.locator('img[src="/assets/mca.jpg"]:visible').first()).toBeVisible();
  const modal = page.getByRole('dialog');
  const row = page.getByRole('row').filter({hasText:uid});
  const events = await (await request.get(api+'/public/events')).json();
  const ev = events.find(e => e.title==='Debugging - BUGQUEST');
  const registration = await request.post(api+'/public/registrations',{data:{name:'QA '+uid,registerNo:uid,
    email:uid+'@example.test',phone:'9000000000',college:'Test college',department:'MCA',year:'II',eventIds:[ev.id]}});
  expect(registration.status()).toBe(201);
  await page.goto('/admin/students',{waitUntil:'domcontentloaded'});
  await page.getByLabel('Search directory').fill(uid);
  await row.getByRole('button',{name:'Edit'}).click();
  await modal.getByLabel('Department').fill('Computing');
  await modal.getByRole('button',{name:'Save changes'}).click();
  await expect(row).toContainText('Computing');
  await page.reload({waitUntil:'domcontentloaded'});
  await page.getByLabel('Search directory').fill(uid);
  await expect(row).toContainText('Computing');
  const csv = page.waitForEvent('download');
  await page.getByRole('button',{name:'Export CSV'}).click();
  const file = await csv;
  expect(file.suggestedFilename()).toBe('students.csv');
  expect(await file.failure()).toBeNull();
  await page.goto('/admin/events',{waitUntil:'domcontentloaded'});
  await page.getByRole('button',{name:'Edit Debugging'}).click();
  await expect(modal.locator('#ev-price')).toHaveAttribute('readonly','');
  await modal.getByLabel('Rules and regulations').fill(ev.information.rules+'\nQA rule '+uid);
  await modal.locator('#ev-coord').fill('QA adviser '+uid);
  await modal.getByRole('button',{name:/Save Event/}).click();
  await expect(modal).toHaveCount(0);
  await page.goto('/events/'+ev.id,{waitUntil:'domcontentloaded'});
  await expect(page.getByText('₹150 per participant · all events')).toBeVisible();
  for (const word of ['rule','adviser']) await expect(page.getByText('QA '+word+' '+uid,{exact:true})).toBeVisible();
});
test('account edits, three strikes, review and replacement attempt', async ({page,request,browser}) => {
  test.setTimeout(150000);
  const headers = {Authorization:'Bearer '+await adminLogin(page,request)};
  const call = async (path,data,method='POST') => {
    const r = await request.fetch(api+path,{headers,method,data});
    if (!r.ok()) throw Error(path+' returned '+r.status());
    return r.status()===204 ? null : r.json();
  };
  page.on('dialog',d => d.accept());
  const roleName = 'staff'+uid;
  await call('/admin/users',{fullName:roleName,email:roleName+'@example.test',username:roleName,role:'EVENT_HEAD'});
  await page.goto('/admin/users',{waitUntil:'domcontentloaded'});
  await page.getByLabel('Search accounts').fill(roleName);
  const row = page.getByRole('row').filter({hasText:roleName});
  await row.getByRole('button',{name:'Edit'}).click();
  const modal = page.getByRole('dialog');
  await modal.locator('[name=fullName]').fill('Updated '+roleName);
  await modal.getByRole('button',{name:'Save changes'}).click();
  await expect(row).toContainText('EVENT_HEAD');
  await page.reload({waitUntil:'domcontentloaded'});
  await page.getByLabel('Search accounts').fill(roleName);
  await expect(row).toContainText('Updated '+roleName);

  await row.getByRole('button',{name:'Delete',exact:true}).click();
  await row.getByRole('button',{name:'Activate',exact:true}).click();
  await expect(row.getByRole('button',{name:'Delete',exact:true})).toBeVisible();
  const eventId = (await call('/public/events',undefined,'GET')).find(e => e.title==='Debugging - BUGQUEST').id;
  const email = 'review'+uid+'@example.test';
  const result = await call('/public/registrations',{eventIds:[eventId],name:'Review '+uid,registerNo:'R'+uid,
    email,phone:'9000000001',year:'I MCA',college:'Test college',department:'MCA'});
  await call('/admin/registrations/'+result.registrations[0].id+'/override',{targetStatus:'CONFIRMED',reason:'Verify exam workflow'},'PATCH');
  const bank = await call('/admin/question-banks',{eventId,title:'Review '+uid});
  await call('/admin/question-banks/'+bank.id+'/questions',{questionText:'Select a letter',questionType:'MCQ',
    optionA:'A',optionB:'B',optionC:'C',optionD:'D',correctOption:'A',marks:2});
  await call('/admin/question-banks/'+bank.id+'/approve',{remarks:'Ready'},'PATCH');
  async function session(title) {
    const t = await call('/admin/tests',{eventId,title,questionBankId:bank.id,testMode:'LIVE',capacity:1});
    await call('/admin/tests/'+t.id+'/start');
    return t;
  }
  const first = await session('First '+uid);
  const next = await session('Second '+uid);
  const student = await browser.newPage({baseURL:'http://127.0.0.1:5187'});
  await student.goto('/login',{waitUntil:'domcontentloaded'});
  await student.locator('#login-otp').fill(await codeFor(request,email,student));
  const card = (p,title) => p.locator('div.shadow-soft.relative').filter({has:p.getByText(title,{exact:true})}).last();
  await card(student,first.title).getByText('Start / Resume Test').click();
  await expect(student.getByRole('heading',{name:first.title,level:1})).toBeVisible();
  for (let i=1;i<=3;i++) {
    if(i>1) await student.waitForTimeout(1050); // Distinct interactions outside the UI debounce.
    const response = student.waitForResponse(r => r.url().endsWith('/violations'),{timeout:12000});
    await student.getByRole('heading',{name:first.title,level:1}).click({button:'right'});
    expect((await (await response).json()).violationCount).toBe(i);
    if (i<3) await expect(student.getByText('Warning '+i+' of 2',{exact:false})).toBeVisible();
  }
  await expect(student.getByText('Attempt terminated for review',{exact:true})).toBeVisible();
  await page.goto('/admin/tests',{waitUntil:'domcontentloaded'});
  await card(page,first.title).getByText('Live Monitor').click();
  await modal.getByText(/Review attempt #/).click();
  await modal.getByRole('combobox',{name:'Decision',exact:true}).selectOption('REASSIGN');
  await modal.locator('[name=destination]').selectOption(String(next.id));
  await modal.getByLabel('Explanation').fill('Second sitting approved');
  await modal.getByText('Record decision').click();
  await expect(modal.getByText(/Decision saved/)).toBeVisible();
  // A reservation must protect the only seat even before the reassigned student joins.
  const peerEmail = 'peer'+uid+'@example.test';
  const peer = await call('/public/registrations',{eventIds:[eventId],name:'Peer '+uid,registerNo:'P'+uid,
    email:peerEmail,phone:'9000000002',year:'I MCA',college:'Test college',department:'MCA'});
  await call('/admin/registrations/'+peer.registrations[0].id+'/override',{targetStatus:'CONFIRMED',reason:'Capacity check'},'PATCH');
  const peerUser = (await call('/admin/users',undefined,'GET')).find(u => u.email===peerEmail);
  const login = await request.post(api+'/auth/login',{data:{username:peerUser.username,otp:await codeFor(request,peerEmail)}});
  expect(login.ok()).toBeTruthy();
  const peerHeaders = {Authorization:'Bearer '+(await login.json()).token};
  const blocked = await request.post(api+'/student/tests/'+next.id+'/start',{headers:peerHeaders});
  expect(blocked.status()).toBe(409);
  expect(await blocked.text()).toMatch(/capacity/i);
  expect((await request.get(api+'/admin/students',{headers:peerHeaders})).status()).toBe(403);
  expect((await request.put(api+'/admin/users/'+peerUser.id,{headers:peerHeaders,data:{role:'ADMIN'}})).status()).toBe(403);
  await student.goto('/student/dashboard',{waitUntil:'domcontentloaded'});
  await card(student,next.title).getByText('Start / Resume Test').click();
  await expect(student.getByRole('heading',{name:next.title,level:1})).toBeVisible();
  const old = (await call('/admin/tests/'+first.id+'/live-monitor',undefined,'GET')).attempts[0];
  expect(old.recentViolations.length).toBe(3);
  expect(old.reviewStatus).toBe('REASSIGNED');
  expect(old.decisions[0].replacement).not.toBe('—');
  await student.close();
});

test('event head signs in on mobile with the six-digit email code', async ({ page, request }) => {
  test.skip(!process.env.HEAD_EMAIL, 'Needs an isolated event head account');
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto('/login');
  const code = await codeFor(request, process.env.HEAD_EMAIL, page);
  await expect(page.locator('[data-slot=input-otp-slot]')).toHaveCount(6);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(360);
  await page.locator('#login-otp').fill(code);
  await page.waitForURL('**/event-lead');
  await expect(page.getByText(/ - [A-Z]+/).first()).toBeVisible();
});
