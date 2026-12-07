'use strict';
// Dedicated temporary server only; never print cookies, tokens or reservation bodies.
const assert = require('node:assert/strict');
const base = 'http://host.docker.internal:18080';
class Client {
  cookie = '';
  async call(path, method = 'GET', value = undefined, form = false) {
    let headers = {}; if (this.cookie) headers.Cookie = this.cookie;
    if (method !== 'GET') {
      const csrf = (await this.call('/api/csrf')).json;
      headers[csrf.headerName] = csrf.token;
      if (this.cookie) headers.Cookie = this.cookie;
    }
    let body;
    if (value !== undefined) {
      headers['Content-Type'] = form ? 'application/x-www-form-urlencoded' : 'application/json';
      body = form ? new URLSearchParams(value).toString() : JSON.stringify(value);
    }
    const r = await fetch(base + path, {method, headers, body, redirect: 'manual'});
    const set = r.headers.get('set-cookie'); if (set) this.cookie = set.split(';')[0];
    const text = await r.text(); let json; try { json = JSON.parse(text); } catch { json = null; }
    return {status:r.status, json};
  }
}
async function check(id, fn) { try { await fn(); console.log(`${id} PASS`); } catch (e) { console.log(`${id} FAIL ${e.message}`); } }
const tomorrow = new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Tokyo',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
const date = new Date(`${tomorrow}T00:00:00Z`); date.setUTCDate(date.getUTCDate()+4); const day = date.toISOString().slice(0,10);
const unique = `Audit${Date.now()}`;
const data = {workshopId:1,date:day,time:'13:00',people:2,name:unique,email:'audit@example.com'};
(async () => {
 const a=new Client(), b=new Client(), admin=new Client();
 const login=await admin.call('/api/admin/login','POST',{username:'InitialTestAdmin',password:'initial-test-password'},true); assert.equal(login.status,204);
 const first=await a.call('/api/reservations/confirm','POST',data);
 await check('TC-005-API',async()=>{assert.equal(first.status,200); const d=await a.call('/api/reservations/draft'); assert.equal(d.status,200); for(const k of Object.keys(data)) assert.equal(d.json[k],data[k]);});
 await check('TC-019-API',async()=>assert.equal((await b.call('/api/reservations/draft')).status,404));
 const modified={...data,people:3}; const second=await a.call('/api/reservations/confirm','POST',modified);
 await check('TC-018-API',async()=>{assert.equal(second.status,200);assert.notEqual(first.json.draftToken,second.json.draftToken);const d=await a.call('/api/reservations/draft');for(const k of Object.keys(modified))assert.equal(d.json[k],modified[k]);});
 await check('TC-021',async()=>{
  const before=(await admin.call('/api/admin/reservations')).json.filter(x=>x.name===unique).length;
  assert.equal((await a.call('/api/reservations','POST',{draftToken:first.json.draftToken})).status,409);
  assert.equal((await b.call('/api/reservations','POST',{draftToken:second.json.draftToken})).status,409);
  assert.equal((await admin.call('/api/admin/reservations')).json.filter(x=>x.name===unique).length,before);
 });
 const created=await a.call('/api/reservations','POST',{draftToken:second.json.draftToken});
 await check('TC-020',async()=>{assert.equal(created.status,201);assert.ok(created.json.id>0);assert.equal(created.json.version,0);const list=await admin.call(`/api/admin/reservations?id=${created.json.id}`);assert.equal(list.json.length,1);assert.equal(list.json[0].id,created.json.id);const matching=(await admin.call('/api/admin/reservations')).json.filter(x=>x.name===unique);assert.equal(matching.length,1);assert.equal(matching[0].id,created.json.id);});
 await check('TC-028-API',async()=>assert.equal((await b.call('/api/reservations/completed')).status,404));
 const concurrent=new Client(), name=unique+'C'; const draft=await concurrent.call('/api/reservations/confirm','POST',{...data,name});
 await check('TC-023',async()=>{
  const token=draft.json.draftToken; const results=await Promise.all([concurrent.call('/api/reservations','POST',{draftToken:token}),concurrent.call('/api/reservations','POST',{draftToken:token})]);
  assert.deepEqual(results.map(x=>x.status).sort(),[200,201]);assert.equal(results[0].json.id,results[1].json.id);
  const list=(await admin.call('/api/admin/reservations')).json.filter(x=>x.name===name);assert.equal(list.length,1);assert.equal(list[0].id,results[0].json.id);
 });
 await check('TC-048',async()=>{
  const id=created.json.id; for(const query of [`id=${id}`,`date=${day}`,`id=${id}&date=${day}`]) { const r=await admin.call('/api/admin/reservations?'+query);assert.equal(r.status,200);assert.ok(r.json.some(x=>x.id===id));for(const x of r.json){if(query.includes('id=')) assert.equal(x.id,id); if(query.includes('date=')) assert.equal(x.date,day);}}
  assert.deepEqual((await admin.call(`/api/admin/reservations?id=${id}&date=2001-01-01`)).json,[]);
 });
 await check('TC-051',async()=>{
  for(const sort of ['createdAt','date']) for(const dir of ['asc','desc']) {
   const r=await admin.call(`/api/admin/reservations?sort=${sort}&direction=${dir}`);assert.equal(r.status,200);
   const key=x=>sort==='date'?x.date+'T'+x.time:x.createdAt;
   for(let i=1;i<r.json.length;i++){const l=r.json[i-1],n=r.json[i];const c=key(l).localeCompare(key(n));assert.ok(dir==='asc'?c<=0:c>=0);if(c===0)assert.ok(l.id>n.id);}
  }
 });
 await check('TC-063',async()=>{
  const before=(await admin.call('/api/admin/reservations')).json;
  for(const q of ['id=1%20OR%201%3D1','date=2020-01-01%27%20OR%201%3D1','sort=id%3BDELETE','direction=asc%20OR%201%3D1']) assert.equal((await admin.call('/api/admin/reservations?'+q)).status,400);
  const after=(await admin.call('/api/admin/reservations')).json;assert.deepEqual(after,before);
 });
 await check('TC-041',async()=>{
  const id=created.json.id;const before=(await admin.call(`/api/admin/reservations/${id}`)).json;
  const common={date:day,time:'13:00',people:2,name:'Audit Updated',email:'audit@example.com',version:before.version};
  const today=tomorrow;
  for(const change of [{people:11},{date:today},{email:'bad@other.com'}]) {const r=await admin.call(`/api/admin/reservations/${id}`,'PUT',{...common,...change});assert.equal(r.status,400);assert.deepEqual((await admin.call(`/api/admin/reservations/${id}`)).json,before);}
 });
 await check('TC-042',async()=>{
  const id=created.json.id;const old=(await admin.call(`/api/admin/reservations/${id}`)).json;
  const values={date:day,time:'14:00',people:2,name:'Audit Updated',email:'audit@example.com',version:old.version};
  const updated=await admin.call(`/api/admin/reservations/${id}`,'PUT',values);assert.equal(updated.status,200);
  const stale=await admin.call(`/api/admin/reservations/${id}`,'PUT',{...values,name:'Stale Attempt'});assert.equal(stale.status,409);
  const current=await admin.call(`/api/admin/reservations/${id}`);assert.deepEqual(current.json,updated.json);
 });
 await check('TC-058-API',async()=>{
  const out=await admin.call('/api/admin/logout','POST');assert.equal(out.status,204);
  const valid=await admin.call('/api/reservations/confirm','POST',{...data,name:unique+'AfterLogout'});assert.equal(valid.status,200);
  assert.equal((await admin.call('/api/admin/reservations')).status,401);
 });
 await check('TC-061',async()=>{
  const r=await fetch(base+'/api/reservations/confirm',{method:'OPTIONS',headers:{Origin:'https://example.invalid','Access-Control-Request-Method':'POST','Access-Control-Request-Headers':'content-type,x-csrf-token'}});
  assert.ok(r.status===403 || !r.headers.get('access-control-allow-origin'));
 });
})().catch(e=>{ console.error('SETUP FAIL',e.message);process.exitCode=1; });
