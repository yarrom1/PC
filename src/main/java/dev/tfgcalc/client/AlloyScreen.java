package dev.tfgcalc.client;

import dev.tfgcalc.logic.Alloys;
import dev.tfgcalc.logic.Alloys.Calc;
import dev.tfgcalc.logic.Alloys.Comp;
import dev.tfgcalc.logic.Expr;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Расчёт сплава по количеству одного металла; доли можно менять в пределах допусков. */
public class AlloyScreen extends TabScreen {
    private static int alloy = 0;
    private static int src = 0;
    private static String amount = "";
    private static boolean ingots = false;
    private static double[] pct = Alloys.defaultPct(Alloys.ALL[0].comps());

    private EditBox amtBox;
    private EditBox[] pctBoxes;
    private boolean updating;
    private Calc res;
    private String msg = "";

    public AlloyScreen() {
        super(1);
    }

    private static String fmt(double v) {
        return Expr.format(v);
    }

    private static String fmtIngots(long mb) {
        return fmt(Math.round(mb) / 100.0);
    }

    @Override
    protected void build() {
        Alloys.Alloy al = Alloys.ALL[alloy];
        Comp[] cs = al.comps();

        addRenderableWidget(Button.builder(Component.literal("Сплав: " + al.ru()), b -> {
            alloy = (alloy + 1) % Alloys.ALL.length;
            src = 0;
            pct = Alloys.defaultPct(Alloys.ALL[alloy].comps());
            rebuildWidgets();
        }).bounds(left, 32, 190, 20).build());

        addRenderableWidget(Button.builder(Component.literal(ingots ? "Ед.: слитки" : "Ед.: мБ"), b -> {
            ingots = !ingots;
            rebuildWidgets();
        }).bounds(left + 194, 32, 106, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Известно: " + cs[src].ru()), b -> {
            src = (src + 1) % Alloys.ALL[alloy].comps().length;
            rebuildWidgets();
        }).bounds(left, 56, 150, 20).build());

        amtBox = new EditBox(font, left + 154, 56, 70, 20, Component.empty());
        amtBox.setMaxLength(12);
        amtBox.setFilter(s -> s.matches("\\d{0,9}([.,]\\d{0,2})?"));
        amtBox.setValue(amount);
        amtBox.setHint(Component.literal(ingots ? "слитков" : "мБ"));
        amtBox.setResponder(s -> {
            amount = s;
            recompute();
        });
        addRenderableWidget(amtBox);

        addRenderableWidget(Button.builder(Component.literal("Сброс долей"), b -> {
            pct = Alloys.defaultPct(Alloys.ALL[alloy].comps());
            rebuildWidgets();
        }).bounds(left + 228, 56, 72, 20).build());

        pctBoxes = new EditBox[cs.length];
        for (int i = 0; i < cs.length; i++) {
            final int j = i;
            EditBox b = new EditBox(font, left + 106, 90 + i * 30, 38, 18, Component.empty());
            b.setMaxLength(6);
            b.setFilter(s -> s.matches("\\d{0,3}([.,]\\d{0,2})?"));
            b.setValue(fmt(Math.round(pct[i] * 10) / 10.0));
            b.setResponder(s -> {
                if (updating) return;
                onPercent(j, s);
            });
            pctBoxes[i] = b;
            addRenderableWidget(b);
        }
        recompute();
    }

    private void onPercent(int j, String text) {
        Comp[] cs = Alloys.ALL[alloy].comps();
        double p = parseNum(text);
        double[] np = Double.isNaN(p) ? null : Alloys.setPct(pct, cs, j, p);
        if (np == null) {
            pctBoxes[j].setTextColor(0xFFFF6B6B);
            return;
        }
        pctBoxes[j].setTextColor(0xFFE0E0E0);
        pct = np;
        updating = true;
        for (int k = 0; k < cs.length; k++) {
            if (k != j) {
                pctBoxes[k].setValue(fmt(Math.round(pct[k] * 10) / 10.0));
                pctBoxes[k].setTextColor(0xFFE0E0E0);
            }
        }
        updating = false;
        recompute();
    }

    private void recompute() {
        res = null;
        msg = "";
        double v = parseNum(amount);
        if (Double.isNaN(v) || v <= 0) {
            msg = "Введите, сколько у вас есть выбранного металла";
            return;
        }
        long x = Math.round(ingots ? v * 100 : v);
        if (x <= 0) {
            msg = "Слишком мало металла";
            return;
        }
        Comp[] cs = Alloys.ALL[alloy].comps();
        double[] w = new double[cs.length];
        for (int i = 0; i < w.length; i++) w[i] = pct[i] / 100;
        Calc r = Alloys.calc(cs, src, x, w);
        if (r == null) msg = "Из такого количества сплав в допуске не получить";
        else if (r.tooBig) msg = "Слишком большое количество";
        else res = r;
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        Comp[] cs = Alloys.ALL[alloy].comps();
        for (int i = 0; i < cs.length; i++) {
            int y = 90 + i * 30;
            boolean isSrc = i == src;
            String name = font.plainSubstrByWidth(cs[i].ru(), 100);
            g.drawString(font, name, left, y + 5, isSrc ? GOLD : WHITE, false);
            g.drawString(font, "%", left + 146, y + 5, GRAY, false);
            g.drawString(font, "(" + fmt(cs[i].lo()) + "-" + fmt(cs[i].hi()) + ")", left + 158, y + 5, GRAY, false);
            if (res != null) {
                String a = res.amounts[i] + " мБ";
                g.drawString(font, a, left + W - font.width(a), y + 5, isSrc ? GOLD : GREEN, false);
                String range = "можно от " + res.minM[i] + " до " + res.maxM[i] + " мБ";
                g.drawString(font, range, left + 4, y + 18, GRAY, false);
            }
        }
        int sy = 90 + cs.length * 30 + 4;
        if (res != null) {
            g.drawString(font, "Всего: " + res.total + " мБ (" + fmtIngots(res.total) + " слитков)", left, sy, WHITE, false);
            g.drawString(font, "Допустимый итог: " + res.totalMin + " - " + res.totalMax + " мБ", left, sy + 12, GRAY, false);
        } else if (!msg.isEmpty()) {
            g.drawString(font, msg, left, sy, amount.isEmpty() ? GRAY : RED, false);
        }
    }
}
