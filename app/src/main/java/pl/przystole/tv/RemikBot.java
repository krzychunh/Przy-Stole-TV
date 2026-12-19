package pl.przystole.tv;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import static pl.przystole.tv.Game.*;

final class RemikBot {
    private RemikBot() {}

    static Command choose(Remik game) {
        List<Integer> hand = game.hands.get(game.turn);
        boolean opened = game.opened[game.turn];
        if (game.phase.equals("draw"))
            return new Command("draw", "from", takeDiscard(game, hand, opened) ? "discard" : "stock");

        int required = game.swappedJoker;
        Plan plan = new Plan(hand, opened, required, true);
        if (plan.playable) return new Command("meld", "groups", plan.groups());
        if (opened && hand.size() > 1) {
            int bestCard = -1, bestTableIndex = -1;
            for (int id : hand) {
                if (required >= 0 && id != required) continue;
                int dest = attachment(game.melds, id);
                if (dest >= 0 && (bestCard < 0 || penalty(id) > penalty(bestCard))) {
                    bestCard = id; bestTableIndex = dest;
                }
            }
            if (bestCard >= 0) return new Command("attach", "cards", String.valueOf(bestCard), "index", String.valueOf(bestTableIndex));
            if (required >= 0) return new Command("undo");
            Command swap = usefulSwap(game, hand);
            if (swap != null) return swap;
        }
        int discard = -1, lowest = Integer.MAX_VALUE;
        for (int i = 0; i < hand.size(); i++) {
            if ((plan.mask & (1 << i)) != 0) continue;
            int id = hand.get(i), keep = keepValue(id, hand);
            if (keep < lowest) { lowest = keep; discard = id; }
        }
        return new Command("discard", "card", String.valueOf(discard));
    }

    private static boolean takeDiscard(Remik game, List<Integer> hand, boolean opened) {
        if (game.discard.isEmpty()) return false;
        int visible = top(game.discard);
        if (game.stock.isEmpty() && game.discard.size() == 1) return true;
        if (opened && attachment(game.melds, visible) >= 0) return true;
        List<Integer> plus = copy(hand);
        plus.add(visible);
        Plan after = new Plan(plus, opened, -1, true);
        if ((after.mask & (1 << hand.size())) != 0 && after.rating > new Plan(hand, opened, -1, false).rating) return true;
        // Keep a useful spare joker, but do not pass it back and forth when every other card is already spoken for.
        if (visible >= 104) {
            for (int i = 0; i < hand.size(); i++)
                if (hand.get(i) < 104 && (after.mask & (1 << i)) == 0) return true;
        }
        return false;
    }
    private static int attachment(List<Remik.Meld> melds, int id) {
        for (int i = 0; i < melds.size(); i++) {
            Remik.Meld old = melds.get(i);
            List<Integer> extended = copy(old.cards);
            extended.add(id);
            Remik.Meld next = Remik.Meld.tryResolve(extended, old.jokerFace());
            if (next != null && next.run == old.run) return i;
        }
        return -1;
    }
    private static Command usefulSwap(Remik game, List<Integer> hand) {
        if (hand.size() < 4) return null;
        for (int i = 0; i < game.melds.size(); i++) {
            Remik.Meld group = game.melds.get(i);
            int joker = group.joker();
            if (joker < 0) continue;
            for (int id : hand) {
                if (id >= 104 || face(id) != group.jokerFace()) continue;
                List<Integer> after = copy(hand);
                after.set(after.indexOf(id), joker);
                if (new Plan(after, true, joker, true).playable)
                    return new Command("swap", "index", String.valueOf(i), "cards", String.valueOf(id));
            }
        }
        return null;
    }
    private static int penalty(int id) { return id >= 104 ? 25 : Remik.value(rank(id)); }
    private static int keepValue(int id, List<Integer> hand) {
        if (id >= 104) return 1000;
        int value = -penalty(id);
        long seen = 0;
        for (int other : hand) {
            if (id == other || other >= 104) continue;
            int f = face(other);
            long bit = 1L << f;
            if ((seen & bit) != 0) continue;
            seen |= bit;
            if (f == face(id)) value -= 8;
            else if (rank(id) == rank(other)) value += 13;
            else if (suit(id) == suit(other)) {
                int gap = Math.abs(rank(id) - rank(other));
                if (rank(id) == 1 || rank(other) == 1) gap = Math.min(gap, 14 - Math.max(rank(id),rank(other)));
                if (gap == 1) value += 15;
                if (gap == 2) value += 6;
            }
        }
        return value;
    }

