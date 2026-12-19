package pl.przystole.tv;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.*;

final class Makao extends Game {
    private static final long serialVersionUID = 1;
    final List<Integer> stock = new ArrayList<>(), discard = new ArrayList<>();
    final long[] missed; // The committed version that opened each seat's report window, zero when closed.
    final long[] reportReadyAt;
    final boolean[] called;
    int attack, requestedSuit = -1, requestedRank = -1, decks;
    long calls;
    int lastCard = -1, lastPlayer = -1;
    int pendingFours, rankOwner = -1;
    int[] sleeping, sleepAssigned;
    Integer drawnOffer; // Only the drawing player's phone receives this card's identity.
    List<Integer> lastGroup = Collections.emptyList();
    private transient boolean upgradePending;
    long lastMoveVersion, effectVersion;
    String effect = "";
    private static final String[] SUITS = {"pik","kier","karo","trefl"};
    private static final String[] RANKS_REQUESTED = {"piątek","szóstek","siódemek","ósemek","dziewiątek","dziesiątek"};
    private static final String[] RANKS_CHANGED = {"piątki","szóstki","siódemki","ósemki","dziewiątki","dziesiątki"};

    Makao(int seats, int first) {
        super(seats, first);
        phase = "makaoTurn";
        missed = new long[seats]; reportReadyAt = new long[seats]; called = new boolean[seats];
        sleeping = new int[seats]; sleepAssigned = new int[seats];
        addDeck();
        for (int i = 0; i < 5; i++) for (List<Integer> hand : hands) hand.add(pop(stock));
        for (int i = stock.size()-1; i >= 0; i--) {
            if (neutral(stock.get(i))) { discard.add(stock.remove(i)); break; }
        }
        note = "Dopasuj kolor lub wartość karty.";
    }
    private void readObject(ObjectInputStream stream) throws IOException, ClassNotFoundException {
        stream.defaultReadObject();
        if (sleeping == null) { // Version 0.6.0 has already skipped any four visible on its discard pile.
            sleeping = new int[hands.size()];
            rankOwner = requestedRank >= 0 ? lastPlayer : -1;
            effect = "";
        }
        if (sleepAssigned == null) {
            upgradePending = true;
            sleepAssigned = sleeping.clone();
            lastGroup = lastCard < 0 ? Collections.emptyList() : Collections.singletonList(lastCard);
            for (int i=0;i<missed.length;i++)
                if (i != lastPlayer || (lastMoveVersion > 0 && missed[i] != lastMoveVersion)) missed[i] = 0;
        }
    }
    boolean migrate(Table table) {
        if (!upgradePending) return false;
        upgradePending = false;
        if (turn >= 0 && pendingFours > 0 && !hasFour(turn))
            announceEffect(table, takeSleep(table, turn), "");
        return true;
    }
    private void addDeck() {
        int base = 52 * decks++;
        for (int i = 0; i < 52; i++) stock.add(base+i);
        Collections.shuffle(stock, RANDOM);
    }
    private int next(int seat, int step) { return Math.floorMod(seat + step, hands.size()); }
    static int force(int id) {
        int r = rank(id);
        if (r == 2 || r == 3) return r;
        return r == 13 && (suit(id) == 0 || suit(id) == 1) ? 5 : 0;
    }
    private static boolean neutral(int id) {
        int r = rank(id);
        return (r >= 5 && r <= 10) || (r == 13 && force(id) == 0);
    }
    private boolean hasFour(int seat) {
        for (int card : hands.get(seat)) if (rank(card) == 4) return true;
        return false;
    }
    boolean playable(int card) {
        if (drawnOffer != null) return drawnOffer == card;
        int face = top(discard), r = rank(card), s = suit(card);
        boolean match = r == rank(face) || s == suit(face);
        if (pendingFours > 0) return r == 4;
        if (attack > 0) {
            if (rank(face) == 13) return r == 13 && force(card) > 0;
            return (r == 2 || r == 3) && match;
        }
        if (requestedSuit >= 0) return r == 1 || s == requestedSuit;
        if (requestedRank >= 0) return r == 11 || (r == requestedRank && neutral(card));
        return match || r == 12 || rank(face) == 12;
    }
    private void clearCall(int seat) { missed[seat] = 0; called[seat] = false; }
    private int drawable() { return stock.size() + discard.size() - 1; }
    private long waitForReport(int seat) {
        if (seat != turn || missed[seat] == 0) return 0;
        return Math.max(0, Math.min(3000, reportReadyAt[seat] - System.currentTimeMillis()));
    }
    private int drawCards(Table t, int seat, int count) {
        clearCall(seat);
        List<Integer> drawn = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (stock.isEmpty()) {
                int top = pop(discard);
                stock.addAll(discard); discard.clear(); discard.add(top);
                if (stock.isEmpty()) addDeck();
                else Collections.shuffle(stock, RANDOM);
            }
            drawn.add(pop(stock));
        }
        hands.get(seat).addAll(drawn);
        markDraw(seat, drawn, t.version+1);
        return top(drawn);
    }
    boolean reportOpen(int seat, Map<String,String> p) {
        int target = integer(p.get("target"));
        return turn >= 0 && seat >= 0 && seat < hands.size() && target >= 0 && target < hands.size() && seat != target
                && missed[target] != 0 && Long.toString(missed[target]).equals(p.get("event")) && hands.get(target).size() == 1;
    }
    void report(Table t, int seat, Map<String,String> p) {
        need(reportOpen(seat, p), "To zgłoszenie nie jest już dostępne.");
        int target = integer(p.get("target"));
        drawCards(t, target, 5);
        effect = "Stop Makao! " + t.names.get(target) + " dobiera pięć kart.";
        effectVersion = t.version+1;
        note = t.names.get(seat) + " zgłasza brak Makao. " + t.names.get(target) + " dobiera 5 kart.";
    }
    static String turns(int n) {
        if (n == 1) return "jedną kolejkę";
        if (n == 2) return "dwie kolejki";
        if (n == 3) return "trzy kolejki";
        if (n == 4) return "cztery kolejki";
        int last = n % 10, tail = n % 100;
        return n + (last >= 2 && last <= 4 && (tail < 12 || tail > 14) ? " kolejki" : " kolejek");
    }
    private void endRankIfOwner(int seat) {
        if (rankOwner == seat) { requestedRank = -1; rankOwner = -1; }
    }
    private String advance(Table t, int seat, int step) {
        int candidate = next(seat, step);
        StringBuilder skipped = new StringBuilder();
        while (sleeping[candidate] > 0) {
            endRankIfOwner(candidate);
            sleeping[candidate]--;
            if (skipped.length() > 0) skipped.append(" ");
            skipped.append(t.names.get(candidate)).append(" pomija kolejkę.");
            candidate = next(candidate, step);
        }
        turn = candidate; sleepAssigned[turn] = 0;
        return skipped.toString();
    }
    private String takeSleep(Table t, int seat) {
        int count = pendingFours;
        pendingFours = 0;
        sleepAssigned[seat] = count;
        sleeping[seat] = count - 1; // The current opportunity is the first missed turn.
        String words = t.names.get(seat) + (count == 1 ? ", śpisz tę kolejkę." : ", śpisz przez " + turns(count) + ".");
        String skipped = advance(t, seat, 1);
        return skipped.isEmpty() ? words : words + " " + skipped;
    }
    private void announceEffect(Table t, String words, String skipped) {
        lastMoveVersion = t.version + 1;
        String message = (words + " " + skipped).trim();
        if (!message.isEmpty()) {
            effect = message; effectVersion = lastMoveVersion; note = message;
        }
    }
    private String request(Table t, int seat, int r, int newSuit, int newRank) {
        String name = t.names.get(seat);
        int oldSuit = requestedSuit, oldRank = requestedRank;
        requestedSuit = -1;
        if (r == 1) {
            requestedSuit = newSuit;
            if (oldSuit == newSuit) return name + " podtrzymuje żądany kolor " + SUITS[newSuit] + ".";
            return name + (oldSuit < 0 ? " żąda koloru " : " zmienia żądany kolor na ") + SUITS[newSuit] + ".";
        }
        if (r == 11) {
            requestedRank = newRank;
            if (newRank == -1) {
                rankOwner = -1;
                return name + (oldSuit >= 0 || oldRank >= 0 ? " odwołuje żądanie." : " zagrywa waleta bez żądania.");
            }
            rankOwner = seat;
            String wanted = newRank == 13 ? "królów karo lub trefl" : RANKS_REQUESTED[newRank-5];
            String changed = newRank == 13 ? "króle karo lub trefl" : RANKS_CHANGED[newRank-5];
            if (oldRank == newRank) return name + " podtrzymuje żądanie " + wanted + ".";
            if (oldRank >= 0 || oldSuit >= 0) return name + " zmienia żądanie na " + changed + ".";
            return name + " żąda " + wanted + ".";
        }
        endRankIfOwner(seat);
        return "";
    }
    private List<Integer> selection(Map<String,String> p, List<Integer> hand) {
        if (!p.containsKey("cards")) return Collections.singletonList(integer(p.get("card")));
        String text = p.get("cards");
        need(text != null && text.length() <= 400, "Wybierz kartę z ręki.");
        List<Integer> cards = new ArrayList<>();
        for (String part : text.split(",", -1)) {
            int id = integer(part);
            need(hand.contains(id) && !cards.contains(id), "Wskaż różne karty z własnej ręki.");
            cards.add(id);
        }
        if (cards.size() > 1) {
            need(drawnOffer == null, "Po dobraniu możesz zagrać tylko właśnie dobraną kartę.");
            int r = rank(cards.get(0));
            for (int id : cards) {
                need(rank(id) == r, "Razem możesz zagrać karty tej samej wartości.");
                if (r == 13 && (attack > 0 || requestedRank == 13))
                    need(playable(id), "W tej grupie mogą być tylko króle odpowiadające na atak lub żądanie.");
            }
        }
        return cards;
    }
    @Override void move(Table t, int seat, String action, Map<String,String> p) {
        need(waitForReport(seat) == 0, "Pozostali gracze mają chwilę na zgłoszenie braku Makao.");
        if (action.equals("makaoSleep")) {
            need(pendingFours > 0, "Nie masz uśpienia do przyjęcia.");
            Arrays.fill(missed, 0);
            announceEffect(t, takeSleep(t, seat), "");
            return;
        }
        if (action.equals("makaoPass")) {
            need(drawnOffer != null, "Możesz zakończyć turę po dobraniu pasującej karty.");
            drawnOffer = null; endRankIfOwner(seat);
            note = t.names.get(seat) + " zatrzymuje dobraną kartę.";
            announceEffect(t, "", advance(t, seat, 1));
            return;
        }
        if (action.equals("makaoDraw")) {
            need(drawnOffer == null, "Zagraj dobraną kartę albo zakończ turę.");
            need(pendingFours == 0, "Odbij uśpienie czwórką albo wybierz „Śpię”.");
            if (attack == 0) for (int card : hands.get(seat))
                need(!playable(card), "Masz pasującą kartę. Wybierz zagranie z ręki.");
            int count = Math.min(Math.max(1, attack), drawable());
            Arrays.fill(missed, 0);
            int drawn = count > 0 ? drawCards(t, seat, count) : -1;
            if (attack == 0 && drawn >= 0 && playable(drawn)) {
                drawnOffer = drawn;
                note = t.names.get(seat) + " dobiera kartę i decyduje, czy ją zagrać.";
                return;
            }
            attack = 0; endRankIfOwner(seat);
            note = count == 0 ? t.names.get(seat) + " pasuje, bo pula jest pusta."
                    : t.names.get(seat) + " dobiera ze stosu. Liczba kart: " + count + ".";
            announceEffect(t, "", advance(t, seat, 1));
            return;
        }
        need(action.equals("makaoPlay"), "Wybierz kartę albo dobierz ze stosu.");
        List<Integer> hand = hands.get(seat);
        List<Integer> chosen = selection(p, hand);
        int id = top(chosen), r = rank(id);
        need(hand.contains(chosen.get(0)) && playable(chosen.get(0)), "Tej karty nie można teraz zagrać.");
        int remaining = hand.size() - chosen.size();
        boolean call = "1".equals(p.get("call"));
        need(!call || remaining == 1, "Makao zgłaszasz, gdy po zagraniu zostanie jedna karta.");
        int wantSuit = -1, wantRank = -1;
        if (remaining > 0 && r == 1) {
            wantSuit = integer(p.get("suit")); need(wantSuit >= 0 && wantSuit < 4, "Wybierz żądany kolor.");
        }
        if (remaining > 0 && r == 11) {
            wantRank = integer(p.get("rank"));
            need(wantRank == -1 || wantRank == 13 || (wantRank >= 5 && wantRank <= 10),
                    "Wybierz wartość od 5 do 10, króla karo lub trefl albo „Brak żądania”.");
        }
        Arrays.fill(missed, 0); // A rejected attempt or a report is not the next player's move.
        drawnOffer = null;
        clearCall(seat);
        hand.removeAll(chosen); discard.addAll(chosen); lastCard = id; lastPlayer = seat; lastGroup = copy(chosen);
        if (hand.isEmpty()) {
            requestedSuit = requestedRank = rankOwner = -1; pendingFours = attack = 0;
            Arrays.fill(sleeping, 0); Arrays.fill(sleepAssigned, 0);
            announceEffect(t, "Po makale!", "");
            int[] points = new int[hands.size()]; points[seat] = 1;
            t.finish(points, "Po makale! " + t.names.get(seat) + " pozbywa się wszystkich kart i zdobywa punkt.");
            return;
        }
        String words = request(t, seat, r, wantSuit, wantRank);
        int step = 1;
        for (int card : chosen) {
            int strength = force(card);
            attack += strength;
            if (strength == 5) step = suit(card) == 0 ? -1 : 1;
        }
        String skipped = advance(t, seat, step);
        note = t.names.get(seat) + " zagrywa kartę.";
        if (r == 4) {
            String verb = pendingFours > 0 ? " odbija uśpienie." : " zagrywa " + (chosen.size() == 1 ? "czwórkę." : "czwórki.");
            pendingFours += chosen.size();
            words = t.names.get(seat) + verb + " " + (hasFour(turn)
                    ? t.names.get(turn) + ", uśpienie na " + turns(pendingFours) + "."
                    : takeSleep(t, turn));
        }
        if (hand.size() == 1) {
            if (call) { calls++; called[seat] = true; note = t.names.get(seat) + " mówi: Makao!"; }
            else {
                missed[seat] = t.version+1;
                reportReadyAt[seat] = System.currentTimeMillis()+3000;
            }
        }
        announceEffect(t, words, skipped);
    }
    @Override Map<String,Object> details(int seat) {
        List<Boolean> announced = new ArrayList<>();
        List<Map<String,Object>> reports = new ArrayList<>();
        for (int i = 0; i < missed.length; i++) {
            announced.add(called[i] && turn >= 0);
            if (seat >= 0 && i != seat && turn >= 0 && missed[i] != 0)
                reports.add(fields("target", i, "event", Long.toString(missed[i])));
        }
        Map<String,Object> v = fields("stock", stock.size(), "discard", top(discard), "attack", attack,
                "wantSuit", requestedSuit, "wantRank", requestedRank, "called", announced,
                "lastCard", lastCard, "lastPlayer", lastPlayer, "calls", calls, "fours", pendingFours,
                "sleeping", values(sleeping), "sleepAssigned", values(sleepAssigned), "rankOwner", rankOwner, "effect", effect,
                "lastGroup", lastGroup);
        if (seat >= 0) {
            List<Integer> legal = new ArrayList<>();
            if (seat == turn) for (int id : hands.get(seat)) if (playable(id)) legal.add(id);
            v.put("legal", legal); v.put("reports", reports); v.put("waitMs", waitForReport(seat));
            v.put("drawable", drawable());
            if (seat == turn && drawnOffer != null) v.put("drawnOffer", drawnOffer);
        }
        return v;
    }
    @Override Command chooseBotMove() {
        for (int i = 0; i < missed.length; i++) if (i != turn && missed[i] != 0)
            return new Command("reportMakao", "target", ""+i, "event", Long.toString(missed[i]));
        List<Integer> hand = hands.get(turn);
        int best = -1, bestScore = -1;
        int[] suits = new int[4], ranks = new int[14];
        for (int id : hand) {
            suits[suit(id)]++;
            if (neutral(id)) ranks[rank(id)]++;
        }
        for (int id : hand) if (playable(id)) {
            int r = rank(id), strength = force(id);
            int target = next(turn, r == 13 && suit(id) == 0 ? -1 : 1);
            boolean stopOpponent = hands.get(target).size() <= 2;
            int score;
            if (strength > 0) score = (attack > 0 || stopOpponent ? 20 : 2) + strength;
            else if (r == 4) score = 18;
            else if (r == 12) score = 1;
            else score = 8 + Math.min(7, suits[suit(id)]);
            if (score > bestScore) { best = id; bestScore = score; }
        }
        if (best < 0) return new Command(pendingFours > 0 ? "makaoSleep" : "makaoDraw");
        List<String> group = new ArrayList<>();
        group.add(Integer.toString(best));
        if (drawnOffer == null) for (int id : hand) {
            if (id == best || rank(id) != rank(best)) continue;
            if (rank(id) == 13 && (attack > 0 || requestedRank == 13) && !playable(id)) continue;
            group.add(Integer.toString(id));
        }
        int wantedRank = largest(ranks);
        if (ranks[wantedRank] == 0) wantedRank = -1;
        return new Command("makaoPlay","cards",String.join(",",group),"call",hand.size()-group.size()==1?"1":"0",
                "suit",""+largest(suits),"rank",Integer.toString(wantedRank));
    }
    private static int largest(int[] counts) {
        int pick = 0;
        for (int i=1;i<counts.length;i++) if(counts[i]>counts[pick]) pick=i;
        return pick;
    }
}
