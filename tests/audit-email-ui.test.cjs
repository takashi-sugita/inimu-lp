'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
function element() { return {value:'',hidden:false,disabled:false,validity:{valid:true},events:{},dataset:{},addEventListener(k,f){this.events[k]=f;},focus(){},setAttribute(){},appendChild(){},replaceChildren(){}}; }
function response(status, body) { return {status, ok:status>=200 && status<300,json:async()=>body}; }
test('general form with valid native flag submits 65 local characters and displays server rejection',async()=>{
 const names=['date','time','people','name','email']; const inputs=Object.fromEntries(names.map(n=>[n,element()]));
 Object.assign(inputs.date,{value:'2099-01-01'});inputs.time.value='13:00';inputs.people.value='1';inputs.name.value='Audit';inputs.email.value='a'.repeat(65)+'@example.com';
 const submit=element(),sample=element(),error=element(),retry=element(),plan=element();
 const form={elements:inputs,events:{},querySelector:()=>submit,querySelectorAll:()=>Object.values(inputs),addEventListener(k,f){this.events[k]=f;}};
 const nodes={'#booking':form,'#booking-retry':retry,'#sample':sample,'#error':error,'#booking-plan':plan};for(const n of names)nodes[`#${n}-error`]=element();
 const calls=[]; const context={document:{querySelector:k=>nodes[k]||null,querySelectorAll:()=>[]},location:{href:''},InimuSample:{jstDate:()=> '2090-01-01'},fetch:async(path,opts)=>{calls.push(path);if(path.endsWith('/draft'))return response(404,{});if(path==='/api/csrf')return response(200,{headerName:'X-CSRF-TOKEN',token:'mock'});if(path.endsWith('/confirm'))return response(400,{message:'invalid',fieldErrors:{email:'invalid email'}});return response(200,[{id:1,name:'Audit',durationMinutes:60}]);}};
 vm.runInNewContext(fs.readFileSync('js/main.js','utf8'),context);await new Promise(r=>setImmediate(r));await form.events.submit({preventDefault(){}});
 assert.ok(calls.includes('/api/reservations/confirm'));assert.equal(nodes['#email-error'].textContent,'invalid email');assert.equal(context.location.href,'');
});
test('admin form with valid native flag submits 65 local characters and displays server rejection',async()=>{
 const nodes={};for(const n of ['error','list-view','detail-view','edit-view','retry','back-list','logout','edit-form','edit-id','edit-workshop','cancel-edit','date-error','time-error','people-error','name-error','email-error'])nodes['#'+n]=element();
 const form=nodes['#edit-form'],button=element();form.elements=Object.fromEntries(['date','time','people','name','email'].map(n=>[n,element()]));form.querySelector=()=>button;
 const calls=[];const record={id:4,workshopName:'Audit',date:'2099-01-01',time:'13:00',people:1,name:'Audit',email:'demo@example.com',version:0};
 const context={document:{body:{dataset:{adminPage:'reservations'}},querySelector:k=>nodes[k]||null},location:{pathname:'/admin/reservations/4/edit',href:''},URLSearchParams,TextEncoder,Intl,Date,window:{confirm:()=>false},fetch:async(path,opts={})=>{calls.push({path,method:opts.method});if(path==='/api/csrf')return response(200,{headerName:'X-CSRF-TOKEN',token:'mock'});if(opts.method==='PUT')return response(400,{message:'invalid',fieldErrors:{email:'invalid email'}});return response(200,record);}};
 vm.runInNewContext(fs.readFileSync('js/admin.js','utf8'),context);await new Promise(r=>setImmediate(r));form.elements.email.value='a'.repeat(65)+'@example.com';
 await form.events.submit({preventDefault(){}});assert.ok(calls.some(x=>x.method==='PUT'));assert.equal(nodes['#email-error'].textContent,'invalid email');assert.equal(context.location.href,'');
});
