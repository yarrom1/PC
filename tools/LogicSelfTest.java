import dev.tfgcalc.logic.*;
import dev.tfgcalc.logic.Forging.*;
import java.util.*;

public class LogicSelfTest {
    static int fails = 0;
    static void check(boolean ok, String msg) { if (!ok) { fails++; System.out.println("FAIL: " + msg); } }

    // Независимая реализация: BFS по состояниям (работа, три последних действия).
    static int refSolve(int target, int start, List<Rule> rules, int max) {
        record St(int w, int a, int b, int c) {}
        java.util.function.Predicate<St> goal = s -> s.w == target && rules.stream().allMatch(r -> Forging.ruleOk(r, s.a, s.b, s.c));
        St s0 = new St(start, 0, 0, 0);
        if (goal.test(s0)) return 0;
        Set<St> seen = new HashSet<>(); seen.add(s0);
        ArrayDeque<Object[]> q = new ArrayDeque<>(); q.add(new Object[]{s0, 0});
        while (!q.isEmpty()) {
            Object[] e = q.poll(); St s = (St) e[0]; int d = (int) e[1];
            for (int x = 1; x <= 8; x++) {
                int w = s.w + Forging.DELTA[x];
                if (w < 0 || w > max) continue;
                St n = new St(w, x, s.a, s.b);
                if (!seen.add(n)) continue;
                if (goal.test(n)) return d + 1;
                q.add(new Object[]{n, d + 1});
            }
        }
        return -1;
    }

    public static void main(String[] args) {
        // Ковка: пример из справочника TFG, голова кирки, цель 83
        List<Rule> pick = List.of(new Rule(Cat.PUNCH, Order.LAST), new Rule(Cat.BEND, Order.NOT_LAST), new Rule(Cat.DRAW, Order.NOT_LAST));
        int[] p = Forging.bestPlan(83, 0, 150, pick, new int[3]);
        check(p != null && p.length == 10, "pickaxe 83 length 10");
        int w = 0; for (int x : p) w += Forging.DELTA[x];
        check(w == 83, "pickaxe sums to 83");
        check(Forging.bestPlan(83, 83, 150, List.of(), new int[3]).length == 0, "already on target without rules");

        Random rnd = new Random(7);
        Cat[] cats = Cat.values(); Order[] ords = Order.values();
        int solvable = 0;
        for (int i = 0; i < 200; i++) {
            List<Rule> rules = new ArrayList<>();
            int nr = 1 + rnd.nextInt(3);
            for (int k = 0; k < nr; k++) rules.add(new Rule(cats[rnd.nextInt(6)], ords[rnd.nextInt(5)]));
            int t = rnd.nextInt(151), st = rnd.nextInt(4) == 0 ? rnd.nextInt(151) : 0;
            int exp = refSolve(t, st, rules, 150);
            int[] got = Forging.bestPlan(t, st, 150, rules, new int[3]);
            int gl = got == null ? -1 : got.length;
            check(exp == gl, "case " + i + " expected " + exp + " got " + gl + " " + rules + " t=" + t + " s=" + st);
            if (got != null) {
                solvable++;
                int ww = st, a = 0, b = 0, c = 0; boolean inb = true;
                for (int x : got) { ww += Forging.DELTA[x]; c = b; b = a; a = x; if (ww < 0 || ww > 150) inb = false; }
                final int fa = a, fb = b, fc = c;
                check(inb && ww == t && rules.stream().allMatch(r -> Forging.ruleOk(r, fa, fb, fc)) || got.length == 0, "plan valid, case " + i);
            }
        }
        System.out.println("forging: random cases solvable " + solvable + "/200");

        // Сплавы
        Alloys.Comp[] bronze = Alloys.ALL[0].comps();
        double[] pct = Alloys.defaultPct(bronze);
        check(pct[0] == 75.0 && pct[1] == 25.0, "bronze default pct");
        Alloys.Calc c = Alloys.calc(bronze, 0, 750, new double[]{.75, .25});
        check(c != null && c.total == 1000 && c.amounts[1] == 250, "bronze 750 Cu -> 250 Sn");
        check(c.minM[1] == 188 && c.maxM[1] == 321, "tin range 188..321, got " + c.minM[1] + ".." + c.maxM[1]);
        Alloys.Calc c2 = Alloys.calc(bronze, 1, 100, new double[]{.75, .25});
        check(c2.amounts[0] == 300 && c2.total == 400, "bronze 100 Sn -> 300 Cu");
        double[] np = Alloys.setPct(pct, bronze, 0, 72);
        check(np != null && Math.abs(np[1] - 28) < 1e-9, "set cu 72 -> sn 28");
        check(Alloys.setPct(pct, bronze, 0, 90) == null, "cu 90 rejected");
        Alloys.Alloy black = Alloys.ALL[2];
        double[] bp = Alloys.defaultPct(black.comps());
        check(Math.abs(bp[0] + bp[1] + bp[2] - 100) < 1e-9, "black bronze default sums to 100");
        double[] bp2 = Alloys.setPct(bp, black.comps(), 1, 20);
        check(bp2 != null && Math.abs(bp2[0] + bp2[1] + bp2[2] - 100) < 1e-9, "black bronze ag 20 keeps sum 100");
        for (Alloys.Alloy al : Alloys.ALL) {
            double[] d = Alloys.defaultPct(al.comps());
            double s = 0; for (double v : d) s += v;
            check(Math.abs(s - 100) < 1e-9, al.ru() + " defaults sum 100");
            double[] w2 = new double[d.length]; for (int i = 0; i < d.length; i++) w2[i] = d[i] / 100;
            Alloys.Calc cc = Alloys.calc(al.comps(), 0, 600, w2);
            check(cc != null && !cc.tooBig, al.ru() + " calc 600");
            if (cc != null && !cc.tooBig) {
                long sum = 0; for (int i = 0; i < d.length; i++) {
                    sum += cc.amounts[i];
                    double pc = cc.amounts[i] * 100.0 / cc.total;
                    check(pc >= al.comps()[i].lo() - 1e-6 && pc <= al.comps()[i].hi() + 1e-6, al.ru() + " comp " + i + " in range " + pc);
                }
                check(sum == cc.total, al.ru() + " sums to total");
            }
        }

        // Калькулятор
        check(Expr.eval("2+3*4") == 14, "2+3*4");
        check(Expr.eval("(1+2)*3") == 9, "(1+2)*3");
        check(Expr.eval("10/4") == 2.5, "10/4");
        check(Expr.eval("-3+5") == 2, "-3+5");
        check(Expr.format(Expr.eval("0.1+0.2")).equals("0.3"), "0.1+0.2 formats as 0.3, got " + Expr.format(Expr.eval("0.1+0.2")));
        check(Expr.format(1000).equals("1000"), "format 1000");
        for (String bad : new String[]{"1/0", "2+", "(1", "abc", "1..2+"}) {
            try { Expr.eval(bad); check(false, "should fail: " + bad); } catch (IllegalArgumentException ok) { }
        }
        System.out.println(fails == 0 ? "ALL OK" : fails + " FAILURES");
        System.exit(fails == 0 ? 0 : 1);
    }
}
