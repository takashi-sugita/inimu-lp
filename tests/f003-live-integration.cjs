'use strict';
// 模擬DOMで実際のボタン処理を実行し、HTTP先は専用アプリ・専用MySQLを使う。
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const sampleApi = require('../js/sample-generator.js');
const base = 'http://browser-app:8080';

function client() {
  let cookie = '';
  return async (path, options = {}) => {
    const response = await fetch(base + path, {...options, headers: {...options.headers, ...(cookie ? {Cookie: cookie} : {})}, redirect: 'manual'});
    const setCookie = response.headers.get('set-cookie');
    if (setCookie) cookie = setCookie.split(';')[0];
    return response;
  };
}
async function json(response) { assert.equal(response.status, 200); return response.json(); }
async function csrf(clientRequest) { return json(await clientRequest('/api/csrf')); }
async function submit(clientRequest, path, token, body, contentType) {
  return clientRequest(path, {method:'POST', headers:{[token.headerName]:token.token, 'Content-Type':contentType}, body});
}
function element() { return {value:'', hidden:false, disabled:false, validity:{valid:true}, events:{}, addEventListener(type, fn){this.events[type]=fn;}, focus(){}}; }

(async () => {
  const general = client(), admin = client();
  const tomorrow = sampleApi.jstDate(1);
  const token = await csrf(general);
  const draftResponse = await submit(general, '/api/reservations/confirm', token,
    JSON.stringify({workshopId:1,date:tomorrow,time:'13:00',people:2,name:'Sample Original',email:'before@example.com'}), 'application/json');
  assert.equal(draftResponse.status, 200);
  const beforeDraft = await json(await general('/api/reservations/draft'));
  const adminToken = await csrf(admin);
  const login = await submit(admin, '/api/admin/login', adminToken, 'username=InitialTestAdmin&password=initial-test-password', 'application/x-www-form-urlencoded');
  assert.equal(login.status, 204);
  const beforeRows = await json(await admin('/api/admin/reservations'));

  const names = ['date','time','people','name','email'];
  const inputs = Object.fromEntries(names.map(name => [name,element()]));
  const button=element(), submitButton=element(), error=element(), retry=element(), plan=element();
  const form={elements:inputs, events:{}, querySelector:()=>submitButton, querySelectorAll:()=>Object.values(inputs), addEventListener(type,fn){this.events[type]=fn;}};
  const nodes={'#booking':form,'#sample':button,'#error':error,'#booking-retry':retry,'#booking-plan':plan};
  for (const name of names) nodes[`#${name}-error`] = element();
  const calls=[];
  const context={document:{querySelector:key=>nodes[key]||null,querySelectorAll:()=>[]},
    fetch:async (path,options)=>{calls.push({path,options});return general(path,options);}, InimuSample:sampleApi,location:{href:''}};
  vm.runInNewContext(fs.readFileSync('js/main.js','utf8'),context);
  for (let i=0; i<200 && (button.disabled || calls.length<2); i++) await new Promise(resolve=>setTimeout(resolve,20));
  assert.equal(button.disabled,false);
  assert.equal(inputs.name.value,beforeDraft.name);
  const callsBeforeClick=calls.length;
  button.events.click();
  assert.equal(calls.length,callsBeforeClick,'sample click must not send HTTP requests');
  assert.notEqual(inputs.email.value,beforeDraft.email);
  assert.equal(context.location.href,'');

  const afterDraft = await json(await general('/api/reservations/draft'));
  const afterRows = await json(await admin('/api/admin/reservations'));
  assert.deepEqual(afterDraft,beforeDraft,'sample click must not alter the server draft');
  assert.deepEqual(afterRows,beforeRows,'sample click must not insert or change DB reservations');
  process.stdout.write(`PASS F003-10: reservation API results unchanged (${beforeRows.length} rows)\n`);
  process.stdout.write('PASS F003-19: server session draft including token unchanged\n');
})().catch(error=>{console.error(error);process.exitCode=1;});
