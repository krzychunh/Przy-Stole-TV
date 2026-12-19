package pl.przystole.tv;

import java.util.*;
import static pl.przystole.tv.RegulyTest.*;

public final class NoweGryTest {
    static void set(List<Integer> cards,Integer... values) { cards.clear();Collections.addAll(cards,values); }
    static void move(Table t,int seat,String act,String... pairs) { t.player(seat,act,p(pairs));t.version++; }
    static void makao() {
        Table t=table("makao",3);
        Makao g=(Makao)t.game; g.turn=0;
        set(g.discard,4);set(g.hands.get(0),5,7);
        bad(()->move(t,1,"makaoPlay","card","5","call","1"));
        move(t,0,"makaoPlay","card","5");long event=g.missed[0];
        ok(g.turn==1 && g.calls==0 && event>0 && ((List<?>)g.details(2).get("reports")).size()==1);
        ok(((List<?>)g.details(0).get("reports")).isEmpty() && !g.details(-1).containsKey("reports"));
        bad(()->move(t,0,"reportMakao","target","0","event",""+event));
        bad(()->move(t,2,"reportMakao","target","0","event","0"));
        set(g.stock); // only one recyclable discard; the complete five-card penalty is still payable
        move(t,2,"reportMakao","target","0","event",""+event);
        ok(g.hands.get(0).size()==6 && g.turn==1 && g.missed[0]==0 && g.decks==2);
        bad(()->move(t,1,"reportMakao","target","0","event",""+event));
        ok(g.view(0).containsKey("recentDraw") && !g.view(-1).containsKey("recentDraw") && !g.view(1).containsKey("recentDraw"));
        set(g.discard,3);set(g.hands.get(1),4,7);
        move(t,1,"makaoPlay","card","4","call","1");
        ok(g.calls==1 && g.called[1] && g.hands.get(1).size()==1 && g.turn==2);
        for(int s=0;s<3;s++) ok(((List<?>)g.details(s).get("reports")).isEmpty());
        bad(()->move(t,2,"reportMakao","target","1","event",""+t.version));
        set(g.hands.get(2),7,8);move(t,2,"makaoPlay","card","7");ok(g.missed[2]>0);
        long missed=g.missed[2];set(g.hands.get(0),8,30,47);
        bad(()->move(t,0,"makaoDraw"));ok(g.missed[2]==missed);
        move(t,0,"makaoPlay","card","8");ok(g.missed[2]==0);
        bad(()->move(t,1,"reportMakao","target","2","event",""+missed));
        set(g.discard,4);set(g.hands.get(0),1,0,9);set(g.hands.get(1),14,15,20);g.turn=0;
        move(t,0,"makaoPlay","card","1");move(t,1,"makaoPlay","card","14");ok(g.attack==4);
        int n=g.hands.get(2).size();move(t,2,"makaoDraw");ok(g.hands.get(2).size()==n+4 && g.attack==0);
        set(g.discard,5);move(t,0,"makaoPlay","card","0","suit","2","call","1");
        ok(g.requestedSuit==2 && !g.playable(20) && g.playable(31));
        set(g.discard,10);g.requestedSuit=-1;set(g.hands.get(1),10,20,7);
        bad(()->move(t,1,"makaoPlay","card","10","rank","2"));
        move(t,1,"makaoPlay","card","10","rank","8");ok(g.playable(7) && !g.playable(9));
        Table shortTable=table("makao",2);Makao two=(Makao)shortTable.game;two.turn=0;
        set(two.hands.get(0),3,5);set(two.hands.get(1),22,47);set(two.discard,4);
        move(shortTable,0,"makaoPlay","card","3");
        ok(two.pendingFours==0 && two.sleepAssigned[1]==1 && two.sleeping[1]==0 && two.effect.contains("śpisz tę kolejkę"));
        bad(()->move(shortTable,1,"makaoSleep"));
        ok(two.turn==0 && (long)two.details(0).get("waitMs")>0);
        bad(()->move(shortTable,0,"makaoPlay","card","5"));
        move(shortTable,1,"reportMakao","target","0","event",""+two.missed[0]);
        ok(two.hands.get(0).size()==6 && (long)two.details(0).get("waitMs")==0);
        set(two.stock,32);set(two.discard,40,1);two.attack=8;int decks=two.decks;
        move(shortTable,0,"makaoDraw");ok(two.hands.get(0).size()==8 && two.decks==decks && two.stock.isEmpty());
        move(shortTable,1,"makaoDraw");ok(two.decks==decks && two.stock.isEmpty() && two.turn==0);
    }
    static void specialCards() {
        Table t=table("makao",4);Makao g=(Makao)t.game;g.turn=0;
        set(g.discard,4);set(g.hands.get(0),3,16,5);set(g.hands.get(1),29,42,18,19);
        bad(()->move(t,0,"makaoPlay","cards","16,3"));
        bad(()->move(t,0,"makaoPlay","cards","3,3"));
        bad(()->move(t,0,"makaoPlay","cards","3,5"));
        move(t,0,"makaoPlay","cards","3,16","call","1");
        ok(g.calls==1 && g.called[0] && g.pendingFours==2 && g.turn==1 && g.effect.contains("dwie kolejki"));
        bad(()->move(t,1,"makaoDraw"));bad(()->move(t,1,"makaoPlay","card","18"));
        set(g.hands.get(2),22,38,47);List<Integer> hand=new ArrayList<>(g.hands.get(2));int pile=g.stock.size();
        move(t,1,"makaoPlay","cards","29,42");
        ok(g.turn==3 && g.pendingFours==0 && g.sleeping[2]==3 && g.sleepAssigned[2]==4 && g.effect.contains("odbija") &&
                g.effect.contains("śpisz przez cztery kolejki") && g.stock.size()==pile && g.hands.get(2).equals(hand));
        bad(()->move(t,2,"makaoSleep"));
        set(g.hands.get(3),43,19,34,4,0,1);set(g.hands.get(0),17,32,8,5,11,12);set(g.hands.get(1),18,33,9,31,44,45);
        int[][] cycles={{43,17,18},{19,32,33},{34,8,9},{4,5,31}};
        for(int i=0;i<cycles.length;i++){
            move(t,3,"makaoPlay","card",""+cycles[i][0]);move(t,0,"makaoPlay","card",""+cycles[i][1]);
            move(t,1,"makaoPlay","card",""+cycles[i][2]);
            ok(g.turn==(i<3?3:2) && g.sleeping[2]==Math.max(0,2-i) && g.hands.get(2).equals(hand));
        }
        ok(g.sleepAssigned[2]==0);
        Table manual=table("makao",2);Makao d=(Makao)manual.game;d.turn=0;
        set(d.discard,5);set(d.hands.get(0),3,12,17);set(d.hands.get(1),16,0,22);move(manual,0,"makaoPlay","card","3");
        ok(d.turn==1 && d.pendingFours==1);move(manual,1,"makaoSleep");
        ok(d.turn==0 && d.pendingFours==0 && d.hands.get(1).contains(16) && d.sleepAssigned[1]==1);
    }
    static void requests() {
        Table t=table("makao",3);Makao g=(Makao)t.game;g.turn=0;set(g.discard,5);
        set(g.stock,2,3,14,43,44);set(g.hands.get(0),0,10,6,9,47);
        set(g.hands.get(1),13,23,22,44,12,34);set(g.hands.get(2),8,17,7,48);
        move(t,0,"makaoPlay","card","0","suit","1");ok(g.effect.equals("Gracz 1 żąda koloru kier."));
        move(t,1,"makaoPlay","card","13","suit","2");ok(g.effect.equals("Gracz 2 zmienia żądany kolor na karo."));
        move(t,2,"makaoDraw");move(t,0,"makaoDraw");ok(g.requestedSuit==2 && !g.playable(23));
        move(t,1,"makaoPlay","card","34");ok(g.requestedSuit<0);
        g.turn=0;set(g.discard,4);set(g.hands.get(0),10,6,7,20);
        move(t,0,"makaoPlay","card","10","rank","7");ok(g.rankOwner==0 && g.effect.contains("żąda siódemek"));
        move(t,1,"makaoPlay","card","23","rank","10");ok(g.rankOwner==1 && g.effect.contains("zmienia żądanie na dziesiątki"));
        move(t,2,"makaoPlay","card","48");ok(g.requestedRank==10 && !g.playable(6));
        move(t,0,"makaoDraw");ok(g.requestedRank==10);
        move(t,1,"makaoPlay","card","22");ok(g.requestedRank<0 && g.rankOwner<0);
        set(g.discard,4);set(g.hands.get(2),10,20,45);set(g.hands.get(0),23,18,31);set(g.hands.get(1),12,38,51,6,7);
        move(t,2,"makaoPlay","card","10","rank","6");move(t,0,"makaoPlay","card","23","rank","13");
        ok(g.requestedRank==13 && g.playable(38) && !g.playable(12));
        bad(()->move(t,1,"makaoPlay","cards","38,12"));move(t,1,"makaoPlay","cards","38,51");ok(g.attack==0);
    }
    static void jackWithoutDemand() {
        Table t = table("makao", 3);
        Makao g = (Makao)t.game;
        g.turn = 0;
        set(g.discard, 4);
        set(g.hands.get(0), 10, 26, 6, 9);
        set(g.hands.get(1), 23, 49, 38);
        set(g.hands.get(2), 36, 17, 34);

        bad(() -> move(t, 0, "makaoPlay", "card", "10"));
        bad(() -> move(t, 0, "makaoPlay", "card", "10", "rank", "-2"));
        move(t, 0, "makaoPlay", "card", "10", "rank", "7");
        move(t, 1, "makaoPlay", "card", "23", "rank", "-1");
        ok(g.requestedRank == -1 && g.rankOwner == -1 && g.turn == 2);
        ok(g.effect.equals("Gracz 2 odwołuje żądanie.") && g.playable(17) && !g.playable(32));

        move(t, 2, "makaoPlay", "card", "36", "rank", "-1");
        ok(g.effect.equals("Gracz 3 zagrywa waleta bez żądania.") && g.rankOwner == -1);
        move(t, 0, "makaoPlay", "card", "26", "suit", "3");
        move(t, 1, "makaoPlay", "card", "49", "rank", "-1", "call", "1");
        ok(g.requestedSuit == -1 && g.requestedRank == -1 && g.rankOwner == -1);
        ok(g.effect.equals("Gracz 2 odwołuje żądanie.") && g.called[1]);

        Table botTable = table("makao", 2);
        Makao bot = (Makao)botTable.game;
        bot.turn = 0;
        set(bot.discard, 5);
        set(bot.hands.get(0), 10, 27);
        Game.Command play = bot.chooseBotMove();
        ok(play.params.get("rank").equals("-1"));
        botTable.player(0, play.action, play.params);
        ok(bot.called[0] && bot.requestedRank == -1 && bot.rankOwner == -1);
    }
    static void groupsAndDraw() {
        Table t=table("makao",3);Makao g=(Makao)t.game;g.turn=0;set(g.discard,5);set(g.stock,21,6);
        set(g.hands.get(0),19,32,22);
        move(t,0,"makaoDraw");ok(g.turn==0 && g.drawnOffer==6 && g.view(0).get("drawnOffer").equals(6));
        ok(!g.view(-1).containsKey("drawnOffer") && !g.view(1).containsKey("drawnOffer"));
        bad(()->move(t,0,"makaoDraw"));bad(()->move(t,0,"makaoPlay","cards","6,19"));bad(()->move(t,0,"makaoPlay","card","19"));
        move(t,0,"makaoPass");ok(g.turn==1 && g.drawnOffer==null && g.hands.get(0).size()==4);
        g.turn=0;bad(()->move(t,0,"makaoPlay","cards","19,6,32"));
        move(t,0,"makaoPlay","cards","6,19,32","call","1");ok(g.called[0] && g.discard.get(g.discard.size()-1)==32);
        set(g.discard,8);set(g.stock,19);set(g.hands.get(1),20);move(t,1,"makaoDraw");ok(g.turn==2 && g.drawnOffer==null);
        set(g.hands.get(2),19);set(g.stock,7);move(t,2,"makaoDraw");move(t,2,"makaoPlay","card","7","call","1");
        ok(g.turn==0 && g.called[2] && g.hands.get(2).size()==1);
        set(g.discard,10);set(g.hands.get(0),10,23);move(t,0,"makaoPlay","cards","23,10");
        ok(t.phase().equals("result") && g.effect.equals("Po makale!") && t.scores.get(0).get(0)==1 && g.requestedRank==-1);
    }
    static void combat() {
        Table t=table("makao",3);Makao g=(Makao)t.game;g.turn=0;
        set(g.discard,5);set(g.hands.get(0),1,14,9,10);set(g.hands.get(1),25,2,15,20,21);
        move(t,0,"makaoPlay","cards","1,14");ok(g.attack==4 && !g.playable(25) && !g.playable(2));
        move(t,1,"makaoPlay","card","15");ok(g.attack==7);move(t,2,"makaoDraw");ok(g.attack==0);
        set(g.discard,5);set(g.hands.get(0),12,9,10);set(g.hands.get(2),25,38,18,19);move(t,0,"makaoPlay","card","12");
        ok(g.turn==2 && g.attack==5 && !g.playable(1) && !g.playable(38));
        bad(()->move(t,2,"makaoPlay","cards","25,38"));move(t,2,"makaoPlay","card","25");ok(g.turn==0 && g.attack==10);
        move(t,0,"makaoDraw");ok(g.attack==0 && g.turn==1);
        set(g.hands.get(1),25,38,12,51,20,8);set(g.discard,22);
        move(t,1,"makaoPlay","cards","25,38,12,51");ok(g.attack==10 && g.turn==0 && g.lastCard==51);
    }
    static void resetBooks(Canasta g) {
        for(Map<Integer,List<Integer>> side:g.books) side.clear();
        for(List<Integer> red:g.reds) red.clear();
        g.turn=0;g.startRanks.clear();g.startCanastas=0;
    }
    static void canasta() {
        Table t=table("kanasta",4);Canasta g=(Canasta)t.game;resetBooks(g);
        set(g.hands.get(0),8,21,6,19,32,12,10);set(g.discard,104,34);g.phase="canDraw";
        ok(g.frozen(0) && g.proof(0).equals(Arrays.asList(8,21)));
        bad(()->move(t,0,"canTake"));ok(g.hands.get(0).size()==7 && g.discard.size()==2 && g.books.get(0).isEmpty());
        set(g.hands.get(0),8,21,9,22,35,12,10);
        move(t,0,"canTake","groups","10:9,22,35");
        ok(g.discard.isEmpty() && g.books.get(0).size()==2 && g.hands.get(0).contains(104));
        ok(!g.frozen(2) && g.frozen(1)); // partner already opened
        bad(()->move(t,0,"canMeld","groups","10:104,104"));
        bad(()->move(t,0,"canMeld","groups","8:12"));
        move(t,0,"canMeld","groups","10:104");
        move(t,0,"canDiscard","card","12");
        set(g.hands.get(1),8,104,12,22);set(g.discard,34);
        ok(g.proof(1)==null); // frozen against unopened side; one nine and a joker do not suffice
        g.books.get(1).put(8,new ArrayList<>(Arrays.asList(7,20,33)));
        ok(g.proof(1).equals(Arrays.asList(8,104)));
        set(g.discard,2);ok(g.proof(1)==null);
        set(g.discard,1);ok(g.proof(1)==null);
        Table two=table("kanasta",2);Canasta d=(Canasta)two.game;resetBooks(d);
        d.phase="canLay";d.books.get(0).put(9,new ArrayList<>(Arrays.asList(8,21,34,47,60,73,86)));
        set(d.hands.get(0),12);bad(()->move(two,0,"canDiscard","card","12"));
        d.books.get(0).put(8,new ArrayList<>(Arrays.asList(7,20,33,46,59,72,1)));
        set(d.reds.get(0),15,28,67,80);set(d.hands.get(1),104);
        d.startCanastas=2;move(two,0,"canDiscard","card","12");
        ok(two.phase().equals("result") && two.scores.get(0).equals(Arrays.asList(1850,-50)));
        // A final red three and a dry stock end the hand without allowing an invalid draw.
        Table dry=table("kanasta",4);Canasta e=(Canasta)dry.game;resetBooks(e);set(e.stock,15);
        move(dry,0,"canDraw");ok(dry.phase().equals("result") && e.reds.get(0).contains(15));
        Table lastTwo=table("kanasta",2);Canasta d2=(Canasta)lastTwo.game;resetBooks(d2);set(d2.stock,15,7);
        int before=d2.hands.get(0).size();move(lastTwo,0,"canDraw");
        ok(d2.phase.equals("canLay") && d2.reds.get(0).contains(15) && d2.hands.get(0).size()==before+1);
        Table race=table("kanasta",4);Canasta k=(Canasta)race.game;resetBooks(k);set(k.stock);set(k.discard,6);
        k.books.get(0).put(7,new ArrayList<>(Arrays.asList(19,32,45)));set(k.hands.get(0),9,10,11);
        bad(()->move(race,0,"canDraw"));move(race,0,"canTake");
        ok(k.books.get(0).get(7).contains(6) && k.phase.equals("canLay"));
    }
    static void conservation(Game game) {
        List<Integer> all=new ArrayList<>();
        for(List<Integer> h:game.hands) all.addAll(h);
        int size;
        if(game instanceof Canasta) {
            Canasta g=(Canasta)game;size=108;
            all.addAll(g.stock);all.addAll(g.discard);
            for(List<Integer> red:g.reds) all.addAll(red);
            for(Map<Integer,List<Integer>> side:g.books) for(List<Integer> group:side.values()) all.addAll(group);
        } else {
            Makao g=(Makao)game;size=52*g.decks;all.addAll(g.stock);all.addAll(g.discard);
        }
        ok(all.size()==size && new HashSet<>(all).size()==size && Collections.min(all)==0 && Collections.max(all)==size-1);
    }
    static int match(String mode,int players) {
        Table t=table(mode,players);
        int moves=0;conservation(t.game);
        while(!t.phase().equals("over")) {
            if(t.phase().equals("result")) { t.host("next",p());conservation(t.game);continue; }
            Game g=t.game;int seat=g.turn;Game.Command cmd=g.chooseBotMove();
            try { t.player(seat,cmd.action,cmd.params); }
            catch(Exception e) { throw new AssertionError(mode+" "+players+" places, "+g.phase+" "+cmd.action+" "+cmd.params,e); }
            t.version++;moves++;
            if(moves%8==0 || g.turn<0) conservation(g);
            if(moves>30000) throw new AssertionError("Mecz nie zakończył się: "+mode+" "+players+" "+t.totals());
        }
        ok(Collections.max(t.totals()) >= (mode.equals("makao")?3:5000));
        if(mode.equals("kanasta") && players==4) {
            ok(t.totals().get(0).equals(t.totals().get(2)) && t.totals().get(1).equals(t.totals().get(3)));
            if(!t.totals().get(0).equals(t.totals().get(1))) ok(t.result.contains("Wygrywa para"));
        }
        return moves;
    }
    public static void main(String[] args) {
        makao();specialCards();requests();jackWithoutDemand();groupsAndDraw();combat();canasta();int repeats=args.length>0?Integer.parseInt(args[0]):2, n=0;
        for(int i=0;i<repeats;i++) for(int players=2;players<=4;players++)
            for(String mode:Arrays.asList("makao","kanasta")) n+=match(mode,players);
        System.out.println("OK: deklaracja, +5, ważność zgłoszenia, żądania, pary, otwarcia, kanasty, punktacja, "+(6*repeats)+" meczów i "+n+" ruchów.");
    }
}
