package pl.przystole.tv;

import java.io.Serializable;
import java.util.*;
import static pl.przystole.tv.Game.*;

final class Table implements Serializable {
    private static final long serialVersionUID = 1;
    static final int REMIK_ROUNDS = 5;
    String mode = "remik";
    String pin = newPin();
    long version = 1;
    int round = 0;
    int firstSeat;
    final List<String> names = new ArrayList<>();
    final List<String> tokens = new ArrayList<>();
    final List<List<Integer>> scores = new ArrayList<>();
    final List<Map<String,Object>> archive = new ArrayList<>();
    String result = "";
    Integer priorityWinner;
    Game game;

    static String newPin() { return String.valueOf(1000 + RANDOM.nextInt(9000)); }
    static String secret() { return UUID.randomUUID().toString().replace("-", ""); }
    int capacity() { return mode.equals("tysiac") ? 3 : 4; }
    int minimum() { return mode.equals("tysiac") ? 3 : 2; }
    String phase() { return game == null ? "lobby" : game.phase; }
    // A bot has no phone credential. All credential entries in 0.1.0 saves belong to people.
    int seat(String token) { return token == null ? -1 : tokens.indexOf(token); }
    boolean isBot(int i) { return i >= 0 && i < tokens.size() && tokens.get(i) == null; }
    int humans() { return tokens.size() - Collections.frequency(tokens, null); }
    boolean canAddBot() { return names.size() < capacity() - (humans() == 0 ? 1 : 0); }
    boolean botTurn() { return game != null && isBot(game.turn); }
    void playBot() {
        need(botTurn(), "Teraz ruch należy do gracza.");
        Game.Command cmd = game.chooseBotMove();
        player(game.turn, cmd.action, cmd.params);
    }
    void addBot() {
        need(game == null, "Boty można dodawać przed pierwszym rozdaniem.");
        need(canAddBot(), humans() == 0 ? "Ostatnie miejsce czeka na gracza z telefonem." : "Przy stole nie ma wolnego miejsca.");
        int number = 1;
        String name;
        do { name = "Bot " + number++; } while (nameTaken(name));
        names.add(name); tokens.add(null);
    }
    private boolean nameTaken(String name) {
        for (String n : names) if (n.equalsIgnoreCase(name)) return true;
        return false;
    }
    void join(String name, String suppliedPin, String token) {
        need(pin.equals(suppliedPin), "Sprawdź kod stołu na telewizorze.");
        need(token != null && token.matches("[a-f0-9]{32}"), "Odśwież stronę, aby otrzymać miejsce.");
        if (seat(token) >= 0) return;
        need(game == null, "Rozdanie już trwa. Nowi gracze mogą usiąść przy następnym stole.");
        need(names.size() < capacity(), "Przy stole są już wszyscy gracze.");
        name = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        need(name.length() >= 1 && name.codePointCount(0, name.length()) <= 18 && !name.matches(".*[\\p{Cntrl}].*"),
             "Wpisz imię lub nick o długości do 18 znaków.");
        need(!nameTaken(name), "To imię jest już zajęte przy stole.");
        names.add(name); tokens.add(token);
    }
    void remove(int i) {
        need(game == null && i >= 0 && i < names.size(), "Miejsca można zmieniać przed rozpoczęciem gry.");
        names.remove(i); tokens.remove(i);
    }
    void host(String action, Map<String,String> p) {
        if (action.equals("mode")) {
            String choice = p.get("mode");
            need(game == null && Arrays.asList("remik","tysiac","makao","kanasta").contains(choice), "Wybierz grę przed rozdaniem.");
            need(!"tysiac".equals(choice) || names.size() <= 3, "Tysiąc ma trzy miejsca. Zwolnij jedno miejsce.");
            mode = choice;
        } else if (action.equals("addBot")) {
            addBot();
        } else if (action.equals("start") || action.equals("startWithBots") || action.equals("next")) {
            need(action.equals("next") ? phase().equals("result") : game == null, "To rozdanie jest już rozpoczęte.");
            need(humans() > 0, "Najpierw dołącz do stołu telefonem.");
            if (action.equals("startWithBots")) while (names.size() < minimum()) addBot();
            need(names.size() >= minimum() && names.size() <= capacity(), "Poczekaj na wymaganą liczbę graczy.");
            if (round == 0) firstSeat = RANDOM.nextInt(names.size());
            else firstSeat = (firstSeat + 1) % names.size();
            round++;
            switch (mode) {
                case "remik": game = new Remik(names.size(), firstSeat); break;
                case "tysiac": game = new Tysiac(firstSeat); break;
                case "makao": game = new Makao(names.size(), firstSeat); break;
                case "kanasta": game = new Canasta(names.size(), firstSeat, totals()); break;
                default: throw new IllegalStateException("Nieznana gra.");
            }
            result = "";
        } else if (action.equals("remove")) {
            remove(integer(p.get("seat")));
        } else if (action.equals("reset")) {
            if (!scores.isEmpty()) {
                Map<String,Object> entry = fields("mode", mode, "names", copy(names), "totals", totals(), "rounds", scores.size(),
                                      "complete", phase().equals("over"), "scores", copy(scores));
                if (priorityWinner != null) entry.put("priorityWinner", priorityWinner);
                archive.add(0, entry);
                if (archive.size() > 30) archive.remove(archive.size() - 1);
            }
            String previous = pin;
            do { pin = newPin(); } while (pin.equals(previous));
            names.clear(); tokens.clear(); scores.clear(); round = 0; result = ""; game = null; priorityWinner = null;
        } else throw new IllegalArgumentException("Nieznane polecenie stołu.");
    }
    void player(int seat, String action, Map<String,String> p) {
        need(seat >= 0, "Dołącz ponownie do stołu.");
        if ("leave".equals(action)) { remove(seat); return; }
        if ("reportMakao".equals(action) && game instanceof Makao) {
            ((Makao)game).report(this, seat, p);
            return;
        }
        need(game != null && game.turn == seat && !phase().equals("result") && !phase().equals("over"), "Poczekaj na swoją kolej.");
        game.move(this, seat, action, p);
    }
    List<Integer> totals() {
        int[] total = new int[names.size()];
        for (List<Integer> row : scores)
            for (int i = 0; i < total.length; i++) total[i] += row.get(i);
        return values(total);
    }
    void finish(int[] delta, String line) {
        scores.add(values(delta));
        List<Integer> all = totals();
        boolean remik = mode.equals("remik");
        int target = mode.equals("makao") ? 3 : mode.equals("kanasta") ? 5000 : 1000;
        boolean end = remik ? round >= REMIK_ROUNDS : Collections.max(all) >= target;
        game.turn = -1;
        game.phase = end ? "over" : "result";
        result = line;
        if (end) {
            List<String> winners = new ArrayList<>();
            int best = remik ? Collections.min(all) : Collections.max(all);
            if (game instanceof Tysiac) {
                int declarer = ((Tysiac)game).declarer;
                if (all.get(declarer) >= 1000) priorityWinner = declarer;
            }
            if (priorityWinner != null) winners.add(names.get(priorityWinner));
            else for (int i = 0; i < all.size(); i++) if (all.get(i) == best) winners.add(names.get(i));
            boolean partners = mode.equals("kanasta") && names.size() == 4 && winners.size() == 2;
            result += " " + (partners ? "Wygrywa para " : winners.size() > 1 ? "Remis: " : "Mecz wygrywa ") + String.join(" i ", winners) + ".";
        }
    }
    Map<String,Object> view(int seat, boolean host, String url) {
        Map<String,Object> v = fields("v", version, "mode", mode, "phase", phase(), "self", seat, "count", names.size(),
                                      "min", minimum(), "max", capacity(), "round", round);
        if (host) { v.put("url", url); v.put("pin", pin); v.put("archive", archive); }
        if (seat < 0 && !host) return v;
        List<Boolean> bots = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) bots.add(isBot(i));
        v.put("bots", bots); v.put("humans", humans());
        if (host) v.put("canAddBot", game == null && canAddBot());
        v.put("names", names); v.put("scores", scores); v.put("totals", totals()); v.put("result", result);
        if (priorityWinner != null) v.put("priorityWinner", priorityWinner);
        if (game != null) v.put("game", game.view(seat));
        return v;
    }
}
