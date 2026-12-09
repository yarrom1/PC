package dev.tfgcalc.client;

import dev.tfgcalc.logic.Expr;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;

/** Обычный калькулятор: ввод с клавиатуры или кнопками, Enter или «=» считает. */
public class CalcScreen extends TabScreen {
    private static String expr = "";
    private static final Deque<String> history = new ArrayDeque<>();

    private static final String[][] KEYS = {
            {"C", "(", ")", "/"},
            {"7", "8", "9", "*"},
            {"4", "5", "6", "-"},
            {"1", "2", "3", "+"},
            {"0", ".", "<", "="},
    };

    private EditBox box;
    private String live = "";
    private boolean liveOk;

    public CalcScreen() {
        super(2);
    }

    @Override
    protected void build() {
        box = new EditBox(font, left, 32, W, 20, Component.empty());
        box.setMaxLength(80);
        box.setFilter(s -> s.chars().allMatch(c -> "0123456789+-*/()., ".indexOf(c) >= 0));
        box.setValue(expr);
        box.setResponder(s -> {
            expr = s;
            updateLive();
        });
        addRenderableWidget(box);
        setInitialFocus(box);

        for (int r = 0; r < KEYS.length; r++) {
            for (int c = 0; c < 4; c++) {
                final String k = KEYS[r][c];
                String label = k.equals("<") ? "Стереть" : k;
                addRenderableWidget(Button.builder(Component.literal(label), b -> press(k))
                        .bounds(left + c * 76, 86 + r * 22, 72, 20).build());
            }
        }
        updateLive();
    }

    private void press(String k) {
        switch (k) {
            case "C" -> box.setValue("");
            case "<" -> {
                String v = box.getValue();
                if (!v.isEmpty()) box.setValue(v.substring(0, v.length() - 1));
            }
            case "=" -> evaluate();
            default -> box.insertText(k);
        }
        setFocused(box);
        box.setFocused(true);
    }

    private void updateLive() {
        if (expr.isBlank()) {
            live = "";
            liveOk = false;
            return;
        }
        try {
            live = "= " + Expr.format(Expr.eval(expr));
            liveOk = true;
        } catch (IllegalArgumentException e) {
            live = "...";
            liveOk = false;
        }
    }

    private void evaluate() {
        if (expr.isBlank()) return;
        try {
            String r = Expr.format(Expr.eval(expr));
            history.addFirst(expr.trim() + " = " + r);
            while (history.size() > 6) history.removeLast();
            box.setValue(r);
        } catch (IllegalArgumentException e) {
            live = "Ошибка: " + e.getMessage();
            liveOk = false;
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            evaluate();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        g.pose().pushPose();
        g.pose().scale(2f, 2f, 1f);
        g.drawString(font, font.plainSubstrByWidth(live, (W - 4) / 2), (left + 2) / 2, 60 / 2,
                liveOk ? GREEN : GRAY, false);
        g.pose().popPose();
        int y = 86 + KEYS.length * 22 + 6;
        int i = 0;
        for (String h : history) {
            g.drawString(font, font.plainSubstrByWidth(h, W), left, y + i * 11, i == 0 ? WHITE : GRAY, false);
            if (++i >= 3) break;
        }
    }
}
