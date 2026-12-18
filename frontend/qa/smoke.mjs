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
  await visible(page.getByText('Web Design',{exact:true}));
  await visible(page.getByText('₹150',{exact:true}).first());
  await page.getByRole('button',{name:'Non-Technical',exact:true}).click();
  await expect(page.locator('article')).toHaveCount(3);
  for (const width of [390,768,1440]) {
    await page.setViewportSize({width,height:860});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBe(true);
  }
  await visit('/register');
  await page.getByRole('button',{name:/Debugging/}).click();
  await visible(page.getByText(/Clashes with Debugging/).first());
  await visit('/admin/head-access');
  await visible(page.locator('#login-username'));
  await page.locator('#login-username').fill('admin');
  await page.locator('#login-otp').fill(await code);
  await page.getByRole('button',{name:/Verify & sign in/}).click();
  await page.waitForURL('**/admin');
  await visit('/admin/head-access');
  await expect(page.locator('tbody tr')).toHaveCount(8,{timeout:15000});
  await page.getByRole('button',{name:'Edit Connection'}).click();
  await expect(page.locator('input[name=fullName]')).toHaveValue('Anirudh');
  await visit('/admin/retests');
  await visible(page.getByRole('heading',{name:'Retest Requests'}));
  await visit('/admin/events');
  await visible(page.getByRole('button',{name:'Edit Debugging'}));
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
    await head.locator('#login-username').fill('joash_2027');
    await head.locator('#login-otp').fill(await headCode);
    await head.getByRole('button',{name:/Verify & sign in/}).click();
    await head.waitForURL('**/event-lead');
    await visible(head.getByText(/Web Design ·|Web Design —/).first());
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
