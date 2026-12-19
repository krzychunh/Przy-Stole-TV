package pl.przystole.tv;

import java.io.Serializable;
import java.security.SecureRandom;
import java.util.*;

abstract class Game implements Serializable {
    private static final long serialVersionUID = 1;
    static final SecureRandom RANDOM = new SecureRandom();
    String phase;
    String note = "";
    int turn;
    final List<List<Integer>> hands = new ArrayList<>();
    private DrawMark[] highlights;

    Game(int seats, int first) {
        turn = first;
        for (int i = 0; i < seats; i++) hands.add(new ArrayList<Integer>());
    }

    abstract void move(Table table, int seat, String action, Map<String,String> p);
    abstract Map<String,Object> details(int seat);
    abstract Command chooseBotMove();

    static final class Command {
        final String action;
        final Map<String,String> params = new HashMap<>();
        Command(String action, String... pairs) {
            this.action = action;
            for (int i = 0; i < pairs.length; i += 2) params.put(pairs[i], pairs[i + 1]);
        }
    }
    static int rank(int id) { return id % 13 + 1; }
    static int suit(int id) { return (id / 13) % 4; }
    static int face(int id) { return id % 52; }
    static int top(List<Integer> cards) { return cards.get(cards.size() - 1); }
    static int pop(List<Integer> cards) { return cards.remove(cards.size() - 1); }
    static void need(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }
    static int integer(String value) {
        try { return Integer.parseInt(value); }
        catch (RuntimeException e) { throw new IllegalArgumentException("Wybierz prawidłową wartość."); }
    }
    static List<Integer> ids(String value) {
        need(value != null && value.length() <= 400 && value.matches("[0-9]{1,3}(,[0-9]{1,3})*"), "Wybierz karty z ręki.");
        List<Integer> result = new ArrayList<>();
        for (String part : value.split(",")) {
            int id = integer(part);
            need(id >= 0 && id < 108 && !result.contains(id), "Każdą kartę można wybrać tylko raz.");
            result.add(id);
        }
        return result;
    }
    static Map<String,Object> fields(Object... args) {
        Map<String,Object> result = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i += 2) result.put((String) args[i], args[i + 1]);
        return result;
    }
    static List<Integer> values(int[] array) {
        List<Integer> list = new ArrayList<>();
        for (int v : array) list.add(v);
        return list;
    }
    static <T> List<T> copy(List<T> src) { return new ArrayList<>(src); }
    private static final class DrawMark implements Serializable {
        private static final long serialVersionUID = 1;
        final List<Integer> cards;
        final long version, when = System.currentTimeMillis();
        DrawMark(List<Integer> cards, long version) { this.cards = copy(cards); this.version = version; }
    }
    void markDraw(int seat, List<Integer> cards, long version) {
        if (cards.isEmpty()) return;
        if (highlights == null) highlights = new DrawMark[hands.size()];
        highlights[seat] = new DrawMark(cards, version);
    }
    Map<String,Object> view(int seat) {
        List<Integer> counts = new ArrayList<>();
        for (List<Integer> h : hands) counts.add(h.size());
        Map<String,Object> v = fields("turn", turn, "counts", counts, "note", note);
        if (seat >= 0) {
            v.put("hand", copy(hands.get(seat)));
            DrawMark mark = highlights == null ? null : highlights[seat];
            if (mark != null && turn >= 0) {
                long remaining = 5000 - (System.currentTimeMillis() - mark.when);
                if (remaining > 0 && remaining <= 5000) {
                    List<Integer> visible = copy(mark.cards);
                    visible.retainAll(hands.get(seat));
                    if (!visible.isEmpty()) v.put("recentDraw", fields("cards", visible, "card", top(visible),
                            "id", mark.version, "remainingMs", remaining));
                }
            }
        }
        v.putAll(details(seat));
        return v;
    }
}
