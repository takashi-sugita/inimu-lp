'use strict';
// Runs offline with a read-only workspace. Never emits matching text or environment values.
const fs=require('node:fs'),cp=require('node:child_process'),path=require('node:path'),os=require('node:os');
const root='/workspace', env=fs.readFileSync(root+'/.env','utf8');
const secrets=[];
for(const line of env.split(/\r?\n/)){const m=line.match(/^\s*([\w]+)\s*=\s*(.*)\s*$/);if(!m||!/(?:PASSWORD|SECRET|TOKEN|API_KEY|PRIVATE_KEY)/i.test(m[1]))continue;let v=m[2].trim().replace(/^(['"])(.*)\1$/,'$2');if(v.length>=8&&!/^(?:changeme|change-me|your[-_]|example|\$\{)/i.test(v))secrets.push(v);}
function git(args,input){const r=cp.spawnSync('git',['-c','safe.directory=/workspace',...args],{cwd:root,input,encoding:null,maxBuffer:512*1024*1024});if(r.status!==0)throw Error('Git command failed: '+args[0]);return r.stdout;}
const run=(cmd,args)=>{const r=cp.spawnSync(cmd,args,{encoding:null,maxBuffer:128*1024*1024});return r.status===0?r.stdout:null;};
const patterns=[['private-key',/-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----/g],['aws-access-key',/\b(?:AKIA|ASIA)[A-Z0-9]{16}\b/g],['github-token',/\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{30,}\b/g],['openai-key',/\bsk-(?:proj-)?[A-Za-z0-9_-]{32,}\b/g]];
let binary=0,archives=0,archiveFailures=0,checkedBytes=0;
const findings=new Map();
function flag(scope,kind,where){const key=`${scope}|${kind}`;if(!findings.has(key))findings.set(key,new Set());findings.get(key).add(where);}
function scan(buf,scope,where,archive=true){
 checkedBytes+=buf.length;
 for(const secret of secrets)if(buf.includes(Buffer.from(secret,'utf8')))flag(scope,'configured-secret',where);
 const binaryFile=buf.includes(0);if(binaryFile)binary++;
 const text=buf.toString('utf8');for(const [label,rx] of patterns){rx.lastIndex=0;if(rx.test(text))flag(scope,label,where);}
 const literals=/(?:\b(?:password|passwd|secret|api[_-]?key|access[_-]?token)\b\s*[:=]\s*['"]([^'"\r\n]{8,})['"]|^\s*[\w]*(?:PASSWORD|SECRET|API_KEY|ACCESS_TOKEN)\s*:\s*([^\s#$"']{8,}))/gim;
 for(const m of text.matchAll(literals)){
  const value=(m[1]||m[2]||'').trim();if(/^\$\{|^\$[A-Z_]|^\{\{|^<|^\*|^\[/.test(value))continue;
  const isFixture=/(?:^|\/)(?:tests?|src\/test)\/|(?:^|\/)compose\.(?:test|performance|init|audit)[^.]*\.ya?ml$|\.env\.example$/i.test(where);
  flag(scope,isFixture&&/(?:test|sample|demo|example|audit|change|dummy|placeholder)/i.test(value)?'test-or-example-literal':'credential-literal-candidate',where);
 }
 if(archive && buf.length>=4 && buf.readUInt32LE(0)===0x04034b50){
  archives++;const temp=path.join(os.tmpdir(),`audit-${process.pid}-${archives}.zip`);try{fs.writeFileSync(temp,buf);const out=run('unzip',['-p',temp]);if(out)scan(out,scope,where+' [zip contents]',false);else archiveFailures++;}finally{try{fs.unlinkSync(temp)}catch{}}
 }
}
const tracked=git(['ls-files','-z']).toString('utf8').split('\0').filter(Boolean);
const untracked=git(['ls-files','--others','--exclude-standard','-z']).toString('utf8').split('\0').filter(Boolean);
let current=0,missing=0;
for(const f of [...new Set([...tracked,...untracked])]){const p=path.join(root,f);try{const st=fs.statSync(p);if(!st.isFile())continue;scan(fs.readFileSync(p),'worktree',f);current++;}catch{missing++;}}
const raw=git(['rev-list','--objects','--all']).toString('utf8').trim().split('\n');const map=new Map();for(const line of raw){const m=line.match(/^([0-9a-f]{40})(?: (.*))?$/);if(m&&!map.has(m[1]))map.set(m[1],m[2]||'(no path)');}
const ids=[...map.keys()];const all=git(['cat-file','--batch'],ids.join('\n')+'\n');let pos=0,blobs=0,metadata=0;
for(const id of ids){const e=all.indexOf(10,pos);if(e<0)throw Error('Invalid git object response');const h=all.subarray(pos,e).toString('ascii').split(' ');pos=e+1;if(h[1]==='missing')throw Error('Missing reachable object');const size=Number(h[2]);if(!Number.isSafeInteger(size)||pos+size>=all.length)throw Error('Invalid git object size');if(h[1]==='blob'){scan(all.subarray(pos,pos+size),'history',map.get(id));blobs++;}else if(h[1]==='commit'||h[1]==='tag'){scan(all.subarray(pos,pos+size),'history-metadata',id,false);metadata++;}pos+=size+1;}
console.log(`SCOPE tracked_and_untracked_files=${current} unavailable_files=${missing} reachable_git_blobs=${blobs} commits_and_tags=${metadata} refs=all shallow=${git(['rev-parse','--is-shallow-repository']).toString().trim()}`);
console.log(`SCOPE env_secret_values_compared=${secrets.length} binary_buffers=${binary} zip_archives=${archives} zip_failures=${archiveFailures} scanned_bytes=${checkedBytes}`);
console.log('METHOD configured .env password/secret values (8+ characters), private-key markers, AWS access-key IDs, GitHub and OpenAI token patterns and heuristic literal assignments; ZIP contents expanded. Literal candidates require review and do not prove a leak. Does not establish absence of arbitrary credentials or personal information.');
if(!findings.size)console.log('RESULT no configured-secret or selected-token-pattern matches');
else for(const [key,paths] of findings){const [scope,kind]=key.split('|');console.log(`FINDING scope=${scope} kind=${kind} paths=${paths.size}`);for(const f of [...paths].slice(0,30))console.log(`PATH ${f}`);}
