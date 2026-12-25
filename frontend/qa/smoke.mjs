import {chromium,expect} from '@playwright/test';
import {createServer} from 'vite';
import {createInterface} from 'node:readline';

const input=createInterface({input:process.stdin});
const codeFor=role=>new Promise(resolve=>input.on('line',line=>{
  const [label,value]=line.split(' ');
  if (label===role) resolve(value);
}));
const code=codeFor('admin'),headCode=codeFor('head');
const origin='http://127.0.0.1:'+Number(process.argv[2]);
process.env.VITE_API_BASE_URL=origin;
const server=await createServer({server:{host:'127.0.0.1',port:5187,strictPort:true}});
let browser;
try {
  await server.listen();
  browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH || undefined});
  const page=await browser.newPage({baseURL:'http://127.0.0.1:5187'});
  const errors=[];
  page.on('pageerror',err=>errors.push(err.message));
  const visit=path=>{console.log('Visiting',path);return page.goto(path,{waitUntil:'domcontentloaded'});};
  const visible=locator=>expect(locator).toBeVisible({timeout:15000});
  await visit('/events');
  await visible(page.getByText('Web Design - WEBORA',{exact:true}));
  await visible(page.getByText('₹150 per participant · all events',{exact:true}).first());
  await page.getByText('Debugging - BUGQUEST',{exact:true}).click();
  await visible(page.getByRole('heading',{name:'Category'}));
  await visible(page.getByText('Rules have not been supplied yet.'));
  await expect(page.locator('a[href*="docs.google.com/document"]')).toHaveCount(0);
  await visit('/events');
  await page.getByRole('button',{name:'Non-Technical',exact:true}).click();
  await expect(page.locator('article')).toHaveCount(3);
  for (const width of [390,768,1440]) {
    await page.setViewportSize({width,height:860});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
  }
  await visit('/register');
  await page.getByLabel('College Name').selectOption('Bishop Heber College');
  await page.getByRole('combobox', { name: 'Shift', exact: true }).selectOption('Shift II');
  await page.getByRole('checkbox',{name:/Debugging/}).click();
  await visible(page.getByText(/Time clash with Debugging/).first());
  await page.getByRole('checkbox',{name:/Web Design/}).click();
  await page.getByRole('button',{name:/Add member/}).click();
  await page.getByRole('checkbox',{name:/Web Design/}).nth(1).click();
  for (const i of [0,1]) {
    await page.getByLabel('Full name').nth(i).fill(i ? 'Smoke Partner' : 'Smoke Lead');
    await page.getByLabel('Register number').nth(i).fill('SMOKE0'+(i+1));
    await page.getByLabel('Email',{exact:true}).nth(i).fill('smoke0'+(i+1)+'@example.org');
    await page.getByLabel('Phone',{exact:true}).nth(i).fill('987654321'+i);
  }
  await page.getByRole('button',{name:'Review registration'}).click();
  await page.getByRole('button',{name:'Submit department registration'}).click();
  await visible(page.getByRole('heading',{name:'Department registration submitted'}));
  await visit('/admin/head-access');
  await visible(page.locator('#login-username'));
  await page.locator('#login-username').fill('admin@bhc.edu.in');
  await page.getByRole('button',{name:'Send OTP',exact:true}).click();
  await page.locator('#login-otp').fill(await code);
  await page.waitForURL('**/admin');
  await visible(page.getByText('Smoke Lead').first());
  await expect(page.locator('.admin-stat')).toHaveCount(7);
  await expect(page.locator('.admin-stat.unavailable')).toHaveCount(3);
  const apiErrors=[];
  page.on('response',res=>{
    if (res.url().startsWith(origin+'/api/') && res.status()>=400) apiErrors.push([new URL(res.url()).pathname,res.status()]);
  });
  page.on('console',msg=>{if(msg.type()==='error') errors.push(msg.text().slice(0,160));});
  const links=await page.locator('aside nav a').evaluateAll(items=>items.map(a=>a.pathname));
  expect(links.length).toBeGreaterThan(12);
  for(const path of links) {
    console.log('Checking',path);
    await page.locator('aside nav a[href="'+path+'"]').click();
    await expect(page.locator('aside nav a[aria-current=page]')).toHaveAttribute('href',path);
    await visible(page.locator('main h1').first());
    await expect(page.locator('main [role=status]').filter({hasText:/Loading/})).toHaveCount(0,{timeout:35000});
    for(const width of [390,768,1280,1440]) {
      await page.setViewportSize({width,height:850});
      const overflow=await page.evaluate(()=>Math.max(document.documentElement.scrollWidth-innerWidth,
        document.querySelector('main').scrollWidth-document.querySelector('main').clientWidth));
      expect(overflow,path+' at '+width).toBeLessThanOrEqual(1);
      if(path==='/admin' && [390,1440].includes(width))
        await page.screenshot({path:'../backend/target/admin-'+width+'.png'});
    }
    if(path==='/admin/teams') {
      await page.getByLabel('Search teams').fill('Smoke Partner');
      await page.getByText('View details').first().click();
      await visible(page.getByRole('dialog').getByText('Smoke Partner'));
      await page.keyboard.press('Escape');
      await page.getByLabel('Search teams').fill('nonexistent team');
      await visible(page.getByText('No matching teams.'));
    }
    if(path==='/admin/students') {
      await page.getByLabel('Search directory').fill('SMOKE02');
      await visible(page.getByRole('row').filter({hasText:'Smoke Partner'}));
    }
    if(path==='/admin/announcements') {
      await page.getByRole('button',{name:'Send Broadcast'}).click();
      expect(await page.locator('#bc-subject').evaluate(el=>el.validity.valueMissing)).toBe(true);
    }
  }
  await page.setViewportSize({width:390,height:850});
  await page.getByLabel('Toggle workspace menu').click();
  await page.getByRole('dialog').getByText('Overview',{exact:true}).click();
  await visible(page.getByText('Smoke Lead').first());
  await page.setViewportSize({width:1440,height:850});
  expect(apiErrors).toEqual([]);
  await visit('/admin/head-access');
  await expect(page.locator('tbody tr')).toHaveCount(8,{timeout:15000});
  await page.getByRole('button',{name:'Edit Connection'}).click();
  await expect(page.locator('input[name=fullName]')).toHaveValue('Anirudh');
  await visit('/admin/retests');
  await visible(page.getByRole('heading',{name:'Retest Requests'}));
  await visit('/admin/events');
  await visible(page.getByRole('button',{name:'Edit Debugging'}));
  for (const width of [390,1440]) {
    await page.setViewportSize({width,height:740});
    const main=page.getByRole('main');
    const header=page.locator('header').first();
    const sidebar=page.locator('aside').first();
    const before=await sidebar.boundingBox();
    await main.evaluate(el=>{el.scrollTop=el.scrollHeight;});
    expect(await main.evaluate(el=>el.scrollTop)).toBeGreaterThan(0);
    expect(await page.evaluate(()=>document.documentElement.scrollHeight<=innerHeight)).toBe(true);
    const bar=await header.boundingBox();
    expect(bar.y).toBe(0);
    expect((await main.boundingBox()).y).toBeGreaterThanOrEqual(bar.height);
    expect(await sidebar.boundingBox()).toEqual(before);
    await main.evaluate(el=>{el.scrollTop=0;});
  }
  await page.getByRole('button',{name:'Edit Debugging'}).click();
  await expect(page.locator('#ev-price')).toHaveValue('150');
  await expect(page.locator('#ev-coord')).toHaveValue('K. Mohamed Amanullah');
  await visit('/admin/users');
  await visible(page.getByRole('button',{name:/Create Event Head/}));
  await visit('/admin/students');
  await visible(page.getByLabel('Search directory'));
  if(process.argv[3]==='true'){
    const head=await browser.newPage({baseURL:'http://127.0.0.1:5187'});
    head.on('pageerror',err=>errors.push(err.message));
    await head.goto('/login',{waitUntil:'domcontentloaded'});
    await head.locator('#login-username').fill(process.env.SMOKE_HEAD_EMAIL);
    await head.getByRole('button',{name:'Send OTP',exact:true}).click();
    await head.locator('#login-otp').fill(await headCode);
    await head.waitForURL('**/event-lead');
    await visible(head.getByText(/Web Design - WEBORA/).first());
    await head.goto('/event-lead/results',{waitUntil:'domcontentloaded'});
    await visible(head.getByRole('heading',{name:'Test results'}));
    await visible(head.getByRole('heading',{name:'Retest Requests'}));
    await head.goto('/event-lead/registrations',{waitUntil:'domcontentloaded'});
    await visible(head.getByRole('button',{name:/Add Manual Entry/}));
    await head.close();
  }
  expect(errors).toEqual([]);
} finally {
  input.close();
  await browser?.close();
  await server.close();
  process.stdin.unref();
}
