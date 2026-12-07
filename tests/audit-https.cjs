'use strict';
const https=require('node:https'),assert=require('node:assert/strict');
const hostname='host.docker.internal',port=18443;let cookie='';
function raw(path,method='GET',body,headers={}){return new Promise((resolve,reject)=>{const options={hostname,port,path,method,rejectUnauthorized:false,headers:{...headers,...(cookie?{Cookie:cookie}:{})}};const req=https.request(options,r=>{let data='';r.setEncoding('utf8');r.on('data',x=>data+=x);r.on('end',()=>{const set=r.headers['set-cookie'];if(set?.length)cookie=set[0].split(';')[0];let json;try{json=JSON.parse(data)}catch{}resolve({status:r.statusCode,headers:r.headers,json});});});req.on('error',reject);if(body)req.write(body);req.end();});}
async function send(path,method,data,form=false){const csrf=await raw('/api/csrf');assert.equal(csrf.status,200);const payload=data===undefined?undefined:form?new URLSearchParams(data).toString():JSON.stringify(data);const headers={[csrf.json.headerName]:csrf.json.token};if(payload)headers['Content-Type']=form?'application/x-www-form-urlencoded':'application/json';return raw(path,method,payload,headers);}
function noStore(r,label){assert.match(r.headers['cache-control']||'',/no-store/i,`${label} missing no-store`);}
(async()=>{
 let r=await raw('/api/csrf');assert.equal(r.status,200);const attrs=r.headers['set-cookie']?.join(';')||'';for(const re of [/httponly/i,/samesite=lax/i,/(?:^|;)\s*secure(?:;|$)/i])assert.match(attrs,re);noStore(r,'csrf');
 r=await raw('/api/workshops');assert.equal(r.status,200);noStore(r,'workshops');
 r=await raw('/api/admin/reservations');assert.equal(r.status,401);noStore(r,'unauthenticated');
 const d=new Date();d.setUTCDate(d.getUTCDate()+4);const date=d.toISOString().slice(0,10);
 r=await send('/api/reservations/confirm','POST',{workshopId:1,date,time:'13:00',people:1,name:'TLS Audit',email:'tls@example.com'});assert.equal(r.status,200);noStore(r,'confirm');const token=r.json.draftToken;
 r=await raw('/api/reservations/draft');assert.equal(r.status,200);noStore(r,'draft');
 r=await send('/api/reservations','POST',{draftToken:token});assert.equal(r.status,201);noStore(r,'register');const id=r.json.id,version=r.json.version;
 r=await raw('/api/reservations/completed');assert.equal(r.status,200);noStore(r,'completed');
 r=await send('/api/reservations/draft','DELETE');assert.equal(r.status,204);noStore(r,'clear draft');
 r=await send('/api/admin/login','POST',{username:'InitialTestAdmin',password:'initial-test-password'},true);assert.equal(r.status,204);noStore(r,'login');
 r=await raw('/api/admin/reservations');assert.equal(r.status,200);noStore(r,'admin list');
 r=await raw(`/api/admin/reservations/${id}`);assert.equal(r.status,200);noStore(r,'admin detail');
 r=await send(`/api/admin/reservations/${id}`,'PUT',{date,time:'13:00',people:2,name:'TLS Audit',email:'tls@example.com',version});assert.equal(r.status,200);noStore(r,'admin update');
 r=await send(`/api/admin/reservations/${id}?version=${r.json.version}`,'DELETE');assert.equal(r.status,204);noStore(r,'admin delete');
 r=await send('/api/admin/logout','POST');assert.equal(r.status,204);noStore(r,'logout');
 console.log('TC-060 PASS: direct HTTPS self-signed dedicated app returned Secure, HttpOnly, SameSite=Lax; sensitive API responses no-store');
})().catch(e=>{console.error('TC-060 FAIL:',e.message);process.exitCode=1;});
