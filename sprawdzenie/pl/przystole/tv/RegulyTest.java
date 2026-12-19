package pl.przystole.tv;

import java.util.*;
import static pl.przystole.tv.Game.*;

public final class RegulyTest {
    static void ok(boolean value) { if (!value) throw new AssertionError(); }
    static void bad(Runnable fn) { try { fn.run(); } catch(IllegalArgumentException good) { return; } throw new AssertionError("Expected rule rejection"); }
    static Map<String,String> p(String... args) {
        Map<String,String> p = new HashMap<>();
        for(int i=0;i<args.length;i+=2) p.put(args[i],args[i+1]);
        return p;
    }
    static Table table(String mode,int players) {
        Table t=new Table(); t.host("mode",p("mode",mode));
        for(int i=0;i<players;i++) t.join("Gracz "+(i+1),t.pin,Table.secret());
        t.host("start",p()); return t;
    }
    static void remik() {
        Table photo=table("remik",2);Remik photoHand=(Remik)photo.game;photoHand.turn=0;photoHand.phase="lay";
        photoHand.hands.get(0).clear();Collections.addAll(photoHand.hands.get(0),10,11,12,19,20,21,28,29,30,7);
        bad(()->photo.player(0,"meld",p("groups","10,11,12|28,29,30")));
        photo.player(0,"meld",p("groups","10,11,12|19,20,21|28,29,30"));
        ok(photoHand.opened[0] && photoHand.melds.size()==3 && photoHand.melds.get(0).points+photoHand.melds.get(1).points+photoHand.melds.get(2).points==66);
        ok(Remik.Meld.resolve(Arrays.asList(0,1,2),-1).points==6);
        ok(Remik.Meld.resolve(Arrays.asList(11,12,0),-1).points==31);
        bad(()->Remik.Meld.resolve(Arrays.asList(12,0,1),-1));
        bad(()->Remik.Meld.resolve(Arrays.asList(26,78,13),-1));
        bad(()->Remik.Meld.resolve(Arrays.asList(0,104,105),-1));
        Table t=table("remik",2);
        for(int round=1;round<=5;round++) {
            Remik g=(Remik)t.game; int s=g.turn; List<Integer> hand=g.hands.get(s); hand.clear();
            Collections.addAll(hand,21,22,23,11,24,37,8,104,10,9,38,50,64,42);
            g.phase="lay";
            bad(()->g.move(t,s,"meld",p("groups","21,22,23")));
            ok(!g.opened[s]&&g.melds.isEmpty()&&hand.size()==14);
            g.move(t,s,"meld",p("groups","21,22,23|11,24,37")); ok(g.opened[s]&&g.melds.size()==2);
            g.move(t,s,"meld",p("groups","8,104,10")); ok(g.melds.get(2).jokerFace()==9);
            g.move(t,s,"swap",p("cards","9","index","2")); ok(hand.contains(104));
            bad(()->g.move(t,s,"discard",p("card","42")));
            g.move(t,s,"undo",p()); ok(hand.contains(9)&&g.melds.get(2).joker()==104);
            g.move(t,s,"swap",p("cards","9","index","2"));
            g.move(t,s,"meld",p("groups","38,104,64"));
            ok(g.swappedJoker<0);
            g.move(t,s,"attach",p("index","1","cards","50"));
            g.move(t,s,"discard",p("card","42")); ok(t.scores.size()==round);
            if(round<5)t.host("next",p());
        }
    }
    static void fullRemik() {
        Table t=table("remik",3);
        for(int n=1;n<=5;n++) {
            Remik g=(Remik)t.game; int s=g.turn;
            g.hands.get(s).clear(); Collections.addAll(g.hands.get(s),21,22,23,11,24,37);
            g.stock.add(46); t.player(s,"draw",p("from","stock")); t.player(s,"meld",p("groups","21,22,23|11,24,37"));
            t.player(s,"discard",p("card","46"));
            ok(t.scores.size()==n && t.scores.get(n-1).get(s)==0);
            ok(t.phase().equals(n==5?"over":"result"));
            if(n<5)t.host("next",p());
        }
        t.host("reset",p());ok(t.archive.size()==1&&t.names.isEmpty()&&t.scores.isEmpty());
    }
    static void tysiac() {
        Tysiac g=new Tysiac(0); g.trick.add(21); g.trump=2;
        g.hands.set(0,new ArrayList<>(Arrays.asList(23,13,26,38))); ok(g.legal(0).equals(Arrays.asList(23,13)));
        g.trick.add(26);ok(g.legal(0).equals(Arrays.asList(23,13)));
        g.hands.set(0,new ArrayList<>(Arrays.asList(34,38,1)));ok(g.legal(0).equals(Arrays.asList(34,38)));
        g.trick.set(1,34);ok(g.legal(0).equals(Arrays.asList(38)));
        Table t=table("tysiac",3); int rounds=0; Random random=new Random(19);
        while(true){
            g=(Tysiac)t.game;
            if(rounds%2==1) t.player(g.turn,"bid",p("value","110"));
            while(g.phase.equals("auction"))t.player(g.turn,"pass",p());
            int s=g.turn;List<Integer> h=g.hands.get(s);
            ok(h.size()==10);t.player(s,"give",p("cards",h.get(0)+","+h.get(1)));t.player(s,"declare",p("value",String.valueOf(g.bid)));
            int marriagePoints=0;
            for(int play=0;play<24;play++){
                s=g.turn; List<Integer> allowed=g.legal(s);int id=allowed.get(random.nextInt(allowed.size()));
                boolean marry=g.trick.isEmpty()&&(rank(id)==12||rank(id)==13)&&Tysiac.hasPair(g.hands.get(s),suit(id));
                if(marry)marriagePoints+=new int[]{40,100,80,60}[suit(id)];
                t.player(s,"play",p("card",String.valueOf(id),"meld",marry?"1":"0"));
            }
            ok(g.raw[0]+g.raw[1]+g.raw[2]==120+marriagePoints);
            ok(g.tricks[0]+g.tricks[1]+g.tricks[2]==8 && t.scores.size()==++rounds);
            if(t.phase().equals("over") || rounds==40)break;
            t.host("next",p());
        }
    }
    static void finalContract() {
        Table t=table("tysiac",3); t.scores.add(Arrays.asList(900,810,790));
        Tysiac g=(Tysiac)t.game; g.phase="trick"; g.turn=0; g.declarer=0;
        for(List<Integer> h:g.hands) h.clear();
        for(int s=0;s<4;s++) {
            for(int r:new int[]{1,10}) g.hands.get(0).add(s*13+r-1);
            for(int r:new int[]{9,11}) g.hands.get(1).add(s*13+r-1);
            for(int r:new int[]{12,13}) g.hands.get(2).add(s*13+r-1);
        }
        for(int i=0;i<24;i++){int s=g.turn;int card=g.legal(s).get(0);t.player(s,"play",p("card",String.valueOf(card)));}
        ok(g.raw[0]==120 && t.phase().equals("over") && t.totals().equals(Arrays.asList(1000,810,790)));
        Table joint=table("tysiac",3);((Tysiac)joint.game).declarer=0;
        joint.scores.add(Arrays.asList(900,790,500));joint.finish(new int[]{100,240,0},"Koniec rozdania.");
        ok(joint.totals().equals(Arrays.asList(1000,1030,500)) && joint.priorityWinner==0 && joint.result.contains("Gracz 1."));
        joint.host("reset",p());ok(joint.priorityWinner==null && joint.archive.get(0).get("priorityWinner").equals(0));
    }
    public static void main(String[] args){remik();fullRemik();tysiac();finalContract();System.out.println("OK: Remik 51, jokery, pięć rozdań, Tysiąc do 1000 i archiwum.");}
}
