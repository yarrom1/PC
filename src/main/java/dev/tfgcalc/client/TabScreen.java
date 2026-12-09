package dev.tfgcalc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Общий каркас: три вкладки сверху, панель под содержимое. */
public abstract class TabScreen extends Screen {
    public static final int W = 300;
    static final int WHITE = 0xFFFFFFFF;
    static final int GRAY = 0xFFAAAAAA;
    static final int GOLD = 0xFFFFD34D;
    static final int GREEN = 0xFF7CE08A;
    static final int RED = 0xFFFF6B6B;

    static int lastTab = 0;

    private static final String[] TAB_NAMES = {"Ковка", "Сплавы", "Калькулятор"};

    protected int left;
    private final int tab;

    protected TabScreen(int tab) {
        super(Component.literal("TFG Calc"));
        this.tab = tab;
        lastTab = tab;
    }

    public static Screen create(int tab) {
        return switch (tab) {
            case 1 -> new AlloyScreen();
            case 2 -> new CalcScreen();
            default -> new ForgeScreen();
        };
    }

    @Override
    protected final void init() {
        left = (width - W) / 2;
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal(TAB_NAMES[i]),
                    btn -> Minecraft.getInstance().setScreen(create(idx)))
                    .bounds(left + i * 101, 6, 98, 20).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }
        build();
    }

    /** Добавляет виджеты вкладки (ниже y = 30). */
    protected abstract void build();

    /** Текст и фигуры под виджетами. */
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
    }

    /** Подсветка поверх виджетов. */
    protected void renderOver(GuiGraphics g) {
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(left - 6, 2, left + W + 6, height - 2, 0xC8101418);
        renderContent(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
        renderOver(g);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static int parseInt(String s, int dflt) {
        try {
            return s.isEmpty() ? dflt : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return dflt;
        }
    }

    static double parseNum(String s) {
        try {
            return Double.parseDouble(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
