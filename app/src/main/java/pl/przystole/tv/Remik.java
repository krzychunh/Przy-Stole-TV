package pl.przystole.tv;

import java.io.Serializable;
import java.util.*;

final class Remik extends Game {
    private static final long serialVersionUID = 1;
    final List<Integer> stock = new ArrayList<>(), discard = new ArrayList<>();
    final List<Meld> melds = new ArrayList<>();
    final boolean[] opened;
    private RecentDraw[] recentDraws;
    int swapAt = -1, swappedJoker = -1, replacement = -1;
    Meld previousMeld;

    Remik(int seats, int first) {
        super(seats, first);
        opened = new boolean[seats];
        for (int i = 0; i < 108; i++) stock.add(i);
        Collections.shuffle(stock, RANDOM);
        for (int j = 0; j < 13; j++) for (List<Integer> h : hands) h.add(pop(stock));
        discard.add(pop(stock));
        phase = "draw"; note = "Pierwsze wyłożenie: 51 pkt i przynajmniej jeden czysty sekwens.";
    }
    static int value(int rank) { return rank == 1 || rank == 14 ? 11 : Math.min(rank, 10); }
    private static final class RecentDraw implements Serializable {
        private static final long serialVersionUID = 1;
        private static final long DURATION_MS = 5000;
        final int card;
        final long version, time;
        RecentDraw(int card, long version) {
            this.card = card;
            this.version = version;
            this.time = System.currentTimeMillis();
        }
        void addTo(Map<String,Object> view, List<Integer> hand) {
            long age = System.currentTimeMillis() - time;
            if (age >= 0 && age < DURATION_MS && hand.contains(card))
                view.put("recentDraw", fields("card", card, "id", version, "remainingMs", DURATION_MS - age));
        }
    }
    static final class Meld implements Serializable {
        private static final long serialVersionUID = 1;
        final List<Integer> cards = new ArrayList<>(), as = new ArrayList<>();
        boolean run;
        int points;
        // Null in games saved before seats were recorded.
        Integer ownerSeat;
        List<Integer> placedBy;
        int joker() { for (int c : cards) if (c >= 104) return c; return -1; }
        int jokerFace() { int index = cards.indexOf(joker()); return index == -1 ? -1 : as.get(index); }
        int owner() { return ownerSeat == null ? -1 : ownerSeat; }
        int contributor(int index) { return placedBy == null ? owner() : placedBy.get(index); }
        void carryPlacements(Meld prior, int seat) {
            ownerSeat = prior.ownerSeat;
            placedBy = new ArrayList<>(cards.size());
            // A run can reorder on either end. Track the physical card, including a replaced joker.
            for (Integer id : cards) {
                int oldIndex = prior.cards.indexOf(id);
                placedBy.add(oldIndex < 0 ? seat : prior.contributor(oldIndex));
            }
        }
        Map<String,Object> view() {
            return fields("cards", cards, "as", as, "points", points, "run", run, "owner", owner(),
                    "by", placedBy == null ? Collections.nCopies(cards.size(), owner()) : placedBy);
        }

