'use strict';
const $ = (s, parent=document) => parent.querySelector(s);
const $$ = (s, parent=document) => [...parent.querySelectorAll(s)];
const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const statusNames={PLANNED:'Запланирована',CONFIRMED:'Подтверждена',COMPLETED:'Завершена',CANCELLED:'Отменена'};
const loadNames={NORMAL:'Обычная',INTENSE:'Интенсивная',HIGH:'Высокая'};
const roleNames={VIEWER:'Просмотр',EDITOR:'Редактор',ADMIN:'Администратор',CLIENT:'Клиент'};
const membershipNames={BASIC:'Базовый',PREMIUM:'Премиум',ANNUAL:'Годовой'};
const state={token:null,user:null,view:'bookings',members:[],page:0,size:10,sort:'trainingDate,asc',filters:{},selected:new Set(),rows:[],auditQ:'',auditSort:'occurredAt,desc',userSort:'email,asc'};
let refreshPromise, noticeTimer, forcedPassword=false;
const canEdit=()=>state.user?.roles.some(r=>r==='EDITOR'||r==='ADMIN');
const isAdmin=()=>state.user?.roles.includes('ADMIN');
const isClient=()=>state.user?.roles.includes('CLIENT');
const badge=(value,names)=>'<span class="badge '+esc(value)+'">'+esc(names[value]||value)+'</span>';
const dt=v=>v?new Date(v.endsWith('Z')?v:v+'Z').toLocaleString('ru-RU',{timeZone:'Europe/Moscow',dateStyle:'short',timeStyle:'short'}):'—';
const date=v=>v?new Date(v+'T12:00:00').toLocaleDateString('ru-RU'):'—';
const errorMessage=e=>e.message||'Не удалось выполнить запрос';

