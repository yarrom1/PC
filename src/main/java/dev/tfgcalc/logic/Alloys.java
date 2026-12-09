package dev.tfgcalc.logic;

/** Сплавы TerraFirmaGreg (допуски в процентах) и расчёт состава от количества одного металла. */
public final class Alloys {
    private Alloys() {}

    public record Comp(String ru, String en, double lo, double hi) {}

    public record Alloy(String ru, String en, Comp[] comps) {}

    private static Comp cu(double lo, double hi) { return new Comp("Медь", "Copper", lo, hi); }
    private static Comp sn(double lo, double hi) { return new Comp("Олово", "Tin", lo, hi); }
    private static Comp zn(double lo, double hi) { return new Comp("Цинк", "Zinc", lo, hi); }
    private static Comp bi(double lo, double hi) { return new Comp("Висмут", "Bismuth", lo, hi); }
    private static Comp ag(double lo, double hi) { return new Comp("Серебро", "Silver", lo, hi); }
    private static Comp au(double lo, double hi) { return new Comp("Золото", "Gold", lo, hi); }
    private static Comp ni(double lo, double hi) { return new Comp("Никель", "Nickel", lo, hi); }
    private static Comp steel(double lo, double hi) { return new Comp("Сталь", "Steel", lo, hi); }
    private static Comp blackBronze(double lo, double hi) { return new Comp("Чёрная бронза", "Black Bronze", lo, hi); }
    private static Comp blackSteel(double lo, double hi) { return new Comp("Чёрная сталь", "Black Steel", lo, hi); }
    private static Comp bismuthBronze(double lo, double hi) { return new Comp("Висмутовая бронза", "Bismuth Bronze", lo, hi); }
    private static Comp sterling(double lo, double hi) { return new Comp("Стерлинговое серебро", "Sterling Silver", lo, hi); }
    private static Comp brass(double lo, double hi) { return new Comp("Латунь", "Brass", lo, hi); }
    private static Comp rose(double lo, double hi) { return new Comp("Розовое золото", "Rose Gold", lo, hi); }

    public static final Alloy[] ALL = {
        new Alloy("Бронза", "Bronze", new Comp[]{cu(70, 80), sn(20, 30)}),
        new Alloy("Висмутовая бронза", "Bismuth Bronze", new Comp[]{cu(50, 65), zn(20, 30), bi(10, 20)}),
        new Alloy("Чёрная бронза", "Black Bronze", new Comp[]{cu(50, 70), ag(10, 25), au(10, 25)}),
        new Alloy("Латунь", "Brass", new Comp[]{cu(70, 80), zn(20, 30)}),
        new Alloy("Розовое золото", "Rose Gold", new Comp[]{cu(15, 30), au(70, 85)}),
        new Alloy("Стерлинговое серебро", "Sterling Silver", new Comp[]{cu(20, 40), ag(60, 80)}),
        new Alloy("Слабая сталь", "Weak Steel", new Comp[]{steel(50, 70), ni(15, 25), blackBronze(15, 25)}),
        new Alloy("Слабая синяя сталь", "Weak Blue Steel", new Comp[]{blackSteel(50, 55), steel(20, 25), bismuthBronze(10, 15), sterling(10, 15)}),
        new Alloy("Слабая красная сталь", "Weak Red Steel", new Comp[]{blackSteel(50, 55), steel(20, 25), brass(10, 15), rose(10, 15)}),
    };

    private static final long INF = Long.MAX_VALUE / 4;

    public static final class Calc {
        public boolean tooBig;
        public long total;
        public long[] amounts;
        public long[] minM, maxM;
        public long totalMin, totalMax;
    }

    /** Доли по середине допуска, в процентах, сумма ровно 100. */
    public static double[] defaultPct(Comp[] comps) {
        double ms = 0;
        for (Comp c : comps) ms += (c.lo() + c.hi()) / 2;
        double[] pc = new double[comps.length];
        double sum = 0;
        for (int i = 0; i < pc.length; i++) {
            pc[i] = Math.round((comps[i].lo() + comps[i].hi()) / 2 / ms * 1000) / 10.0;
            sum += pc[i];
        }
        pc[0] = Math.round((pc[0] + (100 - sum)) * 10) / 10.0;
        return pc;
    }

