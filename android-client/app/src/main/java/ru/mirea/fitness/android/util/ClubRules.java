package ru.mirea.fitness.android.util;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

public final class ClubRules {
    private ClubRules(){}
    public static final String[] STATUSES={"PLANNED","CONFIRMED","COMPLETED","CANCELLED"};
    public static String label(String code){
        if(code==null)return "—";
        return switch(code){
            case "PLANNED"->"Запланирована";case "CONFIRMED"->"Подтверждена";case "COMPLETED"->"Завершена";case "CANCELLED", "CANCELED"->"Отменена";
            case "NORMAL"->"Обычная";case "INTENSE"->"Интенсивная";case "HIGH"->"Высокая";
            case "VIEWER"->"Наблюдатель";case "EDITOR"->"Редактор";case "ADMIN"->"Администратор";case "CLIENT"->"Клиент";
            case "CREATED"->"Платёж не создан";case "PENDING"->"Ожидает оплаты";case "SUCCEEDED"->"Оплачено";
            case "ACTIVE"->"Действует";case "SCHEDULED"->"Начнётся позже";case "EXPIRED"->"Истёк";
            case "BASIC"->"Базовый";case "PREMIUM"->"Премиум";case "ANNUAL"->"Годовой";default->code;
        };
    }
    public static String passwordError(String value){
        if(value==null||value.length()<12||value.getBytes(StandardCharsets.UTF_8).length>72)return "Пароль: от 12 символов, максимум 72 байта";
        if(!value.matches("(?s).*[A-Z].*")||!value.matches("(?s).*[a-z].*")||!value.matches("(?s).*[0-9].*")||!value.matches("(?s).*[^A-Za-z0-9].*"))return "Нужны большая и маленькая латинские буквы, цифра и спецсимвол";
        return null;
    }
    public static int duration(String raw){int n;try{n=Integer.parseInt(raw.trim());}catch(Exception e){throw new IllegalArgumentException("Введите целое число минут");}if(n<30||n>240)throw new IllegalArgumentException("Длительность от 30 до 240 минут");return n;}
    public static Set<String> tags(String raw){Set<String> result=new LinkedHashSet<>();for(String p:raw.split(",")){String t=p.trim();if(t.isEmpty())continue;if(t.length()>40||t.contains("|")||t.contains("\n")||t.contains("\r"))throw new IllegalArgumentException("Некорректный тег");result.add(t);}if(result.size()>20)throw new IllegalArgumentException("Максимум 20 тегов");return result;}
    public static String date(String value){if(value==null)return "—";try{return java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(value));}catch(Exception e){return value.replace('T',' ');}}
    public static String money(double value){return String.format(Locale.forLanguageTag("ru-RU"),"%,.2f ₽",value);}
}
