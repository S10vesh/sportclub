package ru.mirea.fitness.android.net;
import com.google.gson.*;
import retrofit2.Response;
public final class ApiErrorUtil {
    private ApiErrorUtil(){}
    public static String message(Response<?> response){
        try{JsonObject o=JsonParser.parseString(response.errorBody().string()).getAsJsonObject();String text=o.has("message")?o.get("message").getAsString():"Ошибка HTTP "+response.code();
            if(o.has("errors")&&!o.get("errors").isJsonNull())text+="\n"+o.get("errors");return text;
        }catch(Exception e){return "Ошибка HTTP "+response.code();}
    }
    public static String throwable(Throwable error){return "Нет связи с сервером. Проверьте Docker и подключение к компьютеру.";}
}