    /** Меняет долю металла j на p, остальные подстраиваются пропорционально в допусках. null: нельзя. */
    public static double[] setPct(double[] cur, Comp[] comps, int j, double p) {
        int n = comps.length;
        double rem = 100 - p, sLo = 0, sHi = 0;
        for (int k = 0; k < n; k++) {
            if (k == j) continue;
            sLo += comps[k].lo();
            sHi += comps[k].hi();
        }
        double e = 1e-9;
        if (p < comps[j].lo() - e || p > comps[j].hi() + e || rem < sLo - e || rem > sHi + e) return null;
        double[] res = new double[n];
        boolean[] free = new boolean[n];
        int freeCount = 0;
        for (int k = 0; k < n; k++) if (k != j) { free[k] = true; freeCount++; }
        double left = rem;
        for (int guard = 0; guard < 12 && freeCount > 0; guard++) {
            double wsum = 0;
            for (int k = 0; k < n; k++) if (free[k]) wsum += Math.max(cur[k], 0.0001);
            int fixed = -1;
            double fv = 0;
            double[] share = new double[n];
            for (int k = 0; k < n; k++) {
                if (!free[k]) continue;
                share[k] = left * Math.max(cur[k], 0.0001) / wsum;
                if (share[k] < comps[k].lo() - e) { fixed = k; fv = comps[k].lo(); break; }
                if (share[k] > comps[k].hi() + e) { fixed = k; fv = comps[k].hi(); break; }
            }
            if (fixed >= 0) {
                res[fixed] = fv;
                left -= fv;
                free[fixed] = false;
                freeCount--;
            } else {
                for (int k = 0; k < n; k++) if (free[k]) { res[k] = share[k]; free[k] = false; }
                freeCount = 0;
            }
        }
        res[j] = p;
        return res;
    }

    /**
     * Подбирает целые мБ по долям (веса w, сумма 1). amounts[i] не меньше c[i] и не больше c[i]+a[i],
     * каждая доля в допуске, сумма равна T. null: не получается.
     */
    static long[] solveFixed(long T, double[] lo, double[] hi, long[] c, long[] a, double[] w) {
        int n = lo.length;
        long[] L = new long[n], U = new long[n];
        double[] t = new double[n];
        long sL = 0, sU = 0;
        for (int i = 0; i < n; i++) {
            L[i] = Math.max(c[i], (long) Math.ceil(lo[i] * T - 1e-9));
            U[i] = Math.min(c[i] + a[i], (long) Math.floor(hi[i] * T + 1e-9));
            if (L[i] > U[i]) return null;
            t[i] = w[i] * T;
            sL += L[i];
            sU += U[i];
        }
        if (sL > T || sU < T) return null;
        long[] m = new long[n];
        long sum = 0;
        for (int i = 0; i < n; i++) {
            m[i] = Math.min(U[i], Math.max(L[i], Math.round(t[i])));
            sum += m[i];
        }
        for (int guard = 0; sum != T && guard < 50; guard++) {
            int best = -1;
            double bv = 0;
            for (int i = 0; i < n; i++) {
                long room = sum > T ? m[i] - L[i] : U[i] - m[i];
                if (room <= 0) continue;
                double dev = m[i] - t[i];
                double score = sum > T ? dev : -dev;
                if (best < 0 || score > bv) { best = i; bv = score; }
            }
            if (best < 0) return null;
            long need = Math.abs(sum - T);
            long room2 = sum > T ? m[best] - L[best] : U[best] - m[best];
            long step = Math.min(need, room2);
            if (sum > T) { m[best] -= step; sum -= step; } else { m[best] += step; sum += step; }
        }
        return sum == T ? m : null;
    }

    /** Металл i задан количеством x (мБ); w: доли (сумма 1). null: из такого количества сплав в допуске не получить. */
    public static Calc calc(Comp[] comps, int i, long x, double[] w) {
        int n = comps.length;
        double[] lo = new double[n], hi = new double[n];
        for (int k = 0; k < n; k++) { lo[k] = comps[k].lo() / 100; hi[k] = comps[k].hi() / 100; }
        long Tlo = Math.max(x, (long) Math.ceil(x / hi[i] - 1e-9));
        long Thi = (long) Math.floor(x / lo[i] + 1e-9);
        Calc r = new Calc();
        if (Thi - Tlo > 300000) { r.tooBig = true; return r; }
        long[] c = new long[n], a = new long[n];
        for (int k = 0; k < n; k++) { c[k] = k == i ? x : 0; a[k] = k == i ? 0 : INF; }
        long[] minM = new long[n], maxM = new long[n];
        java.util.Arrays.fill(minM, Long.MAX_VALUE);
        java.util.Arrays.fill(maxM, Long.MIN_VALUE);
        long first = -1, last = -1, trec = -1;
        double ideal = x / w[i];
        for (long T = Tlo; T <= Thi; T++) {
            if (solveFixed(T, lo, hi, c, a, w) == null) continue;
            if (first < 0) first = T;
            last = T;
            if (trec < 0 || Math.abs(T - ideal) < Math.abs(trec - ideal)) trec = T;
            long[] L = new long[n], U = new long[n];
            long sL = 0, sU = 0;
            for (int k = 0; k < n; k++) {
                L[k] = k == i ? x : (long) Math.ceil(lo[k] * T - 1e-9);
                U[k] = k == i ? x : (long) Math.floor(hi[k] * T + 1e-9);
                sL += L[k];
                sU += U[k];
            }
            for (int k = 0; k < n; k++) {
                long l = Math.max(L[k], T - (sU - U[k]));
                long h = Math.min(U[k], T - (sL - L[k]));
                if (l < minM[k]) minM[k] = l;
                if (h > maxM[k]) maxM[k] = h;
            }
        }
        if (first < 0) return null;
        r.total = trec;
        r.amounts = solveFixed(trec, lo, hi, c, a, w);
        r.minM = minM;
        r.maxM = maxM;
        r.totalMin = first;
        r.totalMax = last;
        return r;
    }
}
