package pl.przystole.tv;

import java.util.*;

final class Tysiac extends Game {
    private static final long serialVersionUID = 1;
    private static final int[] MARRIAGE = {40, 100, 80, 60};
    private static final int[] RANKS = {9, 11, 12, 13, 10, 1};
    private static final int[] POINTS = {0, 2, 3, 4, 10, 11};
    final List<Integer> kitty = new ArrayList<>();
    final List<Integer> trick = new ArrayList<>();
    List<Integer> lastTrick = new ArrayList<>();
    final boolean[] passed = new boolean[3];
    final int[] raw = new int[3];
    final int[] tricks = new int[3];
    int opening, lastLead = -1, lastWinner = -1, declarer, bid = 100, trump = -1;

    Tysiac(int first) {
        super(3, (first + 1) % 3);
        List<Integer> deck = new ArrayList<>();
        for (int s = 0; s < 4; s++) for (int r : RANKS) deck.add(s * 13 + r - 1);
        Collections.shuffle(deck, RANDOM);
        for (int i = 0; i < 21; i++) hands.get(i % 3).add(pop(deck));
        kitty.addAll(deck);
        declarer = first; phase = "auction"; note = "Licytacja zaczyna się od 100.";
    }
    static int strength(int id) {
        for (int i = 0; i < RANKS.length; i++) if (rank(id) == RANKS[i]) return i;
        throw new IllegalArgumentException("Ta karta nie należy do talii.");
    }
    static boolean hasPair(List<Integer> hand, int s) {
        return hand.contains(s * 13 + 11) && hand.contains(s * 13 + 12);
    }
    static int marriagePoints(int suit) { return MARRIAGE[suit]; }
    static int cardPoints(int card) { return POINTS[strength(card)]; }
    @Override Command chooseBotMove() { return TysiacBot.choose(this); }
    int limit(int seat) {
        int max = 120;
        for (int s = 0; s < 4; s++) if (hasPair(hands.get(seat), s)) max += MARRIAGE[s];
        return max;
    }
    boolean beats(int id, int winning) {
        if (suit(id) == suit(winning)) return strength(id) > strength(winning);
        return suit(id) == trump;
    }
    int winningIndex() {
        int w = 0;
        for (int i = 1; i < trick.size(); i++) if (beats(trick.get(i), trick.get(w))) w = i;
        return w;
    }
    List<Integer> legal(int seat) {
        List<Integer> hand = hands.get(seat);
        if (trick.isEmpty()) return copy(hand);
        int lead = suit(trick.get(0));
        List<Integer> eligible = new ArrayList<>();
        for (int id : hand) if (suit(id) == lead) eligible.add(id);
        if (eligible.isEmpty() && trump >= 0)
            for (int id : hand) if (suit(id) == trump) eligible.add(id);
        if (eligible.isEmpty()) return copy(hand);
        int best = trick.get(winningIndex());
        List<Integer> stronger = new ArrayList<>();
        for (int id : eligible) if (beats(id, best)) stronger.add(id);
        return stronger.isEmpty() ? eligible : stronger;
    }
    @Override void move(Table t, int seat, String act, Map<String,String> p) {
        if (phase.equals("auction") && (act.equals("pass") || act.equals("bid"))) {
            if (act.equals("pass")) passed[seat] = true;
            else {
                int amount = integer(p.get("value"));
                need(amount > bid && amount % 10 == 0 && amount <= limit(seat), "Ta odzywka nie jest dostępna.");
                bid = amount; declarer = seat;
            }
            int next = (seat + 1) % 3;
            while (passed[next]) next = (next + 1) % 3;
            if (next == declarer) {
                hands.get(declarer).addAll(kitty); phase = "give"; turn = declarer;
                note = t.names.get(declarer) + " bierze musik i oddaje po jednej karcie.";
            } else {
                turn = next;
                note = t.names.get(seat) + (act.equals("pass") ? " pasuje." : " licytuje " + bid + ".");
            }
        } else if (phase.equals("give") && act.equals("give")) {
            List<Integer> selected = ids(p.get("cards"));
            List<Integer> hand = hands.get(seat);
            need(selected.size() == 2 && hand.containsAll(selected), "Wskaż po jednej karcie dla obu graczy.");
            for (int i = 0; i < 2; i++) {
                Integer id = selected.get(i); hand.remove(id); hands.get((seat + i + 1) % 3).add(id);
            }
            phase = "contract"; note = "Grający wybiera ostateczną wartość kontraktu.";
        } else if (phase.equals("contract") && act.equals("declare")) {
            int amount = integer(p.get("value"));
            need(amount >= bid && amount <= Math.max(bid, limit(seat)) && amount % 10 == 0, "Wybierz dostępny kontrakt.");
            bid = amount; phase = "trick"; opening = seat; note = t.names.get(seat) + " gra " + bid + ".";
        } else if (phase.equals("trick") && act.equals("play")) {
            int id = integer(p.get("card"));
            need(legal(seat).contains(id), "Dołóż do koloru i przebij, jeśli możesz.");
            if ("1".equals(p.get("meld"))) {
                need(trick.isEmpty() && (rank(id) == 12 || rank(id) == 13) && hasPair(hands.get(seat), suit(id)),
                     "Meldunek wymaga wyjścia królem lub damą z pary.");
                trump = suit(id); raw[seat] += MARRIAGE[trump]; note = t.names.get(seat) + " melduje " + MARRIAGE[trump] + ".";
            }
            if (trick.isEmpty()) opening = seat;
            hands.get(seat).remove((Integer)id); trick.add(id);
            if (trick.size() < 3) { turn = (seat + 1) % 3; return; }
            int winner = (opening + winningIndex()) % 3; tricks[winner]++;
            for (int card : trick) raw[winner] += cardPoints(card);
            lastTrick = copy(trick); lastLead = opening; lastWinner = winner; trick.clear(); turn = winner;
            note = "Lewę bierze " + t.names.get(winner) + ".";
            if (hands.get(winner).isEmpty()) {
                int[] delta = new int[3];
                List<Integer> previous = t.totals();
                for (int i = 0; i < 3; i++)
                    delta[i] = i == declarer ? (raw[i] >= bid ? bid : -bid) : previous.get(i) >= 800 ? 0 : (raw[i] + 5) / 10 * 10;
                t.finish(delta, t.names.get(declarer) + (raw[declarer] >= bid ? " realizuje" : " przegrywa") +
                    " kontrakt " + bid + " (" + raw[declarer] + " pkt).");
            }
        } else throw new IllegalArgumentException("Ten ruch jest teraz niedostępny.");
    }
    @Override Map<String,Object> details(int seat) {
        Map<String,Object> v = fields("bid", bid, "declarer", declarer, "trump", trump, "trick", trick,
            "opening", opening, "last", lastTrick, "lastLead", lastLead, "lastWinner", lastWinner, "tricks", values(tricks));
        if (phase.equals("give") || phase.equals("contract")) v.put("kitty", kitty);
        if (seat >= 0 && turn == seat) {
            v.put("limit", Math.max(bid, limit(seat)));
            if (phase.equals("trick")) {
                v.put("legal", legal(seat));
                List<Integer> canMeld = new ArrayList<>();
                if (trick.isEmpty()) for (int s = 0; s < 4; s++) if (hasPair(hands.get(seat), s)) {
                    canMeld.add(s * 13 + 11); canMeld.add(s * 13 + 12);
                }
                v.put("marriage", canMeld);
            }
        }
        return v;
    }
}
