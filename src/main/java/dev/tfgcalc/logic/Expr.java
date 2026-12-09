package dev.tfgcalc.logic;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Вычисление выражений для обычного калькулятора: + - * / скобки, унарный минус, десятичная точка. */
public final class Expr {
    private final String s;
    private int pos;

    private Expr(String s) { this.s = s; }

    /** @throws IllegalArgumentException если выражение неверное или деление на ноль */
    public static double eval(String text) {
        Expr p = new Expr(text.replace(" ", "").replace(',', '.'));
        double v = p.expr();
        if (p.pos != p.s.length()) throw new IllegalArgumentException("лишние символы");
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException("ошибка");
        return v;
    }

    public static String format(double v) {
        BigDecimal b = BigDecimal.valueOf(v).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros();
        if (b.scale() < 0) b = b.setScale(0);
        return b.toPlainString();
    }

    private char peek() { return pos < s.length() ? s.charAt(pos) : '\0'; }

    private double expr() {
        double v = term();
        while (peek() == '+' || peek() == '-') {
            char op = s.charAt(pos++);
            double r = term();
            v = op == '+' ? v + r : v - r;
        }
        return v;
    }

    private double term() {
        double v = factor();
        while (peek() == '*' || peek() == '/') {
            char op = s.charAt(pos++);
            double r = factor();
            if (op == '/' && r == 0) throw new IllegalArgumentException("деление на ноль");
            v = op == '*' ? v * r : v / r;
        }
        return v;
    }

    private double factor() {
        char c = peek();
        if (c == '-') { pos++; return -factor(); }
        if (c == '+') { pos++; return factor(); }
        if (c == '(') {
            pos++;
            double v = expr();
            if (peek() != ')') throw new IllegalArgumentException("нет закрывающей скобки");
            pos++;
            return v;
        }
        int st = pos;
        while (Character.isDigit(peek()) || peek() == '.') pos++;
        if (st == pos) throw new IllegalArgumentException("ожидалось число");
        return Double.parseDouble(s.substring(st, pos));
    }
}
