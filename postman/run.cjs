const newman = require('../backend/target/postman-runner/node_modules/newman');
const { BASE_URL, ADMIN_OTP, FORM_SECRET } = process.env;
if (!/^http:\/\/127\.0\.0\.1:\d+$/.test(BASE_URL)) throw Error('Loopback test profile only');
newman.run({
  collection: require('./BOOTFETE.postman_collection.json'),
  envVar: [{key:'runId',value:require('node:crypto').randomBytes(5).toString('hex')},{key:'baseUrl',value:BASE_URL},{key:'adminOtp',value:ADMIN_OTP},{key:'formSecret',value:FORM_SECRET}],
  ignoreRedirects: true,
  timeoutRequest: 10000
}, (err, summary) => {
  if (err) throw err;
  console.log('Postman results', JSON.stringify(summary.run.stats));
  for (const failure of summary.run.failures) console.error(failure.source.name, failure.error.name);
  process.exitCode = summary.run.failures.length ? 1 : 0;
});
