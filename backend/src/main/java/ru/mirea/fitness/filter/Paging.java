package ru.mirea.fitness.filter;
import org.springframework.data.domain.*;
import ru.mirea.fitness.error.ApiException;
import java.util.*;
public final class Paging {
    private Paging() {}
    public static Pageable of(int page,int size,String sort,Set<String> allowed) {
        if(page<0 || page>1000000 || size<1 || size>100) throw ApiException.bad("page >= 0; размер страницы от 1 до 100");
        String[] parts=sort.split(",",-1);
        if(parts.length>2 || !allowed.contains(parts[0]) || (parts.length==2 && !Set.of("asc","desc").contains(parts[1])))
            throw ApiException.bad("Недопустимая сортировка");
        Sort result=Sort.by(parts.length==2 && parts[1].equals("desc")?Sort.Direction.DESC:Sort.Direction.ASC,parts[0]);
        if(!parts[0].equals("id")) result=result.and(Sort.by("id"));
        return PageRequest.of(page,size,result);
    }
}
