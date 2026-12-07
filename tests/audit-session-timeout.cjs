'use strict';
// No session cookie or token is printed. Uses only the dedicated app on port 18080.
const assert=require('node:assert/strict');
const base='http://host.docker.internal:18080';
let cookie='';
async function request(path,method='GET',data,form=false){
 const headers={};if(cookie)headers.Cookie=cookie;
 if(method!=='GET') {const c=await request('/api/csrf');headers[c.json.headerName]=c.json.token;if(cookie)headers.Cookie=cookie;}
 let body;if(data!==undefined){headers['Content-Type']=form?'application/x-www-form-urlencoded':'application/json';body=form?new URLSearchParams(data).toString():JSON.stringify(data);}
 const r=await fetch(base+path,{method,headers,body});const set=r.headers.get('set-cookie');if(set)cookie=set.split(';')[0];const text=await r.text();let json;try{json=JSON.parse(text);}catch{}return {status:r.status,json};
}
(async()=>{
 assert.equal((await request('/api/admin/login','POST',{username:'InitialTestAdmin',password:'initial-test-password'},true)).status,204);
 const d=new Date();d.setUTCDate(d.getUTCDate()+3);const date=d.toISOString().slice(0,10);
 assert.equal((await request('/api/reservations/confirm','POST',{workshopId:1,date,time:'13:00',people:1,name:'Session Audit',email:'session@example.com'})).status,200);
 assert.equal((await request('/api/admin/reservations')).status,200);assert.equal((await request('/api/reservations/draft')).status,200);
 const oldCookie=cookie;const start=Date.now();console.log('TC-059 idle interval started; expected at least 30 minutes');
 while(Date.now()-start<1810000) await new Promise(r=>setTimeout(r,Math.min(60000,1810000-(Date.now()-start))));
 // Always send the original cookie to both endpoints, regardless of response cookies.
 const a=await fetch(base+'/api/admin/reservations',{headers:{Cookie:oldCookie}});
 const b=await fetch(base+'/api/reservations/draft',{headers:{Cookie:oldCookie}});
 console.log(`TC-059 idle_seconds=${Math.floor((Date.now()-start)/1000)} admin_status=${a.status} draft_status=${b.status}`);
 assert.equal(a.status,401);assert.equal(b.status,404);console.log('TC-059 PASS: original authenticated session and draft expired');
})().catch(e=>{console.error('TC-059 FAIL:',e.message);process.exitCode=1;});
