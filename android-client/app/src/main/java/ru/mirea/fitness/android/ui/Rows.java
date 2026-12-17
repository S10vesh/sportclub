package ru.mirea.fitness.android.ui;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.RecyclerView;
import java.util.*;
import java.util.function.*;

/** RecyclerView cards. Checked selection is represented in both text and accessibility state. */
public final class Rows<T> extends RecyclerView.Adapter<Rows.Holder> {
    private final List<T> items;private final Function<T,String> display;private final Consumer<T> click,longClick;
    public Rows(List<T> items,Function<T,String> display,Consumer<T> click,Consumer<T> longClick){this.items=items;this.display=display;this.click=click;this.longClick=longClick;}
    static final class Holder extends RecyclerView.ViewHolder {final TextView text;Holder(TextView v){super(v);text=v;}}
    @Override public Holder onCreateViewHolder(ViewGroup parent,int type){TextView t=new TextView(parent.getContext());t.setTextSize(16);int p=(int)(16*parent.getResources().getDisplayMetrics().density);t.setPadding(p,p,p,p);t.setBackgroundResource(android.R.drawable.list_selector_background);t.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));return new Holder(t);}
    @Override public void onBindViewHolder(Holder h,int position){T item=items.get(position);h.text.setText(display.apply(item));h.text.setOnClickListener(v->click.accept(item));h.text.setOnLongClickListener(v->{if(longClick==null)return false;longClick.accept(item);return true;});}
    @Override public int getItemCount(){return items.size();}
}
