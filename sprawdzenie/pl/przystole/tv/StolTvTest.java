package pl.przystole.tv;

import java.util.*;
import static pl.przystole.tv.RegulyTest.*;

public final class StolTvTest {
    private static void placements(Remik.Meld m, int owner, int... who) {
        ok(m.owner()==owner && m.cards.size()==who.length);
        for(int i=0;i<who.length;i++) ok(m.contributor(i)==who[i]);
        Map<String,Object> publicGroup=m.view();
        ok(publicGroup.get("owner").equals(owner));
        ok(publicGroup.get("by").equals(Game.values(who)));
    }
    private static void remik() {
        Table t=table("remik",4);
        Remik g=(Remik)t.game;g.turn=2;g.phase="lay";
        List<Integer> hand=g.hands.get(2);hand.clear();
        Collections.addAll(hand,10,11,12,19,20,21,28,29,30,46);
        t.player(2,"meld",p("groups","10,11,12|19,20,21|28,29,30"));
        ok(g.melds.size()==3);
        for(Remik.Meld m:g.melds)placements(m,2,2,2,2);
        g.turn=0;g.opened[0]=true;
        hand=g.hands.get(0);hand.clear();Collections.addAll(hand,61,65,41);
        t.player(0,"attach",p("cards","61","index","0"));
        placements(g.melds.get(0),2,0,2,2,2);
        g.turn=3;g.opened[3]=true;
        hand=g.hands.get(3);hand.clear();Collections.addAll(hand,0,49);
        t.player(3,"attach",p("cards","0","index","0"));
        placements(g.melds.get(0),2,0,2,2,2,3);

        g.turn=1;g.opened[1]=true;
        hand=g.hands.get(1);hand.clear();Collections.addAll(hand,5,104,7,33);
        t.player(1,"meld",p("groups","5,104,7"));placements(g.melds.get(3),1,1,1,1);
        g.turn=3;hand=g.hands.get(3);hand.clear();Collections.addAll(hand,58,51,44);
        t.player(3,"swap",p("cards","58","index","3"));placements(g.melds.get(3),1,1,3,1);
        t.player(3,"undo",p());placements(g.melds.get(3),1,1,1,1);
        ok(g.melds.get(3).joker()==104);

        Map<String,Object> publicGame=g.view(-1);
        ok(!publicGame.containsKey("hand") && !publicGame.containsKey("hands") && !publicGame.containsKey("opened"));
        ok(g.view(3).get("hand").equals(hand));
        ok(!t.view(-1,false,"").containsKey("game"));
        g.turn=2;t.player(2,"discard",p("card","46"));
        ok(t.phase().equals("result") && g.melds.size()==4);
        t.host("next",p());ok(((Remik)t.game).melds.isEmpty());
    }
    private static void oldMeld() {
        Remik.Meld old=Remik.Meld.resolve(Arrays.asList(10,11,12),-1);
        placements(old,-1,-1,-1,-1);
        Remik.Meld extended=Remik.Meld.resolve(Arrays.asList(10,11,12,9),-1);
        extended.carryPlacements(old,0);
        placements(extended,-1,0,-1,-1,-1);
    }
    private static void botMeld() {
        Table t=BotyTest.solo("remik",1);Remik g=(Remik)t.game;g.turn=1;g.phase="lay";
        List<Integer> h=g.hands.get(1);h.clear();Collections.addAll(h,10,11,12,19,20,21,33);
        t.playBot();ok(g.melds.size()==2);for(Remik.Meld m:g.melds)placements(m,1,1,1,1);
    }
    private static void privateDraws() {
        Table t=table("remik",2);
        Remik g=(Remik)t.game;
        int first=g.turn, other=1-first;
        g.hands.get(first).clear(); Collections.addAll(g.hands.get(first),0,11);
        g.hands.get(other).clear(); Collections.addAll(g.hands.get(other),1,4);
        g.stock.add(52);
        ok(!g.view(first).containsKey("recentDraw"));
        bad(()->t.player(first,"draw",p("from","bad")));
        t.player(first,"draw",p("from","stock"));
        Map<?,?> stock=(Map<?,?>)g.view(first).get("recentDraw");
        ok(stock.get("card").equals(52) && g.hands.get(first).contains(0));
        long remaining=((Number)stock.get("remainingMs")).longValue();
        ok(remaining>0 && remaining<=5000 && !g.view(-1).containsKey("recentDraw") && !g.view(other).containsKey("recentDraw"));
        t.player(first,"discard",p("card","11"));
        t.player(other,"draw",p("from","discard"));
        ok(((Map<?,?>)g.view(first).get("recentDraw")).get("card").equals(52));
        ok(((Map<?,?>)g.view(other).get("recentDraw")).get("card").equals(11));
        t.player(other,"discard",p("card","11"));ok(!g.view(other).containsKey("recentDraw"));
    }
    public static void main(String[] args) {
        remik();oldMeld();botMeld();privateDraws();
        System.out.println("OK: układy na TV, joker i cofnięcie, bot, obydwa stosy, prywatne dobrania i poprzedni zapis.");
    }
}
