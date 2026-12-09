package dev.tfgcalc.client;

import dev.tfgcalc.logic.Forging;
import dev.tfgcalc.logic.Forging.Cat;
import dev.tfgcalc.logic.Forging.Order;
import dev.tfgcalc.logic.Forging.Rule;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Пошаговая ковка: показывает минимальный план и подсвечивает следующее действие. */
public class ForgeScreen extends TabScreen {
    private static final String[] CAT_NAMES = {"-", "Удар", "Вытяжка", "Пробивка", "Сгиб", "Осадка", "Усадка"};
    private static final Cat[] CAT_ENUM = {null, Cat.HIT, Cat.DRAW, Cat.PUNCH, Cat.BEND, Cat.UPSET, Cat.SHRINK};
    private static final String[] ORDER_NAMES = {"последнее", "не последнее", "предпоследнее", "третье с конца", "любое из трёх"};
    private static final Order[] ORDER_ENUM = {Order.LAST, Order.NOT_LAST, Order.SECOND_LAST, Order.THIRD_LAST, Order.ANY};
    private static final String[] PAD_NAMES = {"", "Лёгкий", "Средний", "Сильный", "Вытяжка", "Пробить", "Сгиб", "Осадка", "Усадка"};

    private record Preset(String name, int[] cats, int[] orders) {
    }

    private static final Preset[] PRESETS = {
            new Preset("Только цель", new int[]{0, 0, 0}, new int[]{0, 0, 0}),
            new Preset("Голова кирки", new int[]{3, 4, 2}, new int[]{0, 1, 1}),
            new Preset("Плита (3 удара)", new int[]{1, 1, 1}, new int[]{0, 2, 3}),
    };

    // Состояние живёт между открытиями окна.
    private static int start = 0;
    private static int target = 0;
    private static int max = 150;
    private static final List<Integer> done = new ArrayList<>();
    private static final int[] cats = new int[3];
    private static final int[] orders = new int[3];
    private static int preset = 0;

    private EditBox curBox, tgtBox, maxBox;
    private final Button[] pads = new Button[9];
    private boolean updating;
    private int[] plan;
    private String msg = "";

    public ForgeScreen() {
        super(0);
    }

    private static int cur() {
        int w = start;
        for (int a : done) w += Forging.DELTA[a];
        return w;
    }

    private static int[] hist() {
        int[] h = new int[3];
        int n = done.size();
        for (int k = 0; k < 3; k++) h[k] = n - 1 - k >= 0 ? done.get(n - 1 - k) : 0;
        return h;
    }

    private static List<Rule> rules() {
        List<Rule> r = new ArrayList<>();
        for (int i = 0; i < 3; i++) if (cats[i] > 0) r.add(new Rule(CAT_ENUM[cats[i]], ORDER_ENUM[orders[i]]));
        return r;
    }

    private void recompute() {
        plan = Forging.bestPlan(target, cur(), max, rules(), hist());
    }

    private void sync() {
        updating = true;
        curBox.setValue(String.valueOf(cur()));
        updating = false;
        recompute();
    }

    private EditBox numBox(int x, int y, int w, int value, Consumer<Integer> onChange) {
        EditBox b = new EditBox(font, x, y, w, 20, Component.empty());
        b.setMaxLength(3);
        b.setFilter(s -> s.matches("\\d{0,3}"));
        b.setValue(String.valueOf(value));
        b.setResponder(s -> {
            if (!updating) onChange.accept(parseInt(s, 0));
        });
        addRenderableWidget(b);
        return b;
    }

