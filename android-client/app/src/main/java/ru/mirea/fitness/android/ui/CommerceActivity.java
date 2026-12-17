package ru.mirea.fitness.android.ui;
import android.os.*;
import android.content.Intent;
import android.net.Uri;
import android.graphics.BitmapFactory;
import android.widget.*;
import java.util.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

/** Native membership shopping and QR checkout. Only the server can confirm payment. */
public final class CommerceActivity extends ClubActivity {
    private String view,orderId;private int page,checks;private boolean foreground;private boolean checking;
    private LinearLayout box;private TextView paymentStatus;private final Handler handler=new Handler(Looper.getMainLooper());private final Map<String,String> requests=new HashMap<>();
    private final Runnable poll=()->checkOrder(false);
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!requireSession())return;view=getIntent().getStringExtra("view");orderId=getIntent().getStringExtra("orderId");if(state!=null){page=state.getInt("page");view=state.getString("view",view);if(state.containsKey("orderId"))orderId=state.getString("orderId");String[] keys=state.getStringArray("requestPlans"),values=state.getStringArray("requestKeys");if(keys!=null&&values!=null)for(int i=0;i<keys.length;i++)requests.put(keys[i],values[i]);}if("sales".equals(view)?!user().isAdmin():!user().isClient()){finish();return;}screen("sales".equals(view)?"Продажи абонементов":"Кабинет клиента");load();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);b.putString("orderId",orderId);b.putString("view",view);b.putStringArray("requestPlans",requests.keySet().toArray(new String[0]));b.putStringArray("requestKeys",requests.values().toArray(new String[0]));}
    @Override protected void onStart(){super.onStart();foreground=true;checks=0;if(orderId!=null)handler.postDelayed(poll,1500);}
    @Override protected void onStop(){foreground=false;handler.removeCallbacks(poll);super.onStop();}
    private void clear(){content.removeAllViews();ScrollView scroll=new ScrollView(this);box=column();scroll.addView(box);content.addView(scroll);}
    private void load(){if(orderId!=null){send(rest().order(orderId),this::payment);return;}clear();text(box,"Тестовый магазин. Реальные деньги не списываются.");
        if("shop".equals(view))send(rest().catalog(),c->{if(!c.paymentsConfigured)text(box,"Тестовая оплата пока не настроена администратором.");for(Plan p:c.plans){LinearLayout card=column();box.addView(card);text(card,p.name).setTextSize(24);text(card,p.description+"\n"+p.durationDays+" дней · "+(p.visitLimit==null?"Безлимит":p.visitLimit+" посещений")+"\n"+ClubRules.money(p.price));String key=requests.computeIfAbsent(p.id,k->UUID.randomUUID().toString());var buy=button(card,"Купить",()->{});buy.setEnabled(c.paymentsConfigured);buy.setOnClickListener(v->{buy.setEnabled(false);send(rest().purchase(body("planId",p.id,"requestKey",key)),o->{requests.remove(p.id);openOrder(o.id);},e->{buy.setEnabled(true);error(e);});});}});
        else if("memberships".equals(view))send(rest().memberships(),items->{if(items.isEmpty())text(box,"Абонементов пока нет");for(Membership m:items){text(box,m.planName).setTextSize(22);text(box,ClubRules.label(m.status)+"\nС "+ClubRules.date(m.startsAt)+"\nПо "+ClubRules.date(m.expiresAt)+"\n"+(m.visitLimit==null?"Безлимит":m.visitLimit+" посещений"));}});
        else send("sales".equals(view)?rest().sales(page,20):rest().orders(page,20),p->{if(p.content.isEmpty()&&page>0&&page>=p.totalPages){page=Math.max(0,p.totalPages-1);load();return;}text(box,"Страница "+(page+1)+" / "+Math.max(1,p.totalPages));if(page>0)button(box,"← Назад",()->{page--;load();});if(page+1<p.totalPages)button(box,"Далее →",()->{page++;load();});for(Order o:p.content){LinearLayout card=column();box.addView(card);text(card,o.planName+" · "+ClubRules.money(o.amount)).setTextSize(20);text(card,ClubRules.label(o.status)+"\n"+ClubRules.date(o.createdAt)+("sales".equals(view)?"\nКлиент: "+o.memberName:""));if(!"sales".equals(view)){if("CREATED".equals(o.status))button(card,"Создать платёж повторно",()->send(rest().checkout(o.id),r->openOrder(r.id)));else button(card,"Открыть заказ",()->openOrder(o.id));}}});
    }
    private void openOrder(String id){startActivity(new Intent(this,CommerceActivity.class).putExtra("view","payment").putExtra("orderId",id));}
    private void payment(Order o){handler.removeCallbacks(poll);clear();text(box,o.planName).setTextSize(26);text(box,ClubRules.money(o.amount));text(box,"Тестовый платёж. Настоящая карта не требуется.");
        if("SUCCEEDED".equals(o.status)){text(box,"✓ Оплата подтверждена. Абонемент выдан.").setTextSize(22);button(box,"Мои абонементы",()->{orderId=null;view="memberships";load();});return;}
        if("CANCELED".equals(o.status)){text(box,"Платёж отменён. Абонемент не выдан.");return;}
        if("CREATED".equals(o.status)){button(box,"Повторить создание платежа",()->send(rest().checkout(o.id),this::payment));return;}
        ImageView image=new ImageView(this);image.setContentDescription("QR-ссылка на тестовую оплату ЮKassa");box.addView(image,new LinearLayout.LayoutParams(-1,dp(260)));
        send(rest().qr(o.id),response->{background(()->{try(okhttp3.ResponseBody body=response){return BitmapFactory.decodeStream(body.byteStream());}},image::setImageBitmap);});
        text(box,"QR открывает страницу оплаты ЮKassa. Можно оплатить на этом же устройстве кнопкой ниже.");button(box,"Открыть тестовую оплату",()->{try{Uri uri=Uri.parse(o.checkoutUrl);String host=uri.getHost();if(!"https".equals(uri.getScheme())||host==null||!(host.equals("yoomoney.ru")||host.endsWith(".yoomoney.ru")||host.equals("yookassa.ru")||host.endsWith(".yookassa.ru")))throw new IllegalArgumentException();startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception e){error("Не удалось открыть платёжную страницу");}});
        text(box,"Тестовая карта: 4111 1111 1111 1111\nСрок: 12/30 · CVC: 123");paymentStatus=text(box,"Ожидаем подтверждение оплаты…");button(box,"Проверить оплату",()->checkOrder(true));if(foreground&&checks<120)handler.postDelayed(poll,5000);
    }
    private void checkOrder(boolean manual){if(orderId==null||!foreground||checking)return;checking=true;handler.removeCallbacks(poll);String requestedOrder=orderId;send(rest().refreshOrder(requestedOrder),o->{checking=false;if(!requestedOrder.equals(orderId))return;if(!"PENDING".equals(o.status)){payment(o);return;}if(paymentStatus!=null)paymentStatus.setText("Оплата пока не подтверждена · "+java.time.LocalTime.now().withNano(0));if(++checks<120&&foreground)handler.postDelayed(poll,5000);},e->{checking=false;if(!requestedOrder.equals(orderId))return;if(paymentStatus!=null)paymentStatus.setText(e);if(manual)error(e);if(++checks<120&&foreground)handler.postDelayed(poll,5000);});}
}
