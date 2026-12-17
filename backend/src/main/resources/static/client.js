'use strict';
let paymentPollTimer=null, paymentQrUrl=null;
function clearPaymentView(){
  clearTimeout(paymentPollTimer);paymentPollTimer=null;
  if(paymentQrUrl){URL.revokeObjectURL(paymentQrUrl);paymentQrUrl=null;}
  const body=document.querySelector('#modal-body');if(body)delete body.dataset.paymentOrder;
}
const paymentNames={CREATED:'Платёж ещё не создан',PENDING:'Ожидает оплаты',SUCCEEDED:'Оплачено',CANCELED:'Отменён'};
const membershipStatusNames={ACTIVE:'Действует',SCHEDULED:'Начнётся позже',EXPIRED:'Истёк'};
function rub(value){return Number(value).toLocaleString('ru-RU',{style:'currency',currency:'RUB',maximumFractionDigits:2});}
function clientHeading(title,subtitle,buttons=''){
  return '<div class="page-heading"><div><p class="eyebrow green">ЛИЧНЫЙ КАБИНЕТ</p><h2>'+title+'</h2><p class="muted">'+subtitle+'</p></div><div class="heading-actions">'+buttons+'</div></div>';
}
function showRegister(){
  let verificationTicket=null, nextSend=0;
  openModal('Регистрация клиента','<p class="form-help">Создайте личный кабинет, чтобы покупать абонементы и видеть свои покупки.</p>'+
    '<form id="register-form"><div class="form-grid">'+field('ФИО','fullName','','text','required maxlength="120" autocomplete="name"')+
    field('Телефон','phone','','tel','required maxlength="30" autocomplete="tel"')+
    field('Email / логин','email','','email','required maxlength="120" autocomplete="username"')+
    '<div><button type="button" id="send-registration-code">Отправить код на почту</button><p id="registration-code-status" role="status" class="form-help"></p></div>'+
    field('Код из письма','verificationCode','','text','required pattern="[0-9]{6}" maxlength="6" inputmode="numeric" autocomplete="one-time-code"')+
    field('Пароль','password','','password','required minlength="12" maxlength="72" autocomplete="new-password"')+
    field('Повторите пароль','confirmation','','password','required minlength="12" maxlength="72" autocomplete="new-password"')+
    '</div><p class="form-help">От 12 символов: большая и маленькая латинские буквы, цифра и спецсимвол. Максимум 72 байта UTF-8.</p>'+actions('Создать аккаунт')+'</form>');
  const form=$('#register-form'), email=form.elements.email, send=$('#send-registration-code'), status=$('#registration-code-status');
  email.addEventListener('input',()=>{verificationTicket=null;form.elements.verificationCode.value='';status.textContent='Отправьте код на новый адрес.';});
  send.addEventListener('click',async()=>{
    if(!email.reportValidity())return;
    if(Date.now()<nextSend){status.textContent='Повторная отправка доступна через '+Math.ceil((nextSend-Date.now())/1000)+' с';return;}
    send.disabled=true;email.readOnly=true;status.textContent='Отправляем письмо…';
    try{
      const result=await api('/api/auth/register/send-code',{method:'POST',body:{email:email.value}});
      verificationTicket=result.ticket;nextSend=Date.now()+result.resendAfterSeconds*1000;
      status.textContent='Код отправлен. Проверьте почту и «Спам». Код действует 10 минут, повторная отправка — через минуту.';
      send.textContent='Отправить код повторно';
    }catch(e){status.textContent=errorMessage(e);}finally{send.disabled=false;email.readOnly=false;}
  });
  wireForm(form,async f=>{
    if(!verificationTicket)throw new Error('Сначала отправьте код на почту');
    if(f.get('password')!==f.get('confirmation'))throw new Error('Пароли не совпадают');
    await api('/api/auth/register',{method:'POST',body:{fullName:f.get('fullName'),phone:f.get('phone'),email:f.get('email'),password:f.get('password'),verificationTicket,verificationCode:f.get('verificationCode')}});
    const t=await api('/api/auth/login',{method:'POST',body:{email:f.get('email'),password:f.get('password')}});
    state.token=t.accessToken;state.user=t.user;closeModal();$('#login-form').reset();await enter();notify('Личный кабинет создан');
  });
}
async function renderShop(){
  const [catalog,memberships]=await Promise.all([api('/api/client/catalog'),api('/api/client/memberships')]);
  const active=memberships.find(m=>m.status==='ACTIVE');
  $('#content').innerHTML=clientHeading('Абонемент для вашего ритма','Выберите подходящий тариф и оплатите его по ссылке или QR-коду.')+
    '<p class="test-banner"><strong>Тестовая оплата ЮKassa</strong> · Деньги не списываются. Покупки используются для демонстрации.</p>'+
    (active?'<section class="current-membership"><div><p class="eyebrow green">ВАШ АБОНЕМЕНТ</p><h3>'+esc(active.planName)+'</h3><p>Действует до '+dt(active.expiresAt)+'</p></div><button id="view-memberships">Мои абонементы →</button></section>':'')+
    (!catalog.paymentsConfigured?'<p class="warning">Онлайн-оплата пока недоступна. Администратор должен подключить тестовый магазин.</p>':'')+
    '<div class="plan-grid">'+catalog.plans.map((p,i)=>'<article class="plan-card '+(i===1?'featured':'')+'"><div class="plan-top"><span class="eyebrow">'+(i===1?'БОЛЬШЕ ВОЗМОЖНОСТЕЙ':'АБОНЕМЕНТ КЛУБА')+'</span>'+(i===1?'<span class="plan-popular">Выбор клуба</span>':'')+'</div>'+
    '<h3>'+esc(p.name)+'</h3><p class="plan-description">'+esc(p.description)+'</p><p class="plan-price">'+rub(p.price)+'</p><p class="muted">на '+p.durationDays+' дней</p><ul class="plan-features"><li>'+(p.visitLimit?p.visitLimit+' посещений':'Безлимитные посещения')+'</li><li>Активация после подтверждения оплаты</li><li>История покупок в личном кабинете</li></ul>'+
    '<button class="'+(i===1?'primary ':'')+'wide" data-buy-plan="'+p.id+'" data-request-key="'+crypto.randomUUID()+'"'+(catalog.paymentsConfigured?'':' disabled')+'>Купить абонемент <span>→</span></button></article>').join('')+'</div>'+
    '<section class="panel purchase-help"><h3>Как проходит покупка</h3><ol><li>Выберите тариф.</li><li>Откройте тестовую страницу оплаты кнопкой или отсканируйте QR камерой телефона.</li><li>Оплатите тестовой картой. После подтверждения сервера абонемент появится в вашем кабинете.</li></ol><p class="caption">QR содержит ссылку на страницу ЮKassa. Это не QR СБП для банковского приложения.</p></section>';
  $('#view-memberships')?.addEventListener('click',()=>{state.view='my-memberships';render();});
  $$('[data-buy-plan]').forEach(btn=>btn.addEventListener('click',async()=>{
    btn.disabled=true;
    try{
      const order=await api('/api/client/orders',{method:'POST',body:{planId:btn.dataset.buyPlan,requestKey:btn.dataset.requestKey}});
      await showPayment(order.id);
    }catch(e){notify(errorMessage(e),true);}finally{btn.disabled=false;}
  }));
}
async function renderMyMemberships(){
  const list=await api('/api/client/memberships');
  $('#content').innerHTML=clientHeading('Мои абонементы','Оплаченные абонементы и сроки их действия.','<button id="go-shop" class="primary">+ Купить абонемент</button>')+
    '<p class="test-banner">Все абонементы в этом проекте выданы за тестовые платежи. Реальные деньги не списываются.</p>'+
    (list.length?'<div class="membership-grid">'+list.map(m=>'<section class="panel membership-card"><div class="actions">'+badge(m.status,membershipStatusNames)+'<span class="tag">Тестовая покупка</span></div><h3>'+esc(m.planName)+'</h3><p>'+(m.visitLimit?'До '+m.visitLimit+' посещений':'Безлимитные посещения')+'</p><div class="detail-grid"><p><small>Начало</small>'+dt(m.startsAt)+'</p><p><small>Окончание</small>'+dt(m.expiresAt)+'</p></div><p class="caption">Заказ <span class="uuid">'+esc(m.orderId)+'</span></p></section>').join('')+'</div>':
      '<section class="panel empty"><h3>Пока нет абонементов</h3><p>Выберите тариф и завершите тестовую оплату.</p></section>');
  $('#go-shop').addEventListener('click',()=>{state.view='shop';render();});
}
function orderTable(p,admin=false){
  return '<section class="panel"><div class="table-wrap"><table><thead><tr><th>ЗАКАЗ / ТАРИФ</th>'+(admin?'<th>КЛИЕНТ</th>':'')+'<th>СУММА</th><th>СТАТУС</th><th>ДАТА</th><th>'+(admin?'ПЛАТЁЖ ЮKASSA':'ДЕЙСТВИЯ')+'</th></tr></thead><tbody>'+
    p.content.map(o=>'<tr><td><strong>'+esc(o.planName)+'</strong><small class="uuid">'+o.id+'</small><span class="tag">Тестовый</span></td>'+
    (admin?'<td>'+esc(o.memberName)+'</td>':'')+'<td>'+rub(o.amount)+'</td><td>'+badge(o.status,paymentNames)+'</td><td>'+dt(o.createdAt)+'</td><td>'+
    (admin?'<span class="uuid">'+esc(o.providerPaymentId||'—')+'</span>':o.status==='CREATED'?'<button data-order-retry="'+o.id+'">Создать платёж</button>':
    o.status==='PENDING'?'<button class="primary" data-order-pay="'+o.id+'">Оплатить / проверить</button>':o.status==='SUCCEEDED'?'<span class="success">Абонемент выдан</span>':'<span class="muted">Можно оформить новый заказ</span>')+'</td></tr>').join('')+
    (p.content.length?'':'<tr><td colspan="6" class="empty">Покупок пока нет.</td></tr>')+'</tbody></table></div>'+pagination(p)+'</section>';
}
async function renderMyOrders(){
  const p=await api('/api/client/orders?'+new URLSearchParams({page:state.page,size:state.size}));
  $('#content').innerHTML=clientHeading('Мои покупки','Проверяйте оплату и возвращайтесь к незавершённым заказам.')+orderTable(p);
  wirePagination(p);
  $$('[data-order-pay]').forEach(b=>b.addEventListener('click',()=>showPayment(b.dataset.orderPay).catch(e=>notify(errorMessage(e),true))));
  $$('[data-order-retry]').forEach(b=>b.addEventListener('click',async()=>{
    b.disabled=true;
    try{const o=await api('/api/client/orders/'+b.dataset.orderRetry+'/checkout',{method:'POST'});await showPayment(o.id);}
    catch(e){notify(errorMessage(e),true);}finally{b.disabled=false;}
  }));
  const returned=new URLSearchParams(location.search).get('order');
  if(returned && p.content.some(o=>o.id===returned)){
    history.replaceState({},'',location.pathname);await showPayment(returned);
  }
}
async function renderSales(){
  const p=await api('/api/admin/orders?'+new URLSearchParams({page:state.page,size:state.size}));
  $('#content').innerHTML=heading('Продажи абонементов','Заказы клиентов и подтверждённые тестовые платежи ЮKassa.')+orderTable(p,true);
  wirePagination(p);
}
async function showPayment(id){
  const o=await api('/api/client/orders/'+id);
  openModal('Оплата абонемента','<div id="payment-content"></div>');
  $('#modal-body').dataset.paymentOrder=id;
  const alive=()=>$('#modal').open&&$('#modal-body').dataset.paymentOrder===id;
  const draw=async order=>{
    if(!alive())return;
    clearTimeout(paymentPollTimer);
    if(order.status==='SUCCEEDED'){
      $('#payment-content').innerHTML='<section class="payment-success"><span class="payment-check">✓</span><h3>Тестовая оплата подтверждена</h3><p>Абонемент «'+esc(order.planName)+'» добавлен в ваш кабинет.</p><button id="open-my-memberships" class="primary">Посмотреть абонемент</button></section>';
      $('#open-my-memberships').addEventListener('click',()=>{closeModal();state.view='my-memberships';render();});return;
    }
    if(order.status==='CANCELED'){
      $('#payment-content').innerHTML='<p class="warning">Платёж отменён. Деньги не списаны, абонемент не выдан. Можно выбрать тариф и оформить новый заказ.</p>';return;
    }
    if(order.status!=='PENDING')throw new Error('Сначала создайте платёж из раздела «Мои покупки»');
    $('#payment-content').innerHTML='<div class="payment-summary"><div><p class="eyebrow green">ТЕСТОВАЯ ПОКУПКА</p><h3>'+esc(order.planName)+'</h3></div><strong>'+rub(order.amount)+'</strong></div>'+
      '<p class="test-banner">Деньги не списываются. Используйте только тестовую карту.</p>'+
      '<div class="qr-layout"><div id="payment-qr" class="qr-box"><span class="muted">Формируем QR…</span></div><div><h3>Откройте страницу оплаты</h3><p>Отсканируйте QR камерой телефона или нажмите кнопку на этом устройстве.</p>'+
      '<a class="button-link primary" id="open-provider" target="_blank" rel="noopener noreferrer" href="'+esc(order.checkoutUrl)+'">Открыть тестовую оплату ↗</a>'+
      '<p class="caption">QR-ссылка на ЮKassa, не банковский QR СБП. Ввод данных карты выполняется на странице платёжного сервиса.</p>'+
      '<details class="test-card-help"><summary>Данные тестовой карты</summary><p><strong>4111 1111 1111 1111</strong><br>Срок: любая будущая дата.<br>CVC: 123. Деньги не списываются.</p></details></div></div>'+
      '<div class="payment-check-row"><span class="muted" id="payment-status">Ожидаем подтверждение оплаты…</span><button id="refresh-payment">Проверить оплату</button></div><p id="payment-error" class="error-text" role="alert"></p>';
    const blob=await api('/api/client/orders/'+id+'/qr',{raw:true});
    if(!alive())return;
    if(paymentQrUrl)URL.revokeObjectURL(paymentQrUrl);paymentQrUrl=URL.createObjectURL(blob);
    const img=document.createElement('img');img.src=paymentQrUrl;img.alt='QR-ссылка на тестовую страницу оплаты абонемента';img.width=240;img.height=240;
    $('#payment-qr').replaceChildren(img);
    let tries=0,busy=false;
    const check=async()=>{
      if(!alive()||busy)return;
      busy=true;const btn=$('#refresh-payment');if(btn)btn.disabled=true;
      try{
        const fresh=await api('/api/client/orders/'+id+'/refresh',{method:'POST'});
        if(!alive())return;
        if(fresh.status!=='PENDING'){await draw(fresh);return;}
        $('#payment-status').textContent='Оплата пока не подтверждена · '+new Date().toLocaleTimeString('ru-RU');
        $('#payment-error').textContent='';
      }catch(e){if(alive()&&$('#payment-error'))$('#payment-error').textContent=errorMessage(e);}
      finally{
        busy=false;if(alive()&&$('#refresh-payment'))$('#refresh-payment').disabled=false;
        if(alive()&&$('#refresh-payment')&&++tries<120){clearTimeout(paymentPollTimer);paymentPollTimer=setTimeout(check,5000);}
      }
    };
    $('#refresh-payment').addEventListener('click',check);
    paymentPollTimer=setTimeout(check,1500);
  };
  await draw(o);
}