        static Meld resolve(List<Integer> chosen, int boundFace) {
            need(chosen.size() >= 3 && chosen.size() <= 13, "Układ musi mieć od 3 do 13 kart.");
            int wild = -1;
            for (int c : chosen) if (c >= 104) {
                need(wild < 0, "W jednym układzie może być jeden joker."); wild = c;
            }
            Meld meld = tryResolve(chosen, boundFace);
            need(meld != null, "Wybierz kolejne karty w jednym kolorze lub zestaw jednej wartości w różnych kolorach.");
            return meld;
        }
        static Meld tryResolve(List<Integer> chosen, int boundFace) {
            long faces = 0; int joker = -1;
            for (int c : chosen) {
                if (c >= 104) {
                    if (joker >= 0) return null;
                    joker = c;
                } else {
                    long bit = 1L << face(c);
                    if ((faces & bit) != 0) return null;
                    faces |= bit;
                }
            }
            RemikPatterns pattern = RemikPatterns.match(faces, joker >= 0, boundFace);
            if (pattern == null) return null;
            Meld meld = new Meld(); meld.run = pattern.run; meld.points = pattern.points;
            for (int f : pattern.order) {
                int physical = joker;
                for (int c : chosen) if (c < 104 && face(c) == f) { physical = c; break; }
                meld.cards.add(physical); meld.as.add(f);
            }
            return meld;
        }
    }
    @Override Command chooseBotMove() { return RemikBot.choose(this); }
    void clearSwap() { swapAt = -1; swappedJoker = -1; replacement = -1; previousMeld = null; }
    void finish(Table table, int winner) {
        int[] penalties = new int[hands.size()];
        for (int i = 0; i < hands.size(); i++)
            for (int id : hands.get(i)) penalties[i] += id >= 104 ? 25 : value(rank(id));
        table.finish(penalties, winner < 0 ? "Skończyły się karty do dobierania." : table.names.get(winner) + " zamyka rozdanie.");
    }
    @Override void move(Table t, int seat, String act, Map<String,String> p) {
        List<Integer> hand = hands.get(seat);
        if (phase.equals("draw") && act.equals("draw")) {
            List<Integer> pile;
            if ("discard".equals(p.get("from"))) { need(!discard.isEmpty(), "Stos jest pusty."); pile = discard; }
            else {
                need("stock".equals(p.get("from")), "Wybierz stos.");
                if (stock.isEmpty()) {
                    need(discard.size() > 1, "Stos zakryty jest pusty. Dobierz ze stosu odkrytego.");
                    int keep = pop(discard); stock.addAll(discard); discard.clear(); discard.add(keep);
                    Collections.shuffle(stock, RANDOM);
                }
                pile = stock;
            }
            int drawn = pop(pile);
            hand.add(drawn);
            if (recentDraws == null) recentDraws = new RecentDraw[hands.size()];
            recentDraws[seat] = new RecentDraw(drawn, t.version + 1);
            phase = "lay"; note = t.names.get(seat) + " dobiera kartę."; return;
        }
        need(phase.equals("lay"), "Najpierw dobierz kartę.");
        if (act.equals("meld")) {
            String groups = p.get("groups");
            need(groups != null && groups.length() <= 300, "Wybierz karty na układ.");
            Set<Integer> used = new HashSet<>(); List<Meld> planned = new ArrayList<>();
            int points = 0; boolean cleanRun = false;
            for (String part : groups.split("[|]", -1)) {
                List<Integer> chosen = ids(part);
                need(hand.containsAll(chosen) && Collections.disjoint(used, chosen), "Jedna karta może należeć do jednego układu.");
                used.addAll(chosen);
                Meld m = Meld.resolve(chosen, -1); m.ownerSeat = seat; planned.add(m); points += m.points;
                cleanRun |= m.run && m.joker() < 0;
            }
            need(opened[seat] || (points >= 51 && cleanRun), "Otwarcie wymaga 51 pkt i czystego sekwensu. Dodaj kolejne układy.");
            need(used.size() < hand.size(), "Zostaw jedną kartę na odrzut.");
            need(swappedJoker < 0 || used.contains(swappedJoker), "Użyj podmienionego jokera albo cofnij podmianę.");
            hand.removeAll(used); melds.addAll(planned); opened[seat] = true; clearSwap();
            note = t.names.get(seat) + " wykłada " + points + " pkt.";
        } else if (act.equals("attach") || act.equals("swap")) {
            need(opened[seat], "Najpierw wyłóż otwarcie za 51 pkt.");
            int i = integer(p.get("index")); need(i >= 0 && i < melds.size(), "Wybierz układ na stole.");
            Meld old = melds.get(i); List<Integer> chosen = ids(p.get("cards"));
            need(hand.containsAll(chosen), "Wybierz karty z własnej ręki.");
            List<Integer> merged = copy(old.cards);
            if (act.equals("attach")) {
                need(chosen.size() < hand.size(), "Zostaw jedną kartę na odrzut.");
                need(swappedJoker < 0 || chosen.contains(swappedJoker), "Dołóż podmienionego jokera albo cofnij podmianę.");
                merged.addAll(chosen);
                Meld m = Meld.resolve(merged, old.jokerFace());
                need(m.run == old.run, "Zachowaj rodzaj układu.");
                m.carryPlacements(old, seat);
                hand.removeAll(chosen); melds.set(i, m); clearSwap();
                note = t.names.get(seat) + " dokłada karty.";
            } else {
                need(swappedJoker < 0 && old.joker() >= 0 && chosen.size() == 1 && chosen.get(0) < 104
                    && face(chosen.get(0)) == old.jokerFace(), "Wybierz naturalną kartę, którą zastępuje joker.");
                int j = old.joker(), natural = chosen.get(0); merged.set(merged.indexOf(j), natural);
                Meld m = Meld.resolve(merged, -1); m.carryPlacements(old, seat);
                previousMeld = old; swapAt = i; replacement = natural; swappedJoker = j;
                melds.set(i, m); hand.remove((Integer)natural); hand.add(j);
                note = t.names.get(seat) + " podmienia jokera.";
            }
        } else if (act.equals("undo")) {
            need(swapAt >= 0, "Brak podmiany do cofnięcia.");
            melds.set(swapAt, previousMeld); hand.remove((Integer)swappedJoker); hand.add(replacement); clearSwap();
            note = "Podmiana jokera cofnięta.";
        } else if (act.equals("discard")) {
            need(swappedJoker < 0, "Najpierw użyj podmienionego jokera albo cofnij podmianę.");
            int id = integer(p.get("card")); need(hand.contains(id), "Wskaż jedną kartę do odrzucenia.");
            hand.remove((Integer)id); discard.add(id);
            if (hand.isEmpty()) finish(t, seat);
            else if (stock.isEmpty() && discard.size() < 2) finish(t, -1);
            else { turn = (seat + 1) % hands.size(); phase = "draw"; note = t.names.get(seat) + " odrzuca kartę."; }
        } else throw new IllegalArgumentException("Ten ruch jest teraz niedostępny.");
    }
    @Override Map<String,Object> details(int seat) {
        List<Map<String,Object>> groups = new ArrayList<>();
        for (Meld m : melds) groups.add(m.view());
        Map<String,Object> v = fields("stock", stock.size(), "recycle", discard.size() > 1,
            "discard", discard.isEmpty() ? -1 : top(discard), "melds", groups);
        if (seat >= 0) {
            v.put("opened", opened[seat]);
            v.put("swapped", turn == seat ? swappedJoker : -1);
            if (recentDraws != null && recentDraws[seat] != null && turn >= 0)
                recentDraws[seat].addTo(v, hands.get(seat));
        }
        return v;
    }
}
