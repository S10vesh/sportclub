// Optional Node.js smoke test: no external packages and no domain data mutations.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const envFile=path.resolve(__dirname,'../../.env');
const settings=fs.existsSync(envFile)?Object.fromEntries(fs.readFileSync(envFile,'utf8').split(/\r?\n/).filter(l=>l&&!l.startsWith('#')&&l.includes('=')).map(l=>[l.slice(0,l.indexOf('=')),l.slice(l.indexOf('=')+1)])):{};
const base=process.env.SMOKE_BASE_URL||'http://localhost:'+(settings.APP_PORT||8080);
const email=process.env.SMOKE_EMAIL||settings.BOOTSTRAP_ADMIN_EMAIL;
const password=process.env.SMOKE_PASSWORD||settings.BOOTSTRAP_ADMIN_PASSWORD;

(async()=>{
  let r=await fetch(base+'/actuator/health');assert.equal(r.status,200);assert.equal((await r.json()).status,'UP');
  r=await fetch(base+'/v3/api-docs');assert.equal(r.status,200);const schema=await r.json();assert.ok(schema.paths['/api/bookings/import/preview']);
  r=await fetch(base+'/api/bookings',{headers:{'X-Correlation-ID':'smoke-check'}});
  assert.equal(r.status,401);assert.equal(r.headers.get('X-Correlation-ID'),'smoke-check');
  const error=await r.json();assert.equal(error.correlationId,'smoke-check');assert.equal(error.status,401);assert.ok(!error.trace);
  const api=async(p,body,access)=>{
    const headers={'Content-Type':'application/json'};if(access)headers.Authorization='Bearer '+access;
    const response=await fetch(base+p,{method:body===undefined?'GET':'POST',headers,body:body===undefined?undefined:JSON.stringify(body)});
    return {response,data:await response.json()};
  };
  if(email&&password){
    let result=await api('/api/auth/login',{email,password});assert.equal(result.response.status,200,'Login failed; set SMOKE_PASSWORD to the current admin password');
    const t=result.data;assert.ok(t.accessToken);assert.ok(t.refreshToken);assert.ok(t.expiresIn<=3600);
    assert.match(result.response.headers.get('set-cookie'),/HttpOnly/);assert.match(result.response.headers.get('set-cookie'),/SameSite=Strict/);
    result=await api('/api/auth/me',undefined,t.accessToken);assert.equal(result.response.status,200);assert.ok(!('passwordHash' in result.data));
    result=await api('/api/bookings',undefined,t.accessToken);assert.equal(result.response.status,t.user.mustChangePassword?403:200);
    result=await api('/api/auth/refresh',{refreshToken:t.refreshToken});assert.equal(result.response.status,200);
    const next=result.data;
    result=await api('/api/auth/refresh',{refreshToken:t.refreshToken});assert.equal(result.response.status,401);
    result=await api('/api/auth/logout',{refreshToken:next.refreshToken});assert.equal(result.response.status,200);
    result=await api('/api/auth/refresh',{refreshToken:next.refreshToken});assert.equal(result.response.status,401);
  }
  console.log(JSON.stringify({passed:true,base,operations:Object.values(schema.paths).reduce((n,p)=>n+Object.keys(p).length,0),checks:email&&password?'health,OpenAPI,401,correlation,login,me,password-gate,refresh-rotation,logout':'health,OpenAPI,401,correlation'},null,2));
})().catch(e=>{console.error(e.message);process.exitCode=1;});
