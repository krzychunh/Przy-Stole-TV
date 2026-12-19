package pl.przystole.tv;

import java.util.*;

final class Canasta extends Game {
    private static final long serialVersionUID = 1;
    final List<Integer> stock = new ArrayList<>(), discard = new ArrayList<>();
    final List<Map<Integer,List<Integer>>> books = new ArrayList<>();
    final List<List<Integer>> reds = new ArrayList<>();
    final int[] threshold, by = new int[108];
    final boolean[] previouslyLaid;
    final Set<Integer> startRanks = new HashSet<>();
    boolean laidThisTurn, usedOldRank;
    int startCanastas;

    Canasta(int seats, int first, List<Integer> scores) {
        super(seats, first);
        int sides = seats == 4 ? 2 : seats;
        threshold = new int[sides]; previouslyLaid = new boolean[seats];
        Arrays.fill(by, -1);
        for (int i=0;i<sides;i++) {
            books.add(new LinkedHashMap<Integer,List<Integer>>()); reds.add(new ArrayList<Integer>());
            int score = scores.get(i);
            threshold[i] = score < 0 ? 15 : score < 1500 ? 50 : score < 3000 ? 90 : 120;
        }
        for (int i=0;i<108;i++) stock.add(i);
        Collections.shuffle(stock, RANDOM);
        int perHand = seats == 4 ? 11 : seats == 3 ? 13 : 15;
        for (int i=0;i<perHand;i++) for (List<Integer> hand : hands) hand.add(pop(stock));
        do { discard.add(pop(stock)); } while (wild(top(discard)) || redThree(top(discard)));
        for (int s=0;s<seats;s++) {
            Iterator<Integer> cards = hands.get(s).iterator();
            while(cards.hasNext()) {
                int id = cards.next();
                if (redThree(id)) { cards.remove(); exposeRed(s,id); }
            }
            while(hands.get(s).size() < perHand) {
                int id = pop(stock);
                if (redThree(id)) exposeRed(s,id); else hands.get(s).add(id);
            }
        }
        phase = "canDraw"; note = "Dobierz ze stosu lub weź odkryty stos, wykładając jego wierzch.";
    }
    int side(int seat) { return hands.size()==4 ? seat%2 : seat; }
    int required() { return hands.size()==2 ? 2 : 1; }
    int drawCount() { return hands.size()==4 ? 1 : 2; }
    static boolean wild(int id) { return id >= 104 || rank(id) == 2; }
    static boolean redThree(int id) { return id < 104 && rank(id)==3 && (suit(id)==1 || suit(id)==2); }
    static boolean regular(int id) { return !wild(id) && rank(id)!=3; }
    static int value(int id) {
        if(id>=104) return 50;
        int r=rank(id);
        return r==1 || r==2 ? 20 : r>=8 ? 10 : 5;
    }
    static int wildCount(List<Integer> group) {
        int n=0; for(int id:group) if(wild(id)) n++; return n;
    }
    static int canastas(Map<Integer,List<Integer>> groups) {
        int n=0; for(List<Integer> group:groups.values()) if(group.size()>=7) n++; return n;
    }
    private void exposeRed(int seat,int id) { reds.get(side(seat)).add(id); by[id]=seat; }
    boolean frozen(int seat) {
        if(books.get(side(seat)).isEmpty()) return true;
        for(int id:discard) if(wild(id) || redThree(id)) return true;
        return false;
    }
    // Only the top discard can participate in the opening. The rest becomes accessible after committing it.
    List<Integer> proof(int seat) {
        List<Integer> hand=hands.get(seat);
        if(discard.isEmpty() || (hand.size()==1 && discard.size()==1)) return null;
        int top=top(discard), r=rank(top);
        if(!regular(top)) return null;
        boolean frozen=frozen(seat);
        List<Integer> proof=new ArrayList<>();
        if(!frozen && books.get(side(seat)).containsKey(r)) return proof;
        int substitute=-1;
        for(int id:hand) {
            if(regular(id) && rank(id)==r) { proof.add(id); if(proof.size()==2) return proof; }
            if(wild(id) && (substitute<0 || value(id)<value(substitute))) substitute=id;
        }
        if(!frozen && proof.size()==1 && substitute>=0) { proof.add(substitute); return proof; }
        return null;
    }
    boolean mustTake(int seat) {
        return stock.isEmpty() && !discard.isEmpty() && !frozen(seat) && regular(top(discard))
                && books.get(side(seat)).containsKey(rank(top(discard))) && proof(seat)!=null;
    }
    static final class Group {
        final int rank;
        final List<Integer> cards;
        Group(int rank,List<Integer> cards) { this.rank=rank; this.cards=copy(cards); }
    }
    static List<Group> parse(String text) {
        List<Group> groups=new ArrayList<>();
        if(text==null || text.isEmpty()) return groups;
        need(text.length()<=750,"Zbyt wiele kart w jednym ruchu.");
        for(String part:text.split("\\|",-1)) {
            String[] pair=part.split(":",-1);
            need(pair.length==2,"Wybierz wartość układu.");
            groups.add(new Group(integer(pair[0]),ids(pair[1])));
        }
        return groups;
    }
    static final class Plan {
        final Map<Integer,List<Integer>> after=new LinkedHashMap<>();
        final List<Integer> hand, placed=new ArrayList<>();
        Plan(Map<Integer,List<Integer>> books,List<Integer> cards) {
            for(Map.Entry<Integer,List<Integer>> e:books.entrySet()) after.put(e.getKey(),copy(e.getValue()));
            hand=copy(cards);
        }
        void add(int rank,List<Integer> cards) {
            need(rank>=1 && rank<=13 && rank!=2,"Wybierz wartość układu.");
            List<Integer> group=after.get(rank);
            if(group==null) { group=new ArrayList<>(); after.put(rank,group); }
            for(int id:cards) {
                need(!redThree(id) && (wild(id) || Game.rank(id)==rank),"Układ musi mieć jedną wartość.");
                need(hand.remove((Integer)id),"Karta jest już użyta albo nie należy do Twojej ręki.");
                group.add(id); placed.add(id);
            }
        }
    }
    Plan preview(int seat,List<Group> groups,boolean take) {
        int team=side(seat);
        Map<Integer,List<Integer>> current=books.get(team);
        Plan plan=new Plan(current,hands.get(seat));
        if(take) {
            List<Integer> proof=proof(seat);
            need(proof!=null,"Do wzięcia stosu potrzebujesz pasujących kart z ręki.");
            int face=top(discard);
            List<Integer> base=copy(proof); base.add(face); plan.hand.add(face);
            plan.add(rank(face),base);
        }
        for(Group group:groups) plan.add(group.rank,group.cards);
        need(!plan.placed.isEmpty(),"Wybierz karty do wyłożenia.");
        for(Map.Entry<Integer,List<Integer>> e:plan.after.entrySet()) {
            List<Integer> cards=e.getValue();
            int wild=wildCount(cards);
            need(cards.size()>=3 && cards.size()-wild>=2 && wild<=3,
                    "Układ wymaga 3 kart, w tym 2 naturalnych. Dopuszczalne są najwyżej 3 zastępcze.");
            if(e.getKey()==3) need(wild==0,"Czarne trójki wykłada się bez kart zastępczych.");
        }
        int remaining=plan.hand.size();
        if(take) for(int i=0;i<discard.size()-1;i++) if(!redThree(discard.get(i))) remaining++;
        int completed=canastas(plan.after);
        need(remaining>1 || completed>=required(),"Zostaw kartę do odrzucenia i kartę na ręce, aż uzbierasz wymaganą liczbę kanast.");
        if(plan.after.containsKey(3)) need(remaining<=1,"Czarne trójki możesz wyłożyć przy zamknięciu.");
        if(current.isEmpty()) {
            int points=0; for(int id:plan.placed) points+=value(id);
            need(points>=threshold[team] || (!take && remaining<=1 && completed>=required()),
                    "Otwarcie wymaga "+threshold[team]+" pkt. Przygotuj kilka układów razem.");
        }
        return plan;
    }
    private void commitMeld(Table t,int seat,List<Group> groups,boolean take) {
        int team=side(seat);
        Plan plan=preview(seat,groups,take);
        books.set(team,plan.after); hands.set(seat,plan.hand);
        for(int id:plan.placed) by[id]=seat;
        for(Group group:groups) if(startRanks.contains(group.rank)) usedOldRank=true;
        laidThisTurn=true;
        if(take) {
            if(startRanks.contains(rank(top(discard)))) usedOldRank=true;
            pop(discard);
            List<Integer> received=new ArrayList<>();
            for(int id:discard) {
                if(redThree(id)) exposeRed(seat,id); else { plan.hand.add(id); received.add(id); }
            }
            discard.clear(); markDraw(seat,received,t.version+1);
        }
        phase="canLay";
        note=t.names.get(seat)+(take?" bierze odkryty stos.":" wykłada karty.");
        if(plan.hand.isEmpty()) finish(t,seat);
    }
    private void draw(Table t,int seat) {
        if(stock.isEmpty()) {
            need(!mustTake(seat),"Weź odkryty stos. Wierzch pasuje do otwartego układu.");
            finish(t,-1); return;
        }
        List<Integer> received=new ArrayList<>();
        while(received.size()<drawCount() && !stock.isEmpty()) {
            int id=pop(stock);
            if(redThree(id)) exposeRed(seat,id); else received.add(id);
        }
        hands.get(seat).addAll(received); markDraw(seat,received,t.version+1);
        if(received.isEmpty()) { finish(t,-1); return; }
        phase="canLay"; note=t.names.get(seat)+" dobiera ze stosu.";
    }
    private void finish(Table t,int out) {
        int[] teamScore=new int[books.size()];
        for(int i=0;i<books.size();i++) {
            Map<Integer,List<Integer>> groups=books.get(i);
            for(List<Integer> cards:groups.values()) {
                for(int id:cards) teamScore[i]+=value(id);
                if(cards.size()>=7) teamScore[i]+=wildCount(cards)==0?500:300;
            }
            int n=reds.get(i).size(), redBonus=n==4?800:100*n;
            teamScore[i]+=groups.isEmpty()?-redBonus:redBonus;
        }
        for(int i=0;i<hands.size();i++) for(int id:hands.get(i)) teamScore[side(i)]-=value(id);
        if(out>=0) {
            boolean concealed=!previouslyLaid[out] && !usedOldRank && canastas(books.get(side(out)))>startCanastas;
            teamScore[side(out)]+=concealed?200:100;
        }
        int[] scores=new int[hands.size()];
        for(int i=0;i<scores.length;i++) scores[i]=teamScore[side(i)];
        t.finish(scores,out<0?"Skończył się stos zakryty.":t.names.get(out)+" zamyka rozdanie.");
    }
    @Override void move(Table t,int seat,String act,Map<String,String> p) {
        if(phase.equals("canDraw")) {
            if(act.equals("canDraw")) { draw(t,seat); return; }
            need(act.equals("canTake"),"Najpierw dobierz albo weź odkryty stos.");
            commitMeld(t,seat,parse(p.get("groups")),true); return;
        }
        need(phase.equals("canLay"),"Rozdanie jest zakończone.");
        if(act.equals("canMeld")) { commitMeld(t,seat,parse(p.get("groups")),false); return; }
        need(act.equals("canDiscard"),"Wyłóż układ lub odrzuć jedną kartę.");
        int id=integer(p.get("card")); List<Integer> hand=hands.get(seat);
        need(hand.contains(id),"Wybierz kartę z ręki.");
        need(hand.size()>1 || canastas(books.get(side(seat)))>=required(),"Do zamknięcia brakuje kanasty.");
        hand.remove((Integer)id); discard.add(id);
        if(hand.isEmpty()) { finish(t,seat); return; }
        previouslyLaid[seat]|=laidThisTurn; laidThisTurn=false; usedOldRank=false;
        turn=(seat+1)%hands.size(); phase="canDraw";
        startRanks.clear(); startRanks.addAll(books.get(side(turn)).keySet());
        startCanastas=canastas(books.get(side(turn)));
        note=t.names.get(seat)+" odrzuca kartę.";
    }
    @Override Map<String,Object> details(int seat) {
        List<Map<String,Object>> melds=new ArrayList<>();
        for(int team=0;team<books.size();team++) for(Map.Entry<Integer,List<Integer>> e:books.get(team).entrySet()) {
            List<Integer> authors=new ArrayList<>(); for(int id:e.getValue()) authors.add(by[id]);
            melds.add(fields("owner",team,"rank",e.getKey(),"cards",copy(e.getValue()),"by",authors,"clean",wildCount(e.getValue())==0));
        }
        Map<String,Object> v=fields("stock",stock.size(),"discard",discard.isEmpty()?-1:top(discard),"pileSize",discard.size(),
                "melds",melds,"reds",reds,"required",required(),"drawCount",drawCount(),"teams",hands.size()==4,
                "frozen",turn>=0 && frozen(turn),"threshold",values(threshold));
        if(seat>=0 && seat==turn && phase.equals("canDraw")) {
            v.put("proof",proof(seat)); v.put("mustTake",mustTake(seat));
        }
        return v;
    }
    @Override Command chooseBotMove() { return CanastaBot.choose(this); }
}
