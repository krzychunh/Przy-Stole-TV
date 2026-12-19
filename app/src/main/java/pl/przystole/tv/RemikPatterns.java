package pl.przystole.tv;

import java.util.HashMap;
import java.util.Map;

/** All legal face sequences and sets, shared by move validation and the bot's hand search. */
final class RemikPatterns {
    private static final Map<Long,RemikPatterns> natural = new HashMap<>();
    private static final Map<Long,RemikPatterns> withJoker = new HashMap<>();
    final boolean run;
    final int points;
    final int[] order;
    final long faces;

    private RemikPatterns(boolean run, int points, int[] order) {
        this.run = run; this.points = points; this.order = order;
        long mask = 0;
        for (int face : order) mask |= 1L << face;
        faces = mask;
    }
    static {
        for (int rank = 1; rank <= 13; rank++) {
            for (int suits = 1; suits < 16; suits++) {
                int length = Integer.bitCount(suits);
                if (length < 3) continue;
                int[] order = new int[length]; int pos = 0;
                for (int s = 0; s < 4; s++) if ((suits & (1 << s)) != 0) order[pos++] = s * 13 + rank - 1;
                add(new RemikPatterns(false, length * Remik.value(rank), order));
            }
        }
        for (int s = 0; s < 4; s++) {
            for (int first = 1; first <= 12; first++) {
                for (int last = first + 2; last <= Math.min(14, first + 12); last++) {
                    int[] order = new int[last - first + 1]; int points = 0;
                    for (int r = first; r <= last; r++) {
                        order[r-first] = s * 13 + (r == 14 ? 0 : r-1);
                        points += r == 1 ? 1 : Remik.value(r);
                    }
                    add(new RemikPatterns(true, points, order));
                }
            }
        }
    }
    private static void add(RemikPatterns p) {
        RemikPatterns old = natural.get(p.faces);
        if (old == null || p.points > old.points) natural.put(p.faces, p);
        for (int face : p.order) {
            long known = p.faces ^ (1L << face);
            old = withJoker.get(known);
            // Equal-valued joker substitutions use the lowest face, as in the original rules engine.
            if (old == null || p.points > old.points ||
                (p.points == old.points && face < Long.numberOfTrailingZeros(old.faces & ~known)))
                withJoker.put(known, p);
        }
    }
    static RemikPatterns match(long faces, boolean wild, int boundFace) {
        if (!wild) return natural.get(faces);
        if (boundFace < 0) return withJoker.get(faces);
        long bound = 1L << boundFace;
        return (faces & bound) == 0 ? natural.get(faces | bound) : null;
    }
}
