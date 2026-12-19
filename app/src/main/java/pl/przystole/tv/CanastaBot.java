package pl.przystole.tv;

import java.util.*;
import static pl.przystole.tv.Game.*;
import static pl.przystole.tv.Canasta.*;

final class CanastaBot {
    private CanastaBot() {}
    static Command choose(Canasta g) {
        int seat=g.turn;
        if(g.phase.equals("canDraw")) {
            if(g.proof(seat)!=null) {
                List<Group> groups=proposal(g,seat,true);
                if(groups!=null) return new Command("canTake","groups",wire(groups));
            }
            return new Command("canDraw");
        }
        List<Group> groups=proposal(g,seat,false);
        if(groups!=null) return new Command("canMeld","groups",wire(groups));
        List<Integer> hand=g.hands.get(seat);
        int[] ranks=new int[14];
        for(int id:hand) if(!wild(id)) ranks[rank(id)]++;
        int lowest=Integer.MAX_VALUE, choice=hand.get(0);
        for(int id:hand) {
            int r=rank(id);
            int keep=wild(id)?120: r==3?-8: 8*ranks[r] - value(id)/5;
            if(keep<lowest) { lowest=keep; choice=id; }
        }
        return new Command("canDiscard","card",""+choice);
    }
    static String wire(List<Group> groups) {
        StringJoiner result=new StringJoiner("|");
        for(Group group:groups) {
            StringJoiner cards=new StringJoiner(",");
            for(int id:group.cards) cards.add(""+id);
            result.add(group.rank+":"+cards);
        }
        return result.toString();
    }
    private static List<Group> proposal(Canasta g,int seat,boolean take) {
        Map<Integer,List<Integer>> existing=g.books.get(g.side(seat));
        List<Integer> hand=copy(g.hands.get(seat)), wilds=new ArrayList<>();
        int[] sizes=new int[14], usedWild=new int[14];
        for(Map.Entry<Integer,List<Integer>> group:existing.entrySet()) {
            sizes[group.getKey()]=group.getValue().size(); usedWild[group.getKey()]=wildCount(group.getValue());
        }
        if(take) {
            List<Integer> proof=g.proof(seat);
            int r=rank(top(g.discard)); hand.removeAll(proof);
            sizes[r]+=1+proof.size(); usedWild[r]+=wildCount(proof);
        }
        Map<Integer,List<Integer>> natural=new LinkedHashMap<>();
        for(int id:hand) {
            if(wild(id)) wilds.add(id);
            else natural.computeIfAbsent(rank(id),k->new ArrayList<>()).add(id);
        }
        wilds.sort(Comparator.comparingInt(Canasta::value).reversed());
        List<Integer> order=new ArrayList<>(natural.keySet());
        for(int r:existing.keySet()) if(!order.contains(r)) order.add(r);
        order.sort((a,b)->Integer.compare(sizes[b]+natural.getOrDefault(b,Collections.emptyList()).size(),
                                          sizes[a]+natural.getOrDefault(a,Collections.emptyList()).size()));
        List<Group> groups=new ArrayList<>();
        List<Integer> black=null;
        for(int r:order) {
            List<Integer> cards=copy(natural.getOrDefault(r,Collections.emptyList()));
            if(r==3) { if(cards.size()>=3) black=cards; continue; }
            int base=sizes[r]+cards.size();
            if(sizes[r]==0 && (base<2 || (base==2 && wilds.isEmpty()))) continue;
            int extra=Math.min(3-usedWild[r],wilds.size());
            // Complete a canasta, or open a pair with a substitute; save scarce wilds otherwise.
            int use=base<7 && base+extra>=7 ? 7-base : base==2 ? 1 : 0;
            if(existing.isEmpty() && base>=2 && base<7 && take==false && extra>use)
                use=Math.min(extra,7-base);
            for(int n=0;n<use;n++) cards.add(wilds.remove(0));
            if(!cards.isEmpty()) groups.add(new Group(r,cards));
        }
        if(black!=null) groups.add(new Group(3,black));
        // Reserve enough cards to discard legally. Every proposed move is checked by the same rules as a phone.
        while(!groups.isEmpty() || take) {
            try { g.preview(seat,groups,take); return groups; }
            catch(IllegalArgumentException notYetLegal) {
                if(groups.isEmpty()) break;
                Group last=groups.get(groups.size()-1);
                int min=sizes[last.rank]>0?1:3;
                if(last.cards.size()>min) last.cards.remove(last.cards.size()-1);
                else groups.remove(groups.size()-1);
            }
        }
        return null;
    }
}
