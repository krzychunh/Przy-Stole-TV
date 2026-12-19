package pl.przystole.tv;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static pl.przystole.tv.Game.*;

final class TysiacBot {
    private TysiacBot() {}

    static Command choose(Tysiac game) {
        List<Integer> hand = game.hands.get(game.turn);
        switch (game.phase) {
            case "auction":
                int next = game.bid + 10;
                if (next <= estimate(hand) && next <= game.limit(game.turn))
                    return new Command("bid", "value", String.valueOf(next));
                return new Command("pass");
            case "give":
                List<Integer> ordered = new ArrayList<>(hand);
                ordered.sort(Comparator.comparingInt(id -> keepValue(id, hand)));
                return new Command("give", "cards", ordered.get(0) + "," + ordered.get(1));
            case "contract":
                int target = Math.min(estimate(hand) / 10 * 10, game.limit(game.turn));
                return new Command("declare", "value", String.valueOf(Math.max(game.bid, target)));
            case "trick":
                return play(game, hand);
            default: throw new IllegalStateException("Ruch bota poza rozdaniem.");
        }
    }

    private static int estimate(List<Integer> hand) {
        int points = 10;
        for (int id : hand) {
            switch (rank(id)) {
                case 1: points += 18; break;
                case 10: points += hand.contains(suit(id) * 13) ? 15 : 8; break;
                case 13: points += 4; break;
                case 12: points += 2; break;
                default: break;
            }
        }
        for (int s = 0; s < 4; s++)
            if (Tysiac.hasPair(hand, s)) points += Tysiac.marriagePoints(s) * 4 / 5;
        return points;
    }
    private static int keepValue(int id, List<Integer> hand) {
        int score = 3 * Tysiac.strength(id) + Tysiac.cardPoints(id);
        if ((rank(id) == 12 || rank(id) == 13) && Tysiac.hasPair(hand, suit(id))) score += Tysiac.marriagePoints(suit(id));
        if (rank(id) == 10 && hand.contains(suit(id) * 13)) score += 12;
        return score;
    }
    private static Command play(Tysiac game, List<Integer> hand) {
        List<Integer> legal = game.legal(game.turn);
        int chosen = legal.get(0), highest = Integer.MIN_VALUE;
        boolean lead = game.trick.isEmpty();
        int winner = lead ? -1 : game.winningIndex();
        boolean partnerWins = !lead && game.turn != game.declarer && (game.opening + winner) % 3 != game.declarer;
        for (int id : legal) {
            int value;
            if (lead && rank(id) == 12 && Tysiac.hasPair(hand, suit(id))) {
                value = 1000 + Tysiac.marriagePoints(suit(id));
            } else if (lead) {
                value = 5 * Tysiac.strength(id) + (suit(id) == game.trump ? 2 : 0);
            } else if (game.beats(id, game.trick.get(winner))) {
                // In last position the cheapest winning card suffices.
                value = 100 + (game.trick.size() == 2 ? -keepValue(id, hand) : 3 * Tysiac.strength(id));
            } else if (partnerWins && game.trick.size() == 2) {
                value = 3 * Tysiac.cardPoints(id) - keepValue(id, hand);
            } else value = -keepValue(id, hand);
            if (value > highest) { highest = value; chosen = id; }
        }
        boolean meld = lead && rank(chosen) == 12 && Tysiac.hasPair(hand, suit(chosen));
        return new Command("play", "card", String.valueOf(chosen), "meld", meld ? "1" : "0");
    }
}