    @Override
    protected void build() {
        int y0 = 32;
        curBox = numBox(left + 42, y0, 36, cur(), v -> {
            start = Math.min(v, max);
            done.clear();
            msg = "";
            recompute();
        });
        tgtBox = numBox(left + 110, y0, 36, target, v -> {
            target = v;
            recompute();
        });
        maxBox = numBox(left + 178, y0, 38, max, v -> {
            max = Math.max(1, v);
            recompute();
        });
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> undo())
                .bounds(left + 220, y0, 38, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сброс"), b -> {
            done.clear();
            msg = "";
            sync();
        }).bounds(left + 262, y0, 38, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Рецепт: " + (preset < 0 ? "свой" : PRESETS[preset].name())), b -> {
            preset = (preset + 1) % PRESETS.length;
            System.arraycopy(PRESETS[preset].cats(), 0, cats, 0, 3);
            System.arraycopy(PRESETS[preset].orders(), 0, orders, 0, 3);
            recompute();
            rebuildWidgets();
        }).bounds(left, 56, W, 20).build());

        for (int i = 0; i < 3; i++) {
            final int row = i;
            int y = 78 + i * 22;
            addRenderableWidget(Button.builder(Component.literal(CAT_NAMES[cats[i]]), b -> {
                cats[row] = (cats[row] + 1) % CAT_NAMES.length;
                preset = -1; // свой рецепт; следующий щелчок по кнопке рецепта вернёт первый пресет
                recompute();
                rebuildWidgets();
            }).bounds(left, y, 96, 20).build());
            Button ob = Button.builder(Component.literal(ORDER_NAMES[orders[i]]), b -> {
                orders[row] = (orders[row] + 1) % ORDER_NAMES.length;
                recompute();
                rebuildWidgets();
            }).bounds(left + 100, y, 200, 20).build();
            ob.active = cats[i] > 0;
            addRenderableWidget(ob);
        }

        int[][] layout = {{1, 2, 3, 4}, {5, 6, 7, 8}};
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 4; c++) {
                final int a = layout[r][c];
                String label = a + " " + PAD_NAMES[a] + " " + Forging.sgn(Forging.DELTA[a]);
                pads[a] = Button.builder(Component.literal(label), b -> act(a))
                        .bounds(left + c * 76, 204 + r * 22, 72, 20).build();
                addRenderableWidget(pads[a]);
            }
        }
        recompute();
    }

    private void act(int a) {
        int w = cur() + Forging.DELTA[a];
        if (w < 0 || w > max) {
            msg = "Это действие выводит стрелку за шкалу (0.." + max + ")";
            return;
        }
        msg = "";
        done.add(a);
        sync();
    }

    private void undo() {
        if (!done.isEmpty()) done.remove(done.size() - 1);
        msg = "";
        sync();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = getFocused() instanceof EditBox eb && eb.isFocused();
        if (!typing) {
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8) {
                act(key - GLFW.GLFW_KEY_1 + 1);
                return true;
            }
            if (key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_8) {
                act(key - GLFW.GLFW_KEY_KP_1 + 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                undo();
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        int ty = 38;
        g.drawString(font, "Сейчас", left, ty, GRAY, false);
        g.drawString(font, "Цель", left + 82, ty, GRAY, false);
        g.drawString(font, "Макс", left + 150, ty, GRAY, false);

        int y = 154;
        if (plan == null) {
            g.drawString(font, "Нет решения для этой цели и правил", left, y, RED, false);
        } else if (plan.length == 0) {
            g.drawString(font, "Готово: работа равна цели, правила выполнены", left, y, GREEN, false);
        } else {
            g.drawString(font, "Минимум осталось действий: " + plan.length, left, y, WHITE, false);
            int a = plan[0];
            g.drawString(font, "Дальше: " + PAD_NAMES[a] + " (" + Forging.sgn(Forging.DELTA[a]) + ")   клавиша " + a,
                    left, y + 12, GOLD, false);
            StringBuilder sb = new StringBuilder();
            for (int x : plan) sb.append(Forging.sgn(Forging.DELTA[x])).append(' ');
            List<FormattedCharSequence> lines = font.split(Component.literal(sb.toString().trim()), W);
            for (int i = 0; i < Math.min(lines.size(), 3); i++) {
                g.drawString(font, lines.get(i), left, y + 26 + i * 11, i == 0 ? WHITE : GRAY, false);
            }
        }
        if (!msg.isEmpty()) g.drawString(font, msg, left, 192, RED, false);
    }

    @Override
    protected void renderOver(GuiGraphics g) {
        if (plan != null && plan.length > 0) {
            Button b = pads[plan[0]];
            g.renderOutline(b.getX() - 1, b.getY() - 1, b.getWidth() + 2, b.getHeight() + 2, GOLD);
        }
    }
}