function notify(message,failure=false) {
  const box=$('#notice');box.textContent=message;box.classList.toggle('failure',failure);box.hidden=false;
  clearTimeout(noticeTimer);noticeTimer=setTimeout(()=>box.hidden=true,failure?12000:5000);
}
async function refreshAccess() {
  if(!refreshPromise) refreshPromise=(async()=>{
    const r=await fetch('/api/auth/refresh',{method:'POST',credentials:'same-origin'});
    if(!r.ok) throw new Error('Сессия завершена. Войдите снова.');
    const t=await r.json();state.token=t.accessToken;state.user=t.user;
  })().finally(()=>refreshPromise=null);
  return refreshPromise;
}
async function api(path,{method='GET',body,raw=false,retry=true}={}) {
  const headers={};
  if(state.token) headers.Authorization='Bearer '+state.token;
  if(body!==undefined && !(body instanceof FormData)) headers['Content-Type']='application/json';
  const r=await fetch(path,{method,headers,credentials:'same-origin',body:body===undefined?undefined:body instanceof FormData?body:JSON.stringify(body)});
  if(r.status===401 && retry && !path.startsWith('/api/auth/')) {
    try { await refreshAccess();return api(path,{method,body,raw,retry:false}); }
    catch(e) { logoutUI();throw e; }
  }
  if(!r.ok) {
    let result;try{result=await r.json();}catch{result={message:'Ошибка сервера ('+r.status+')'};}
    const fields=Object.entries(result.fields||{}).map(([k,v])=>k+': '+v);
    const e=new Error([result.message,...fields].filter(Boolean).join('\n'));e.status=r.status;e.correlationId=result.correlationId;
    throw e;
  }
  if(raw) return r.blob();
  return r.status===204?null:r.json();
}
function logoutUI() {
  clearPaymentView();
  state.token=null;state.user=null;state.members=[];state.rows=[];state.page=0;state.selected.clear();forcedPassword=false;
  $('#modal').close();$('#workspace').hidden=true;$('#login-screen').hidden=false;$('#login-form').reset();
}
function openModal(title,html,{forced=false}={}) {
  clearPaymentView();
  $('#modal-title').textContent=title;$('#modal-body').innerHTML=html;
  forcedPassword=forced;$('#modal-close').hidden=forced;
  if(!$('#modal').open) $('#modal').showModal();
}
function closeModal() { if(!forcedPassword) {clearPaymentView();$('#modal').close();} }
$('#modal-close').addEventListener('click',closeModal);
$('#modal').addEventListener('cancel',e=>{if(forcedPassword)e.preventDefault();else clearPaymentView();});
$('#register-button').addEventListener('click',showRegister);
function options(map,value,empty) {
  return (empty!==undefined?'<option value="">'+esc(empty)+'</option>':'')+Object.entries(map).map(([k,v])=>'<option value="'+esc(k)+'"'+(String(value)===String(k)?' selected':'')+'>'+esc(v)+'</option>').join('');
}
function memberOptions(value,all=false) {
  return '<option value="">Выберите клиента</option>'+state.members.filter(m=>all||m.active||m.id===value).map(m=>'<option value="'+esc(m.id)+'"'+(m.id===value?' selected':'')+'>'+esc(m.fullName)+(m.active?'':' · отключен')+'</option>').join('');
}
function field(label,name,value='',type='text',extra='') {
  return '<label>'+label+'<input name="'+name+'" type="'+type+'" value="'+esc(value)+'" '+extra+'></label>';
}
function check(label,name,value) {
  return '<label class="checkbox"><input type="checkbox" name="'+name+'"'+(value?' checked':'')+'>'+label+'</label>';
}
function actions(label='Сохранить') {
  return '<p class="error-text form-error" role="alert"></p><div class="form-actions"><button type="button" data-close>Отмена</button><button class="primary" type="submit">'+label+'</button></div>';
}
function wireForm(form,handler) {
  if(!form) return;
  $('[data-close]',form)?.addEventListener('click',closeModal);
  form.addEventListener('submit',async e=>{
    e.preventDefault();const submit=$('[type=submit]',form);submit.disabled=true;
    const error=$('.form-error',form);if(error) error.textContent='';
    try{await handler(new FormData(form),form);}catch(e){if(error)error.textContent=errorMessage(e);else notify(errorMessage(e),true);}
    finally{submit.disabled=false;}
  });
}
function heading(title,subtitle,buttons='') {
  return '<div class="page-heading"><div><p class="eyebrow green">УПРАВЛЕНИЕ КЛУБОМ</p><h2>'+title+'</h2><p class="muted">'+subtitle+'</p></div><div class="heading-actions">'+buttons+'</div></div>';
}
function pagination(p) {
  return '<div class="pagination"><span>Всего: '+p.totalElements+' · Страница '+(p.number+1)+' из '+Math.max(1,p.totalPages)+'</span><div><label class="checkbox">На странице <select id="page-size">'+options({'10':'10','20':'20','50':'50','100':'100'},state.size)+'</select></label><button id="prev-page"'+(p.number===0?' disabled':'')+'>←</button><button id="next-page"'+(p.number+1>=p.totalPages?' disabled':'')+'>→</button></div></div>';
}
function wirePagination(p) {
  $('#prev-page')?.addEventListener('click',()=>{state.page--;state.selected.clear();render();});
  $('#next-page')?.addEventListener('click',()=>{state.page++;state.selected.clear();render();});
  $('#page-size')?.addEventListener('change',e=>{state.size=Number(e.target.value);state.page=0;state.selected.clear();render();});
}
function stats(a) {
  return '<div class="stats">'+[
    ['Все записи',a.total,'За всё время',''],
    ['Активные',a.active,'Без архивных записей','accent'],
    ['В архиве',a.archived,'Можно восстановить',''],
    ['Средняя длительность',Number(a.averageDuration).toLocaleString('ru-RU',{maximumFractionDigits:1})+' мин','По всем тренировкам','']
  ].map(([l,v,h,c])=>'<div class="stat '+c+'"><p class="stat-label">'+l+'</p><strong>'+v+'</strong><small>'+h+'</small></div>').join('')+'</div>';
}
async function enter() {
  $('#login-screen').hidden=true;$('#workspace').hidden=false;
  $('#user-name').textContent=state.user.name;$('#user-role').textContent=state.user.roles.map(r=>roleNames[r]).join(', ');
  $('#avatar').textContent=state.user.name.slice(0,1).toUpperCase();
  $$('[data-admin]').forEach(n=>n.hidden=!isAdmin());
  $$('[data-staff]').forEach(n=>n.hidden=!!isClient());
  $$('[data-client]').forEach(n=>n.hidden=!isClient());
  if(state.user.mustChangePassword) { showPassword(true);return; }
  if(isClient()) {
    state.view=new URLSearchParams(location.search).has('order')?'my-orders':'shop';
    await render();return;
  }
  state.members=await api('/api/members');await render();
}
$('#login-form').addEventListener('submit',async e=>{
  e.preventDefault();const form=e.currentTarget;const button=$('[type=submit]',form);button.disabled=true;$('#login-error').textContent='';
  try {
    const f=new FormData(form);
    const t=await api('/api/auth/login',{method:'POST',body:{email:f.get('email'),password:f.get('password')}});
    state.token=t.accessToken;state.user=t.user;form.reset();state.page=0;state.view='bookings';await enter();
  } catch(e) { $('#login-error').textContent=errorMessage(e); }
  finally {button.disabled=false;}
});
$('#logout-button').addEventListener('click',async()=>{
  try{await api('/api/auth/logout',{method:'POST'});logoutUI();}
  catch(e){notify('Не удалось отозвать сессию: '+errorMessage(e),true);}
});
$('#password-button').addEventListener('click',()=>showPassword(false));
function showPassword(forced) {
  openModal(forced?'Задайте постоянный пароль':'Смена пароля',
    '<p class="form-help">'+(forced?'Перед началом работы необходимо заменить временный пароль. ':'')+'Не менее 12 символов: прописная и строчная латинские буквы, цифра, спецсимвол. Максимум 72 байта UTF-8.</p>'+
    '<form id="password-form"><div class="form-grid">'+field('Текущий пароль','currentPassword','','password','required maxlength="72" autocomplete="current-password"')+
    field('Новый пароль','newPassword','','password','required minlength="12" maxlength="72" autocomplete="new-password"')+
    field('Повторите новый пароль','confirmation','','password','required minlength="12" maxlength="72" autocomplete="new-password"')+'</div>'+
    '<p class="error-text form-error" role="alert"></p><div class="form-actions">'+(forced?'':'<button type="button" data-close>Отмена</button>')+'<button class="primary" type="submit">Сменить пароль</button></div></form>',{forced});
  wireForm($('#password-form'),async f=>{
    if(f.get('newPassword')!==f.get('confirmation'))throw new Error('Новые пароли не совпадают');
    await api('/api/auth/password',{method:'POST',body:{currentPassword:f.get('currentPassword'),newPassword:f.get('newPassword')}});
    logoutUI();notify('Пароль изменен. Войдите с новым паролем.');
  });
}
$$('[data-nav]').forEach(b=>b.addEventListener('click',()=>{
  state.view=b.dataset.nav;state.page=0;state.selected.clear();render();
}));
async function render() {
  if(!state.user || state.user.mustChangePassword)return;
  const labels={bookings:'Записи на тренировки',members:'Клиенты',analytics:'Аналитика',users:'Пользователи',audit:'Журнал аудита',shop:'Купить абонемент','my-memberships':'Мои абонементы','my-orders':'Мои покупки',sales:'Продажи абонементов'};
  $('#breadcrumb').textContent=labels[state.view];
  $$('[data-nav]').forEach(b=>b.classList.toggle('active',b.dataset.nav===state.view));
  $('#content').innerHTML='<div class="loading">Загрузка данных…</div>';
  try {
    if(state.view==='bookings') await renderBookings();
    if(state.view==='members') await renderMembers();
    if(state.view==='analytics') await renderAnalytics();
    if(state.view==='users') await renderUsers();
    if(state.view==='audit') await renderAudit();
    if(state.view==='shop') await renderShop();
    if(state.view==='my-memberships') await renderMyMemberships();
    if(state.view==='my-orders') await renderMyOrders();
    if(state.view==='sales') await renderSales();
  } catch(e) {
    $('#content').innerHTML='<div class="panel empty"><p>'+esc(errorMessage(e))+'</p><button id="retry-view">Повторить</button></div>';
    $('#retry-view').addEventListener('click',render);
  }
}
function bookingParams(paged=true) {
  const q=new URLSearchParams(state.filters);q.set('sort',state.sort);
  if(paged){q.set('page',state.page);q.set('size',state.size);}return q.toString();
}
async function renderBookings() {
  const [p,a]=await Promise.all([api('/api/bookings?'+bookingParams()),api('/api/analytics/summary')]);
  state.rows=p.content;
  const buttons='<button id="export-csv">↓ Экспорт CSV</button>'+(canEdit()?'<button id="import-csv">↑ Импорт CSV</button><button class="primary" id="add-booking">+ Новая запись</button>':'');
  const f=state.filters;
  $('#content').innerHTML=heading('Записи на тренировки','Планируйте занятия и управляйте расписанием клуба.',buttons)+stats(a)+
  '<section class="panel"><form class="filters" id="filters">'+
    field('Поиск','q',f.q||'','search','maxlength="120" placeholder="Клиент, тренировка, тренер или код"')+
    '<label>Клиент<select name="memberId">'+memberOptions(f.memberId,true)+'</select></label>'+
    '<label>Статус<select name="status">'+options(statusNames,f.status,'Все статусы')+'</select></label>'+
    '<label>Записи<select name="archived">'+options({'false':'Активные','true':'Архив'},f.archived||'false')+'</select></label>'+
    '<div class="filter-extra"><label>Формат<select name="personal">'+options({'true':'Персональные','false':'Групповые'},f.personal,'Все форматы')+'</select></label>'+
    '<label>Нагрузка<select name="loadLevel">'+options(loadNames,f.loadLevel,'Любая нагрузка')+'</select></label>'+
    field('Тег','tag',f.tag||'','text','maxlength="40" placeholder="Например: утро"')+
    '<label>Длительность, мин<div class="actions"><select name="durationOp" aria-label="Операция сравнения">'+options({EQ:'=',NE:'≠',LT:'<',LTE:'≤',GT:'>',GTE:'≥'},f.durationOp||'EQ')+'</select><input name="duration" type="number" min="30" max="240" value="'+esc(f.duration||'')+'" placeholder="30–240" aria-label="Длительность"></div></label></div>'+
    '<div class="filter-buttons"><button type="button" id="reset-filters">Сбросить</button><button type="submit">Применить фильтры</button></div></form>'+
    (canEdit()?'<div class="bulk-bar"><span>Выбрано: <strong id="selected-count">'+state.selected.size+'</strong></span><select id="bulk-action" aria-label="Массовая операция">'+options({ARCHIVE:'В архив',RESTORE:'Восстановить',STATUS:'Сменить статус',ADD_TAG:'Добавить тег',REMOVE_TAG:'Удалить тег'},'ARCHIVE')+'</select><select id="bulk-status" aria-label="Новый статус" hidden>'+options(statusNames,'PLANNED')+'</select><input id="bulk-tag" maxlength="40" placeholder="Название тега" aria-label="Тег для операции" hidden><button id="apply-bulk">Выполнить</button></div>':'')+
    '<div class="table-toolbar"><h3>Расписание <span class="muted">/ '+p.totalElements+'</span></h3><select id="booking-sort" aria-label="Сортировка">'+options({
      'trainingDate,asc':'Дата ↑','trainingDate,desc':'Дата ↓','trainingName,asc':'Название А–Я','trainerName,asc':'Тренер А–Я','durationMinutes,asc':'Длительность ↑','durationMinutes,desc':'Длительность ↓','code,asc':'Код А–Я','createdAt,desc':'Сначала новые'
    },state.sort)+'</select></div><div class="table-wrap"><table><thead><tr>'+(canEdit()?'<th><input type="checkbox" id="select-all" aria-label="Выбрать страницу"></th>':'')+
    '<th>ТРЕНИРОВКА / КЛИЕНТ</th><th>ТРЕНЕР</th><th>ДАТА И ВРЕМЯ</th><th>ДЛИТЕЛЬНОСТЬ</th><th>СТАТУС</th><th>ДЕЙСТВИЯ</th></tr></thead><tbody>'+
    p.content.map(b=>'<tr>'+(canEdit()?'<td><input type="checkbox" data-select="'+esc(b.id)+'" aria-label="Выбрать '+esc(b.code)+'"'+(state.selected.has(b.id)?' checked':'')+'></td>':'')+
      '<td><strong>'+esc(b.trainingName)+(b.personal?' · персональная':'')+'</strong><small>'+esc(b.memberName)+' · '+esc(b.code)+'</small>'+[...b.tags].sort().slice(0,3).map(t=>'<span class="tag">'+esc(t)+'</span>').join('')+'</td>'+
      '<td>'+esc(b.trainerName)+'</td><td><strong>'+date(b.trainingDate)+'</strong><small>'+esc(b.startTime.slice(0,5))+' · Москва</small></td>'+
      '<td><strong>'+b.durationMinutes+' мин</strong>'+badge(b.loadLevel,loadNames)+'</td><td>'+badge(b.status,statusNames)+'</td><td>'+
      '<button data-detail="'+b.id+'">Карточка</button>'+(canEdit()?b.archived?'<button data-restore="'+b.id+'">Вернуть</button>'+(isAdmin()?'<button data-permanent="'+b.id+'" class="danger">Удалить</button>':''):
      '<button data-edit="'+b.id+'">Изменить</button><button data-archive="'+b.id+'">В архив</button>':'')+'</td></tr>').join('')+
    (p.content.length?'':'<tr><td colspan="7" class="empty">Записей пока нет. Измените фильтры или добавьте тренировку.</td></tr>')+'</tbody></table></div>'+pagination(p)+'</section>';
  wirePagination(p);
  $('#filters').addEventListener('submit',e=>{
    e.preventDefault();state.filters=Object.fromEntries([...new FormData(e.currentTarget)].filter(([,v])=>v!==''));
    if(!state.filters.duration)delete state.filters.durationOp;state.page=0;state.selected.clear();render();
  });
  $('#reset-filters').addEventListener('click',()=>{state.filters={};state.page=0;state.selected.clear();render();});
  $('#booking-sort').addEventListener('change',e=>{state.sort=e.target.value;state.page=0;render();});
  $('#export-csv').addEventListener('click',()=>downloadCsv().catch(e=>notify(errorMessage(e),true)));
  $('#import-csv')?.addEventListener('click',showImport);
  $('#add-booking')?.addEventListener('click',()=>showBooking());
  $('#content').onclick=async e=>{
    const b=e.target.closest('button');if(!b)return;
    const id=b.dataset.detail||b.dataset.edit||b.dataset.archive||b.dataset.restore||b.dataset.permanent;
    if(!id)return;
    try {
      const row=state.rows.find(r=>r.id===id);
      if(b.dataset.detail)await showDetail(id);
      if(b.dataset.edit)showBooking(await api('/api/bookings/'+id));
      if(b.dataset.archive && confirm('Переместить запись '+row.code+' в архив?')) {
        await api('/api/bookings/'+id+'?version='+row.version,{method:'DELETE'});notify('Запись в архиве');await render();
      }
      if(b.dataset.restore) {
        await api('/api/bookings/'+id+'/restore',{method:'POST',body:{version:row.version}});notify('Запись восстановлена');await render();
      }
      if(b.dataset.permanent && confirm('Удалить '+row.code+' и все заметки окончательно? Восстановить их будет нельзя.')) {
        await api('/api/bookings/'+id+'/permanent?version='+row.version,{method:'DELETE'});notify('Запись удалена');await render();
      }
    }catch(e){notify(errorMessage(e),true);}
  };
  $$('[data-select]').forEach(c=>c.addEventListener('change',()=>{
    if(c.checked)state.selected.add(c.dataset.select);else state.selected.delete(c.dataset.select);updateSelection();
  }));
  $('#select-all')?.addEventListener('change',e=>{
    p.content.forEach(b=>e.target.checked?state.selected.add(b.id):state.selected.delete(b.id));
    $$('[data-select]').forEach(c=>c.checked=e.target.checked);updateSelection();
  });
  $('#bulk-action')?.addEventListener('change',e=>{
    $('#bulk-status').hidden=e.target.value!=='STATUS';
    $('#bulk-tag').hidden=!['ADD_TAG','REMOVE_TAG'].includes(e.target.value);
  });
  $('#apply-bulk')?.addEventListener('click',()=>applyBulk().catch(e=>notify(errorMessage(e),true)));
  updateSelection();
}
function updateSelection() {
  if($('#selected-count'))$('#selected-count').textContent=state.selected.size;
  if($('#apply-bulk'))$('#apply-bulk').disabled=state.selected.size===0;
  if($('#select-all')){
    const count=$$('[data-select]:checked').length,total=$$('[data-select]').length;
    $('#select-all').checked=total>0&&count===total;$('#select-all').indeterminate=count>0&&count<total;
  }
}
function showBooking(b={}) {
  openModal(b.id?'Изменить запись':'Новая запись на тренировку','<form id="booking-form"><div class="form-grid">'+
    field('Код записи','code',b.code||'FIT-'+crypto.randomUUID().slice(0,8),'text','required pattern="[A-Za-z0-9_-]{1,64}" maxlength="64"')+
    '<label>Клиент<select name="memberId" required>'+memberOptions(b.memberId)+'</select></label>'+
    field('Название тренировки','trainingName',b.trainingName,'text','required maxlength="120"')+
    field('Тренер','trainerName',b.trainerName,'text','required maxlength="120"')+
    field('Дата тренировки','trainingDate',b.trainingDate,'date','required')+field('Начало, по Москве','startTime',b.startTime?.slice(0,5),'time','required')+
    field('Длительность, мин','durationMinutes',b.durationMinutes||60,'number','required min="30" max="240"')+
    '<label>Статус<select name="status">'+options(statusNames,b.status||'PLANNED')+'</select></label>'+
    field('Категория','category',b.category||'FITNESS','text','required maxlength="40"')+
    field('Теги через запятую','tags',b.tags?.join(', ')||'','text','maxlength="800" placeholder="утро, йога"')+
    check('Персональная тренировка','personal',b.personal)+'</div><p class="form-help">Нагрузка рассчитывается по длительности: до 60 мин — обычная, 61–90 — интенсивная, свыше 90 — высокая.</p>'+actions()+'</form>');
  wireForm($('#booking-form'),async f=>{
    const tags=[...new Set(String(f.get('tags')).split(',').map(x=>x.trim()).filter(Boolean))];
    if(tags.some(t=>/[|\r\n]/.test(t)))throw new Error('Теги не должны содержать | или перенос строки');
    if(tags.length>20)throw new Error('Допускается не более 20 тегов');
    const body={code:f.get('code'),memberId:f.get('memberId'),trainingName:f.get('trainingName'),trainerName:f.get('trainerName'),
      trainingDate:f.get('trainingDate'),startTime:f.get('startTime'),durationMinutes:Number(f.get('durationMinutes')),status:f.get('status'),
      category:f.get('category'),personal:f.has('personal'),tags,version:b.id?b.version:null};
    await api('/api/bookings'+(b.id?'/'+b.id:''),{method:b.id?'PUT':'POST',body});closeModal();notify('Запись сохранена');await render();
  });
}
async function showDetail(id) {
  const [b,notes]=await Promise.all([api('/api/bookings/'+id),api('/api/bookings/'+id+'/notes')]);
  openModal(b.trainingName,'<div class="detail-grid">'+[
    ['Код',b.code],['Клиент',b.memberName],['Тренер',b.trainerName],['Дата и начало',date(b.trainingDate)+' · '+b.startTime.slice(0,5)+' (Москва)'],
    ['Длительность / нагрузка',b.durationMinutes+' мин · '+loadNames[b.loadLevel]],['Статус',statusNames[b.status]],
    ['Категория',b.category],['Формат',b.personal?'Персональная':'Групповая'],['Теги',[...b.tags].sort().join(', ')||'—'],['Архив',b.archived?'Да':'Нет'],
    ['Создана',dt(b.createdAt)],['Изменена',dt(b.updatedAt)],['Версия',b.version],['UUID',b.id]
  ].map(([k,v])=>'<p><small>'+k+'</small><span'+(k==='UUID'?' class="uuid"':'')+'>'+esc(v)+'</span></p>').join('')+'</div><h3>Заметки <span class="muted">/ '+notes.length+'</span></h3>'+
    notes.map(n=>'<article class="note '+(n.pinned?'pinned':'')+'"><div class="note-meta"><span>'+esc(n.authorName)+(n.pinned?' · закреплено':'')+'</span><span>'+dt(n.updatedAt)+'</span></div><p>'+esc(n.text)+'</p>'+
    (canEdit()&&(isAdmin()||n.authorId===state.user.id)?'<div class="actions"><button data-note-edit="'+n.id+'">Изменить</button><button data-note-delete="'+n.id+'" class="danger">Удалить</button></div>':'')+'</article>').join('')+
    (notes.length?'':'<p class="muted">Заметок пока нет.</p>')+
    (canEdit()?'<form id="note-form"><label>Новая заметка<textarea name="text" required maxlength="2000"></textarea></label><div class="form-actions">'+check('Закрепить','pinned',false)+'<button type="submit" class="primary">Добавить заметку</button></div><p class="form-error error-text" role="alert"></p></form>':''));
  wireForm($('#note-form'),async f=>{
    await api('/api/bookings/'+id+'/notes',{method:'POST',body:{text:f.get('text'),pinned:f.has('pinned')}});await showDetail(id);
  });
  $$('[data-note-delete]').forEach(btn=>btn.addEventListener('click',async()=>{
    if(!confirm('Удалить заметку?'))return;
    try {
      const n=notes.find(n=>n.id===btn.dataset.noteDelete);
      await api('/api/bookings/'+id+'/notes/'+n.id+'?version='+n.version,{method:'DELETE'});await showDetail(id);
    }catch(e){notify(errorMessage(e),true);}
  }));
  $$('[data-note-edit]').forEach(btn=>btn.addEventListener('click',()=>{
    const n=notes.find(n=>n.id===btn.dataset.noteEdit);
    openModal('Редактирование заметки','<form id="edit-note-form"><label>Текст<textarea name="text" required maxlength="2000">'+esc(n.text)+'</textarea></label><br>'+check('Закрепить','pinned',n.pinned)+actions()+'</form>');
    wireForm($('#edit-note-form'),async f=>{
      await api('/api/bookings/'+id+'/notes/'+n.id,{method:'PUT',body:{text:f.get('text'),pinned:f.has('pinned'),version:n.version}});await showDetail(id);
    });
  }));
}
async function applyBulk() {
  const action=$('#bulk-action').value;
  if(!confirm('Применить операцию к '+state.selected.size+' выбранным записям?'))return;
  const result=await api('/api/bookings/bulk',{method:'POST',body:{ids:[...state.selected],action,status:action==='STATUS'?$('#bulk-status').value:null,tag:['ADD_TAG','REMOVE_TAG'].includes(action)?$('#bulk-tag').value:null}});
  state.selected.clear();await render();
  if(result.errors.length)openModal('Результат массовой операции','<p class="success">Успешно: '+result.succeeded.length+'</p><p>Ошибок: '+result.errors.length+'</p>'+result.errors.map(e=>'<p><span class="uuid">'+esc(e.id)+'</span><br>'+esc(e.message)+'</p>').join(''));
  else notify('Обработано записей: '+result.succeeded.length);
}
async function downloadCsv() {
  const blob=await api('/api/bookings/export?'+bookingParams(false),{raw:true});
  const url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='bookings.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
}
function showImport() {
  openModal('Импорт записей из CSV','<p class="form-help">Файл UTF-8 с разделителем «запятая», до 2 МБ и 2000 записей. Шаблон можно получить экспортом. В поле memberId указывается UUID клиента из справочника. Теги разделяются символом |.</p>'+
    '<p class="warning">Сначала проверьте файл. Импорт применяется целиком: при наличии ошибок исправьте файл и загрузите его заново. Проверка действует 30 минут.</p>'+
    '<form id="import-form"><div class="form-grid"><label>CSV-файл<input type="file" name="file" accept=".csv,text/csv" required></label><label>Режим<select name="mode">'+options({NEW_ONLY:'Только новые записи',UPSERT:'Создать или обновить по коду'},'NEW_ONLY')+'</select></label></div>'+actions('Проверить файл')+'</form><div id="import-result"></div>');
  wireForm($('#import-form'),async f=>{
    const result=await api('/api/bookings/import/preview?mode='+f.get('mode'),{method:'POST',body:(()=>{const d=new FormData();d.set('file',f.get('file'));return d;})()});
    $('#import-result').innerHTML='<hr><p><strong>Корректных строк: '+result.validRows+'</strong> · Ошибочных: '+result.errorRows+'</p><p class="caption">Проверка действует до '+dt(result.expiresAt)+'</p>'+
      (result.errors.length?'<div class="file-preview">'+result.errors.map(e=>'<p class="error-text">Строка '+e.row+': '+esc(e.message)+'</p>').join('')+'</div>':'<button class="primary" id="apply-import">Применить импорт</button>');
    $('#apply-import')?.addEventListener('click',async e=>{
      if(!confirm('Применить '+result.validRows+' строк?'))return;
      e.target.disabled=true;
      try{const r=await api('/api/bookings/import/apply',{method:'POST',body:{previewId:result.previewId}});closeModal();notify('Создано: '+r.created+'. Обновлено: '+r.updated);state.page=0;await render();}
      catch(err){notify(errorMessage(err),true);e.target.disabled=false;}
    });
  });
}
async function renderMembers() {
  state.members=await api('/api/members');
  $('#content').innerHTML=heading('Клиенты','Справочник участников клуба. Отключение сохраняет историю тренировок.',isAdmin()?'<button class="primary" id="add-member">+ Добавить клиента</button>':'')+
    '<section class="panel"><div class="table-toolbar"><h3>Участники клуба / '+state.members.length+'</h3></div><div class="table-wrap"><table><thead><tr><th>КЛИЕНТ</th><th>КОНТАКТЫ</th><th>АБОНЕМЕНТ</th><th>СОСТОЯНИЕ</th><th>UUID ДЛЯ CSV</th>'+(isAdmin()?'<th>ДЕЙСТВИЯ</th>':'')+'</tr></thead><tbody>'+
    state.members.map(m=>'<tr><td><strong>'+esc(m.fullName)+'</strong></td><td>'+esc(m.phone)+'<small>'+esc(m.email)+'</small></td><td>'+membershipNames[m.membershipType]+'</td><td>'+badge(m.active?'CONFIRMED':'CANCELLED',{CONFIRMED:'Активен',CANCELLED:'Отключен'})+'</td><td class="uuid">'+esc(m.id)+'</td>'+
    (isAdmin()?'<td><button data-member-edit="'+m.id+'">Изменить</button></td>':'')+'</tr>').join('')+
    (state.members.length?'':'<tr><td colspan="6" class="empty">Клиентов пока нет.</td></tr>')+'</tbody></table></div></section>';
  $('#add-member')?.addEventListener('click',()=>showMember());
  $$('[data-member-edit]').forEach(btn=>btn.addEventListener('click',()=>showMember(state.members.find(m=>m.id===btn.dataset.memberEdit))));
}
function showMember(m={}) {
  openModal(m.id?'Изменить клиента':'Новый клиент','<form id="member-form"><div class="form-grid">'+
    field('ФИО','fullName',m.fullName,'text','required maxlength="120"')+field('Телефон','phone',m.phone,'tel','required maxlength="30"')+
    field('Email','email',m.email,'email','required maxlength="120"')+'<label>Абонемент<select name="membershipType">'+options(membershipNames,m.membershipType||'BASIC')+'</select></label>'+
    check('Клиент активен','active',m.id?m.active:true)+'</div>'+actions()+'</form>');
  wireForm($('#member-form'),async f=>{
    await api('/api/members'+(m.id?'/'+m.id:''),{method:m.id?'PUT':'POST',body:{fullName:f.get('fullName'),phone:f.get('phone'),email:f.get('email'),
      membershipType:f.get('membershipType'),active:f.has('active'),version:m.id?m.version:null}});
    closeModal();notify('Клиент сохранен');await render();
  });
}
function chart(title,data,names={}) {
  const entries=Object.entries(data),max=Math.max(1,...Object.values(data));
  return '<section class="panel chart"><h3>'+title+'</h3>'+entries.map(([k,v])=>'<div class="bar-row"><span class="chart-key" title="'+esc(k)+'">'+esc(names[k]||k.replace(/ \[.*\]$/,''))+'</span><div class="bar-track"><div class="bar-fill" data-width="'+(v/max*100)+'"></div></div><strong>'+v+'</strong></div>').join('')+(entries.length?'':'<p class="muted">Пока нет данных</p>')+'</section>';
}
async function renderAnalytics() {
  const a=await api('/api/analytics/summary');
  $('#content').innerHTML=heading('Аналитика','Сводка по всем записям, включая архив. Показатели рассчитаны на сервере.')+stats(a)+
    '<div class="chart-grid">'+chart('По статусу',a.byStatus,statusNames)+chart('По нагрузке',a.byLoadLevel,loadNames)+chart('По клиентам',a.byMember)+
    '<section class="panel chart"><h3>Формат тренировок</h3><p><strong>'+a.personal+'</strong> персональных</p><p><strong>'+(a.total-a.personal)+'</strong> групповых</p><p class="caption">Нагрузка: ≤ 60 мин — обычная; 61–90 мин — интенсивная; > 90 мин — высокая.</p></section></div>';
  $$('[data-width]').forEach(el=>el.style.width=el.dataset.width+'%');
}
async function renderUsers() {
  const p=await api('/api/admin/users?'+new URLSearchParams({page:state.page,size:state.size,sort:state.userSort}));
  $('#content').innerHTML=heading('Пользователи','Права доступа, учетные записи и временные пароли.','<button class="primary" id="add-user">+ Создать пользователя</button>')+
    '<section class="panel"><div class="table-toolbar"><h3>Учетные записи / '+p.totalElements+'</h3><select id="user-sort" aria-label="Сортировка пользователей">'+options({'email,asc':'Email А–Я','name,asc':'Имя А–Я','active,desc':'Сначала активные'},state.userSort)+'</select></div><div class="table-wrap"><table><thead><tr><th>ПОЛЬЗОВАТЕЛЬ</th><th>РОЛИ</th><th>СОСТОЯНИЕ</th><th>ПАРОЛЬ</th><th>ДЕЙСТВИЯ</th></tr></thead><tbody>'+
    p.content.map(u=>'<tr><td><strong>'+esc(u.name)+'</strong><small>'+esc(u.email)+'</small></td><td>'+u.roles.map(r=>esc(roleNames[r])).join(', ')+'</td><td>'+badge(u.active?'CONFIRMED':'CANCELLED',{CONFIRMED:'Активен',CANCELLED:'Отключен'})+'</td><td>'+(u.mustChangePassword?'Требуется смена':'Постоянный')+'</td><td><button data-user-edit="'+u.id+'">Изменить</button><button data-user-reset="'+u.id+'">Сброс пароля</button></td></tr>').join('')+'</tbody></table></div>'+pagination(p)+'</section>';
  wirePagination(p);$('#user-sort').addEventListener('change',e=>{state.userSort=e.target.value;state.page=0;render();});
  $('#add-user').addEventListener('click',()=>showUser());
  $$('[data-user-edit]').forEach(btn=>btn.addEventListener('click',()=>showUser(p.content.find(u=>u.id===btn.dataset.userEdit))));
  $$('[data-user-reset]').forEach(btn=>btn.addEventListener('click',()=>showReset(p.content.find(u=>u.id===btn.dataset.userReset))));
}
function passwordField() {
  return '<div class="span2">'+field('Временный пароль','temporaryPassword','','password','required minlength="12" maxlength="72" autocomplete="new-password"')+
    '<button type="button" id="generate-password">Сгенерировать и показать</button><p class="caption">Передайте пароль пользователю отдельно. Сервер сохранит только BCrypt-хеш. После первого входа пароль нужно сменить.</p></div>';
}
function wireGenerate() {
  $('#generate-password')?.addEventListener('click',()=>{
    const input=$('[name=temporaryPassword]'),bytes=crypto.getRandomValues(new Uint8Array(18));
    input.value='Tmp1!'+Array.from(bytes,v=>v.toString(16).padStart(2,'0')).join('');input.type='text';
  });
}
function showUser(u={}) {
  openModal(u.id?'Изменить пользователя':'Новый пользователь','<form id="user-form"><div class="form-grid">'+
    field('Имя','name',u.name,'text','required maxlength="120"')+field('Email / логин','email',u.email,'email','required maxlength="120"')+
    '<div class="span2"><label>Уровни доступа</label><div class="role-list">'+Object.entries(roleNames).map(([r,n])=>'<label class="checkbox"><input type="checkbox" name="roles" value="'+r+'"'+((u.roles||['VIEWER']).includes(r)?' checked':'')+'>'+n+'</label>').join('')+'</div></div>'+
    '<label class="span2">Карточка клиента (для роли «Клиент»)<select name="memberId">'+memberOptions(u.memberId,true)+'</select></label>'+
    (u.id?check('Учетная запись активна','active',u.active):passwordField())+'</div>'+actions()+'</form>');
  wireGenerate();
  wireForm($('#user-form'),async f=>{
    const roles=f.getAll('roles');if(!roles.length)throw new Error('Выберите хотя бы одну роль');
    const body={name:f.get('name'),email:f.get('email'),roles};
    body.memberId=f.get('memberId')||null;
    if(roles.includes('CLIENT') && (roles.length!==1 || !body.memberId))throw new Error('Для клиента выберите только роль «Клиент» и его карточку из справочника');
    if(!roles.includes('CLIENT'))body.memberId=null;
    if(u.id){body.active=f.has('active');body.version=u.version;}else body.temporaryPassword=f.get('temporaryPassword');
    await api('/api/admin/users'+(u.id?'/'+u.id:''),{method:u.id?'PUT':'POST',body});
    closeModal();
    if(u.id===state.user.id){logoutUI();notify('Учетная запись изменена. Войдите снова.');}
    else{notify('Пользователь сохранен');await render();}
  });
}
function showReset(u) {
  openModal('Сброс пароля: '+u.name,'<p class="warning">Все сессии пользователя будут отозваны. При следующем входе потребуется сменить пароль.</p><form id="reset-form"><div class="form-grid">'+passwordField()+'</div>'+actions('Сбросить пароль')+'</form>');
  wireGenerate();wireForm($('#reset-form'),async f=>{
    await api('/api/admin/users/'+u.id+'/reset-password',{method:'POST',body:{temporaryPassword:f.get('temporaryPassword')}});
    closeModal();if(u.id===state.user.id)logoutUI();else await render();notify('Пароль сброшен');
  });
}
async function renderAudit() {
  const p=await api('/api/admin/audit?'+new URLSearchParams({page:state.page,size:state.size,sort:state.auditSort,q:state.auditQ}));
  $('#content').innerHTML=heading('Журнал аудита','История входов и изменений. Correlation ID связывает событие с HTTP-запросом.')+
    '<section class="panel"><form id="audit-search" class="table-toolbar"><input name="q" type="search" maxlength="120" value="'+esc(state.auditQ)+'" placeholder="Пользователь, событие, описание или correlation ID" aria-label="Поиск аудита"><button type="submit">Найти</button><select id="audit-sort" aria-label="Сортировка аудита">'+options({'occurredAt,desc':'Сначала новые','occurredAt,asc':'Сначала старые','actor,asc':'Пользователь А–Я','eventType,asc':'Событие А–Я'},state.auditSort)+'</select></form>'+
    '<div class="table-wrap"><table><thead><tr><th>ВРЕМЯ / ПОЛЬЗОВАТЕЛЬ</th><th>СОБЫТИЕ</th><th>ОПИСАНИЕ</th><th>CORRELATION ID / UUID СУЩНОСТИ</th></tr></thead><tbody>'+
    p.content.map(a=>'<tr><td><strong>'+dt(a.occurredAt)+'</strong><small>'+esc(a.actor)+'</small></td><td>'+esc(a.eventType)+'<small>'+esc(a.entityType)+'</small></td><td>'+esc(a.description)+'</td><td class="uuid">'+esc(a.correlationId)+'<small class="uuid">'+esc(a.entityId||'—')+'</small></td></tr>').join('')+
    (p.content.length?'':'<tr><td colspan="4" class="empty">События не найдены.</td></tr>')+'</tbody></table></div>'+pagination(p)+'</section>';
  wirePagination(p);
  $('#audit-search').addEventListener('submit',e=>{e.preventDefault();state.auditQ=new FormData(e.currentTarget).get('q');state.page=0;render();});
  $('#audit-sort').addEventListener('change',e=>{state.auditSort=e.target.value;state.page=0;render();});
}
(async()=>{
  try{await refreshAccess();await enter();}
  catch{logoutUI();}
})();
