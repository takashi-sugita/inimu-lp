'use strict';
const assert=require('node:assert/strict');
(async()=>{
 const base='http://host.docker.internal:18082'; let r=await fetch(base+'/api/csrf');let cookie=r.headers.get('set-cookie').split(';')[0];let csrf=await r.json();
 r=await fetch(base+'/api/admin/login',{method:'POST',headers:{Cookie:cookie,[csrf.headerName]:csrf.token,'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({username:'InitialTestAdmin',password:'initial-test-password'})});
 assert.equal(r.status,204);cookie=(r.headers.get('set-cookie')||cookie).split(';')[0];
 r=await fetch(base+'/api/admin/reservations',{headers:{Cookie:cookie}});assert.equal(r.status,200);const items=await r.json();assert.equal(items.length,5);
 let tie=false;for(let i=1;i<items.length;i++){assert.ok(items[i-1].createdAt>=items[i].createdAt);if(items[i-1].createdAt===items[i].createdAt){tie=true;assert.ok(items[i-1].id>items[i].id);}}
 assert.ok(tie,'no same-time records');console.log('TC-036 PASS: initial five records, default createdAt descending and tied ID descending');
})().catch(e=>{console.error('TC-036 FAIL:',e.message);process.exitCode=1;});