    private static final class Group {
        final int mask, points;
        final boolean clean;
        Group(int mask, int points, boolean clean) { this.mask = mask; this.points = points; this.clean = clean; }
    }

    /** Searches disjoint melds on a hand of at most 14 cards. Bits refer to physical cards, including duplicate faces. */
    private static final class Plan {
        final List<Integer> hand;
        final boolean opened, reserve;
        final int full, mustUse;
        final List<List<Group>> firstCard = new ArrayList<>();
        final int[] path, best;
        int mask, rating, bestLength;
        boolean playable;

        Plan(List<Integer> hand, boolean opened, int required, boolean reserve) {
            this.hand = hand; this.opened = opened; this.reserve = reserve;
            full = (1 << hand.size()) - 1;
            mustUse = required < 0 ? 0 : 1 << hand.indexOf(required);
            path = new int[hand.size()/3]; best = new int[path.length];
            for (int i = 0; i < hand.size(); i++) firstCard.add(new ArrayList<Group>());
            candidates(0, 0, 0L, 0, 0, false);
            combine(0, 0, 0, false, 0);
        }
        private void candidates(int start, int used, long faces, int suits, int ranks, boolean wild) {
            for (int i = start; i < hand.size(); i++) {
                int id = hand.get(i);
                boolean joker = id >= 104;
                if (joker && wild) continue;
                long bit = joker ? 0 : 1L << face(id);
                if ((faces & bit) != 0) continue;
                int nextSuits = joker ? suits : suits | (1 << suit(id));
                int nextRanks = joker ? ranks : ranks | (1 << rank(id));
                if (Integer.bitCount(nextSuits) > 1 && Integer.bitCount(nextRanks) > 1) continue;
                int mask = used | (1 << i);
                if (reserve && mask == full) continue;
                boolean nextWild = wild || joker;
                if (Integer.bitCount(mask) >= 3) {
                    RemikPatterns p = RemikPatterns.match(faces | bit, nextWild, -1);
                    if (p != null) firstCard.get(Integer.numberOfTrailingZeros(mask)).add(new Group(mask,p.points,p.run && !nextWild));
                }
                candidates(i+1, mask, faces | bit, nextSuits, nextRanks, nextWild);
            }
        }
        private void combine(int start, int used, int points, boolean clean, int depth) {
            for (int i = start; i < firstCard.size(); i++) {
                if ((used & (1 << i)) != 0) continue;
                for (Group g : firstCard.get(i)) {
                    if ((g.mask & used) != 0) continue;
                    int joined = used | g.mask;
                    if (reserve && joined == full) continue;
                    boolean hasClean = clean || g.clean;
                    int sum = points + g.points;
                    boolean legal = opened || (hasClean && sum >= 51);
                    int value = (legal ? 10000 : 0) + (!opened && hasClean ? 250 : 0) + Integer.bitCount(joined)*100 + sum;
                    path[depth] = g.mask;
                    if ((joined & mustUse) == mustUse && value > rating) {
                        mask = joined; rating = value; playable = legal; bestLength = depth+1;
                        System.arraycopy(path,0,best,0,bestLength);
                    }
                    combine(i+1, joined, sum, hasClean, depth+1);
                }
            }
        }
        String groups() {
            StringJoiner groups = new StringJoiner("|");
            for (int j = 0; j < bestLength; j++) {
                StringJoiner cards = new StringJoiner(",");
                for (int i = 0; i < hand.size(); i++) if ((best[j] & (1 << i)) != 0) cards.add(String.valueOf(hand.get(i)));
                groups.add(cards.toString());
            }
            return groups.toString();
        }
    }
}
