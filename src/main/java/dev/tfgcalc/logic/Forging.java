package dev.tfgcalc.logic;

import java.util.*;

/**
 * Решатель ковки TerraFirmaCraft: кратчайшая последовательность действий,
 * после которой стрелка работы стоит на цели, а три последних действия
 * удовлетворяют правилам рецепта.
 */
public final class Forging {
    private Forging() {}

    public enum Cat { HIT, DRAW, PUNCH, BEND, UPSET, SHRINK }

    public enum Order { LAST, NOT_LAST, SECOND_LAST, THIRD_LAST, ANY }

    public record Rule(Cat cat, Order order) {}

    /** Номера действий: 1 лёгкий, 2 средний, 3 сильный удар, 4 вытяжка, 5 пробивка, 6 сгиб, 7 осадка, 8 усадка. */
    public static final int[] DELTA = {0, -3, -6, -9, -15, 2, 7, 13, 16};
    public static final Cat[] CAT = {null, Cat.HIT, Cat.HIT, Cat.HIT, Cat.DRAW, Cat.PUNCH, Cat.BEND, Cat.UPSET, Cat.SHRINK};
    public static final String[] NAME = {"", "Лёгкий удар", "Средний удар", "Сильный удар", "Вытяжка", "Пробивка", "Сгиб", "Осадка", "Усадка"};

    /** a, b, c: последнее, предпоследнее и третье с конца действие (0 если не было). */
    public static boolean ruleOk(Rule r, int a, int b, int c) {
        Cat c1 = CAT[a], c2 = CAT[b], c3 = CAT[c], t = r.cat();
        return switch (r.order()) {
            case ANY -> c1 == t || c2 == t || c3 == t;
            case LAST -> c1 == t;
            case NOT_LAST -> c1 != t && (c2 == t || c3 == t);
            case SECOND_LAST -> c2 == t;
            case THIRD_LAST -> c3 == t;
        };
    }

    private static boolean isGoal(int w, int a, int b, int c, int target, List<Rule> rules) {
        if (w != target) return false;
        for (Rule r : rules) if (!ruleOk(r, a, b, c)) return false;
        return true;
    }

    private static int enc(int w, int a, int b, int c) {
        return ((w * 9 + a) * 9 + b) * 9 + c;
    }

    /**
     * @param hist последние три уже сделанных действия {последнее, предпоследнее, третье}, нули если не было
     * @return план (номера действий); пустой массив: уже готово; null: решения нет
     */
    public static int[] bestPlan(int target, int start, int max, List<Rule> rules, int[] hist) {
        if (start < 0 || start > max || target < 0 || target > max) return null;
        if (isGoal(start, hist[0], hist[1], hist[2], target, rules)) return new int[0];
        int size = (max + 1) * 729;
        short[] dist = new short[size];
        Arrays.fill(dist, (short) -1);
        Map<Integer, List<int[]>> preds = new HashMap<>();
        int s0 = enc(start, hist[0], hist[1], hist[2]);
        dist[s0] = 0;
        List<Integer> frontier = new ArrayList<>();
        frontier.add(s0);
        List<Integer> goals = new ArrayList<>();
        int depth = 0;
        while (!frontier.isEmpty() && goals.isEmpty() && depth < 80) {
            List<Integer> next = new ArrayList<>();
            for (int s : frontier) {
                int c = s % 9;
                int q = (s - c) / 9;
                int b = q % 9;
                q = (q - b) / 9;
                int a = q % 9;
                int w = (q - a) / 9;
                for (int x = 1; x <= 8; x++) {
                    int nw = w + DELTA[x];
                    if (nw < 0 || nw > max) continue;
                    int t = enc(nw, x, a, b);
                    if (dist[t] == -1) {
                        dist[t] = (short) (depth + 1);
                        List<int[]> l = new ArrayList<>();
                        l.add(new int[]{s, x});
                        preds.put(t, l);
                        if (isGoal(nw, x, a, b, target, rules)) goals.add(t);
                        else next.add(t);
                    } else if (dist[t] == depth + 1) {
                        preds.get(t).add(new int[]{s, x});
                    }
                }
            }
            frontier = next;
            depth++;
        }
        if (goals.isEmpty()) return null;

        int D = depth;
        List<int[]> paths = new ArrayList<>();
        for (int g : goals) {
            if (paths.size() >= 800) break;
            walk(g, s0, D, preds, new ArrayDeque<>(), paths, 800);
        }
        int[] best = null;
        int bestSw = Integer.MAX_VALUE;
        Set<String> seen = new HashSet<>();
        for (int[] p : paths) {
            int[] c = canon(p, start, max);
            if (!seen.add(Arrays.toString(c))) continue;
            int sw = switches(c);
            if (sw < bestSw) {
                bestSw = sw;
                best = c;
            }
        }
        return best;
    }

    private static void walk(int s, int s0, int D, Map<Integer, List<int[]>> preds,
                             ArrayDeque<Integer> acc, List<int[]> out, int cap) {
        if (out.size() >= cap) return;
        List<int[]> p = preds.get(s);
        if (p == null) {
            if (s == s0 && acc.size() == D) {
                int[] seq = new int[D];
                int i = D - 1;
                for (int x : acc) seq[i--] = x;
                out.add(seq);
            }
            return;
        }
        for (int[] e : p) {
            acc.addLast(e[1]);
            walk(e[0], s0, D, preds, acc, out, cap);
            acc.removeLast();
            if (out.size() >= cap) return;
        }
    }

    private static boolean simulate(int start, int[] seq, int max) {
        int w = start;
        for (int x : seq) {
            w += DELTA[x];
            if (w < 0 || w > max) return false;
        }
        return true;
    }

    /** Всё, что до трёх финальных действий, можно переставлять: группируем одинаковые действия подряд. */
    private static int[] canon(int[] seq, int start, int max) {
        int D = seq.length;
        if (D <= 3) return seq;
        List<Integer> pos = new ArrayList<>(), neg = new ArrayList<>();
        for (int i = 0; i < D - 3; i++) (DELTA[seq[i]] > 0 ? pos : neg).add(seq[i]);
        pos.sort((a, b) -> DELTA[b] - DELTA[a]);
        neg.sort((a, b) -> DELTA[a] - DELTA[b]);
        for (int variant = 0; variant < 2; variant++) {
            int[] cand = new int[D];
            int k = 0;
            List<Integer> first = variant == 0 ? pos : neg, second = variant == 0 ? neg : pos;
            for (int x : first) cand[k++] = x;
            for (int x : second) cand[k++] = x;
            for (int i = D - 3; i < D; i++) cand[k++] = seq[i];
            if (simulate(start, cand, max)) return cand;
        }
        return seq;
    }

    private static int switches(int[] seq) {
        int n = 0;
        for (int i = 1; i < seq.length; i++) if (seq[i] != seq[i - 1]) n++;
        return n;
    }

    public static String sgn(int d) {
        return (d > 0 ? "+" : "-") + Math.abs(d);
    }
}
