import {readFileSync} from 'node:fs';
import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';

const code = readFileSync(new URL('../../backend/google-apps-script.gs', import.meta.url), 'utf8');
const values = {
  'Full Name': ['Fixture'], 'Register Number': ['TEST27'], College: ['Example'],
  Department: ['Dept'], Year: ['II'], Email: ['fixture@example.org'],
  'Phone Number': ['9000000000'], 'Events Selected': ['Quiz, Debugging'],
};

function fixture() {
  const alerts = [], requests = [], delays = [];
  const props = {
    BOOTFETE_WEBHOOK_URL: 'https://example.invalid/api/integrations/google-form',
    GOOGLE_FORM_SECRET: 'test-only', BOOTFETE_ALERT_EMAIL: 'monitor@example.invalid',
  };
  const context = vm.createContext({
    PropertiesService: {getScriptProperties: () => ({getProperty: key => props[key]})},
    MailApp: {sendEmail: (...args) => alerts.push(args)},
    Utilities: {DigestAlgorithm:{}, Charset:{}, computeDigest: () => [], base64EncodeWebSafe: () => 'same-delivery',
      sleep: ms => delays.push(ms)},
    UrlFetchApp: {fetch: (url, options) => {
      requests.push(JSON.stringify(options));
      throw Error(url + ' ' + options.payload);
    }},
  });
  vm.runInContext(code, context);
  const run = namedValues => context.onFormSubmit({namedValues, source:{getId:()=>1},
    range:{getSheet:()=>({getSheetId:()=>1}), getRow:()=>2}, values:['time']});
  return {run, alerts, requests, delays};
}

test('linked trigger reports each missing answer before network access', () => {
  for (const key of Object.keys(values)) {
    const {run, alerts, requests} = fixture();
    assert.throws(() => run({...values, [key]:[' ']}), /Missing/);
    assert.equal(alerts.length, 1);
    assert.equal(requests.length, 0);
  }
});

test('transport failure reuses one mapped submission and sends one sanitized alert', () => {
  const {run, alerts, requests, delays} = fixture();
  assert.throws(() => run(values), /delivery failed/);
  assert.equal(requests.length, 3);
  assert.equal(new Set(requests).size, 1);
  assert.deepEqual(delays, [1000, 2000]);
  assert.equal(alerts.length, 1);
  assert.doesNotMatch(JSON.stringify(alerts), /fixture@|TEST27|test-only|https:/);
  const body = JSON.parse(JSON.parse(requests[0]).payload);
  assert.deepEqual(body, {name:'Fixture',registerNo:'TEST27',college:'Example',department:'Dept',
    year:'II',email:'fixture@example.org',phone:'9000000000',teamName:'',members:[],eventTitles:['Quiz','Debugging']});
});
