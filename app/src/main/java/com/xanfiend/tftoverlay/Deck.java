package com.xanfiend.tftoverlay;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The deck the player picked before the game: champions, what each one is for,
 * the star to aim at, items and a note. Everything here is typed or tapped in by
 * the player; nothing is read from the game, so it never changes by itself.
 */
final class Deck {
    static final int MAX = 12, MAX_ITEMS = 3;
    /** What a champion does in the deck, in the order the list shows them. */
    static final int NONE=0, CARRY=1, SECOND=2, FRONT=3, TRAIT=4;
    static final int[] ROLES = {CARRY, SECOND, FRONT, TRAIT};

    static final class Unit {
        final String name;
        int role = NONE;
        int stars = 2;
        final List<String> items = new ArrayList<>();
        String note = "";
        Unit(String name){ this.name=name; }
        int cost(){ return Pool.costOf(name); }
        /** The second line of a list row: the items if there are any, else the role. */
        String line(){
            if(!items.isEmpty()){
                String first=ItemData.label(items.get(0));
                return items.size()==1 ? first : Loc.t(first+" +"+(items.size()-1), first+" 외 "+(items.size()-1));
            }
            return role==NONE ? Loc.t(cost()+"-cost", cost()+"코스트") : roleName(role);
        }
    }

    static String roleName(int r){
        switch(r){
            case CARRY:  return Loc.t("Carry", "주력");
            case SECOND: return Loc.t("Second carry", "보조 딜러");
            case FRONT:  return Loc.t("Front line", "앞줄");
            case TRAIT:  return Loc.t("For a trait", "특성용");
            default:     return Loc.t("None", "없음");
        }
    }

    private final SharedPreferences p;
    private final List<Unit> units = new ArrayList<>();

    Deck(Context c){
        p=c.getSharedPreferences("tft_deck", Context.MODE_PRIVATE);
        read(p.getString("units",""), units);
    }

    String title(){ return p.getString("title",""); }
    void setTitle(String t){ p.edit().putString("title", t==null?"":t.trim()).apply(); }

    /** Champions of the current set, carry first, then by cost. */
    List<Unit> list(){
        List<Unit> l=new ArrayList<>();
        for(Unit u : units) if(u.cost()>0) l.add(u);
        sort(l);
        return l;
    }
    static void sort(List<Unit> l){
        Collections.sort(l, new Comparator<Unit>(){
            public int compare(Unit a, Unit b){
                int ra=a.role==NONE?99:a.role, rb=b.role==NONE?99:b.role;
                if(ra!=rb) return ra-rb;
                if(a.cost()!=b.cost()) return b.cost()-a.cost();
                return a.name.compareTo(b.name);
            }
        });
    }
    int size(){ return list().size(); }
    Unit find(String name){ for(Unit u : units) if(u.name.equals(name)) return u; return null; }
    boolean has(String name){ return find(name)!=null; }

    /** Add or take out. Returns false when the deck is full. */
    boolean toggle(String name){
        Unit u=find(name);
        if(u!=null) units.remove(u);
        else { if(size()>=MAX) return false; units.add(new Unit(name)); }
        save(); return true;
    }
    /** Add or take out one of the items; false when the champion already carries three. */
    boolean toggleItem(Unit u, String item){
        if(u.items.contains(item)) u.items.remove(item);
        else { if(u.items.size()>=MAX_ITEMS) return false; u.items.add(item); }
        save(); return true;
    }
    void clear(){ units.clear(); p.edit().remove("title").apply(); save(); }
    void save(){ p.edit().putString("units", write(units)).apply(); }

    static String write(List<Unit> units){
        JSONArray a=new JSONArray();
        try{
            for(Unit u : units){
                JSONObject o=new JSONObject();
                o.put("n",u.name).put("r",u.role).put("s",u.stars).put("i",new JSONArray(u.items)).put("m",u.note);
                a.put(o);
            }
        }catch(org.json.JSONException e){ /* only thrown for NaN numbers */ }
        return a.toString();
    }
    /** Broken or older data is skipped, never fatal. */
    static void read(String s, List<Unit> into){
        into.clear();
        if(s==null || s.isEmpty()) return;
        try{
            JSONArray a=new JSONArray(s);
            for(int i=0;i<a.length();i++){
                JSONObject o=a.optJSONObject(i);
                String n=o==null ? "" : o.optString("n","");
                if(n.isEmpty()) continue;
                Unit u=new Unit(n);
                u.role=Math.max(NONE, Math.min(TRAIT, o.optInt("r",NONE)));
                u.stars=Math.max(1, Math.min(3, o.optInt("s",2)));
                JSONArray it=o.optJSONArray("i");
                for(int j=0; it!=null && j<it.length() && u.items.size()<MAX_ITEMS; j++) u.items.add(it.optString(j));
                u.note=o.optString("m","");
                into.add(u);
            }
        }catch(org.json.JSONException e){ into.clear(); }
    }
}
