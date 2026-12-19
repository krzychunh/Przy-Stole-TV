package pl.przystole.tv;

import java.util.*;
import static pl.przystole.tv.RegulyTest.*;

public final class BotyTest {
    static Table solo(String mode, int bots) {
        Table t = new Table();
        t.host("mode",p("mode",mode)); t.join("Kasia",t.pin,Table.secret());
        for (int i=0;i<bots;i++) t.host("addBot",p());
        t.host("startWithBots",p()); return t;
    }
    static void lobby() {
        Table t=new Table();
        t.host("addBot",p());t.host("addBot",p());t.host("addBot",p());
        ok(t.humans()==0 && t.seat(null)==-1 && t.seat("Bot 1")==-1);
        bad(()->t.host("addBot",p()));bad(()->t.host("startWithBots",p()));
        String key=Table.secret();t.join("Ela",t.pin,key);ok(t.seat(key)==3);
        t.host("remove",p("seat","1"));ok(t.seat(key)==2 && t.isBot(1));
        t.host("mode",p("mode","tysiac")); t.host("start",p());
        bad(()->t.host("addBot",p())); bad(()->t.remove(0));
        ok(!t.view(-1,false,"").containsKey("game") && !t.game.view(-1).containsKey("hand"));
        t.host("reset",p());t.host("mode",p("mode","remik"));t.join("bot 1",t.pin,key);
        bad(()->t.host("start",p()));t.host("startWithBots",p());
        ok(t.names.get(1).equals("Bot 2") && t.isBot(1) && t.humans()==1);
    }
    static void decisions() {
        Table t=solo("tysiac",0);Tysiac g=(Tysiac)t.game;g.turn=1;g.declarer=0;
        List<Integer> hand=g.hands.get(1);hand.clear(); Collections.addAll(hand,24,25,0,13,26,39,9);
        ok(g.chooseBotMove().action.equals("bid"));
        g.phase="give"; Collections.addAll(hand,8,21,34);
        Game.Command give=g.chooseBotMove();List<Integer> sent=Game.ids(give.params.get("cards"));
        ok(sent.size()==2 && !sent.contains(24) && !sent.contains(25));
        g.phase="trick";g.turn=1;g.trick.clear();
        Game.Command marriage=g.chooseBotMove();ok(marriage.params.get("meld").equals("1") && marriage.params.get("card").equals("24"));
        g.hands.get(0).clear();g.hands.get(2).clear();
        ok(marriage.params.equals(g.chooseBotMove().params));

        t=solo("remik",1);Remik r=(Remik)t.game;r.turn=1;r.phase="lay";
        hand=r.hands.get(1);hand.clear();Collections.addAll(hand,21,22,23,11,24,37,42);
        Game.Command opening=r.chooseBotMove();ok(opening.action.equals("meld") && opening.params.get("groups").contains("|"));
        t.playBot();ok(r.opened[1] && hand.equals(Arrays.asList(42)));t.playBot();ok(t.phase().equals("result"));
        t.host("next",p());r=(Remik)t.game;r.turn=1;r.phase="lay";r.opened[1]=true;
        r.melds.add(Remik.Meld.resolve(Arrays.asList(8,104,10),-1));
        hand=r.hands.get(1);hand.clear();Collections.addAll(hand,9,38,64,42);
        ok(r.chooseBotMove().action.equals("swap"));t.playBot();ok(r.swappedJoker==104);
        t.playBot();ok(r.swappedJoker<0 && hand.equals(Arrays.asList(42)));
        t.playBot();ok(t.phase().equals("result"));
        t.host("next",p());r=(Remik)t.game;r.turn=1;r.opened[1]=true;
        r.melds.add(Remik.Meld.resolve(Arrays.asList(10,11,12),-1));hand=r.hands.get(1);hand.clear();hand.add(45);
        r.discard.clear();r.discard.add(0);Game.Command draw=r.chooseBotMove();ok(draw.params.get("from").equals("discard"));
        Collections.reverse(r.stock);Collections.reverse(r.hands.get(0));
        ok(draw.params.equals(r.chooseBotMove().params));t.playBot();ok(r.chooseBotMove().action.equals("attach"));
        t.playBot();t.playBot();ok(t.phase().equals("result"));
    }
    static int match(String mode, int count) {
        Table t=solo(mode,count-1);int turns=0,handMoves=0;
        while(!t.phase().equals("over")) {
            if(t.phase().equals("result")) {
                if(t.round>500)throw new AssertionError("Mecz przekroczył 500 rozdań: "+mode);
                t.host("next",p());handMoves=0;continue;
            }
            if(++handMoves>2000) throw new AssertionError("Rozdanie nie kończy się: "+mode+" / "+count+" / "+t.phase());
            if(t.botTurn())t.playBot();
            else {Game.Command cmd=t.game.chooseBotMove();t.player(t.game.turn,cmd.action,cmd.params);}
            turns++;
        }
        ok(t.scores.size()==t.round && t.totals().size()==count);
        if(mode.equals("remik"))ok(t.round==5);else ok(Collections.max(t.totals())>=1000);
        t.host("reset",p());ok(t.humans()==0 && !t.botTurn() && t.archive.size()==1);
        return turns;
    }
    public static void main(String[] args) {
        lobby();decisions();
        int repeats=args.length>0?Integer.parseInt(args[0]):2, moves=0;
        for(int i=0;i<repeats;i++){
            for(int count=2;count<=4;count++) moves+=match("remik",count);
            moves+=match("tysiac",3);
        }
        System.out.println("OK: "+repeats*4+" pełnych meczów, "+moves+" legalnych ruchów, obsada stołu, otwarcie, joker i meldunek.");
    }
}
