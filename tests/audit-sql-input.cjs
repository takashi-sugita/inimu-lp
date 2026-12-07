'use strict';
const assert=require('node:assert/strict');
(async()=>{ const base='http://host.docker.internal:18080';let r=await fetch(base+'/api/csrf');let cookie=r.headers.get('set-cookie').split(';')[0];let c=await r.json();
 r=await fetch(base+'/api/admin/login',{method:'POST',headers:{Cookie:cookie,[c.headerName]:c.token,'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({username:'InitialTestAdmin',password:'initial-test-password'})});assert.equal(r.status,204);cookie=(r.headers.get('set-cookie')||cookie).split(';')[0];
 for(const q of ['id=1%20OR%201%3D1','date=2020-01-01%27%20OR%201%3D1','sort=id%3BDELETE','direction=asc%20OR%201%3D1']){r=await fetch(base+'/api/admin/reservations?'+q,{headers:{Cookie:cookie}});assert.equal(r.status,400);}
 console.log('TC-052/063 invalid query inputs returned 400');
})().catch(e=>{console.error('FAIL:',e.message);process.exitCode=1;});
