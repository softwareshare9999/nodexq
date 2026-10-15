package com.tyl.xiangqi.ndxq;

import android.content.Context;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 全局界面文案入口：Android 资源按系统语言选择 values（越南语，默认）或 values-zh（中文）。
 *
 * <p>棋谱、PGN/XQF 文件与引擎通信仍保存中文记谱与中文标签，保证与其他象棋软件互通；
 * 只在显示层通过 {@link #notation(String)} 等方法转换为当前语言。</p>
 */
public final class I18n {
    private static volatile Context appContext;

    private static final String PIECES = "车車俥马馬傌相象仕士帅帥将將炮砲兵卒";
    private static final String DIGITS = "一二三四五六七八九1-9１-９";
    private static final Pattern NOTATION = Pattern.compile(
            "(?:([前中后後])|([一二三四五]))?([" + PIECES + "])([" + DIGITS + "])?([进進退平])([" + DIGITS + "])");

    private I18n() {}

    static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    public static String t(int resId) {
        Context context = appContext;
        return context == null ? "" : context.getString(resId);
    }

    public static String t(int resId, Object... args) {
        Context context = appContext;
        return context == null ? "" : context.getString(resId, args);
    }

    private static boolean localizeNotation() {
        Context context = appContext;
        return context != null && context.getResources().getBoolean(R.bool.localize_notation);
    }

    /** 把文本中的中文记谱（如“炮二平五”“前马进７”）转换为当前语言；中文界面原样返回。 */
    public static String notation(String text) {
        if (text == null || text.isEmpty() || !localizeNotation()) return text;
        Matcher m = NOTATION.matcher(text);
        if (!m.find()) return text;
        StringBuffer out = new StringBuffer(text.length() + 16);
        do {
            String position = m.group(1);
            String ordinal = m.group(2);
            String file = m.group(4);
            boolean hasPrefix = position != null || ordinal != null;
            if (hasPrefix == (file != null)) {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                continue;
            }
            StringBuilder move = new StringBuilder(pieceWord(m.group(3).charAt(0))).append(' ');
            if (position != null) move.append(positionWord(position.charAt(0)));
            else if (ordinal != null) move.append(t(R.string.notation_nth, digit(ordinal.charAt(0))));
            else move.append(digit(file.charAt(0)));
            move.append(' ').append(actionWord(m.group(5).charAt(0)))
                    .append(' ').append(digit(m.group(6).charAt(0)));
            m.appendReplacement(out, Matcher.quoteReplacement(move.toString()));
        } while (m.find());
        m.appendTail(out);
        return out.toString();
    }

    /** GameReportCalculator 的中文质量代码（优/中/差/错/★）转换为棋盘徽标文字。 */
    public static String qualityLabel(String code) {
        if ("优".equals(code)) return t(R.string.quality_good);
        if ("中".equals(code)) return t(R.string.quality_fair);
        if ("差".equals(code)) return t(R.string.quality_poor);
        if ("错".equals(code)) return t(R.string.quality_mistake);
        return code;
    }

    /** 等级分历史中持久化的“胜/和/负”。 */
    public static String ratingResult(String stored) {
        if ("胜".equals(stored)) return t(R.string.rating_result_win);
        if ("和".equals(stored)) return t(R.string.rating_result_draw);
        if ("负".equals(stored)) return t(R.string.rating_result_loss);
        return stored;
    }

    /** 最近对局文件名中持久化的“先胜/先负/先和”。 */
    public static String recentResult(String stored) {
        if ("先胜".equals(stored)) return t(R.string.recent_result_red_win);
        if ("先负".equals(stored)) return t(R.string.recent_result_red_loss);
        if ("先和".equals(stored)) return t(R.string.recent_result_draw);
        return stored;
    }

    private static String pieceWord(char piece) {
        switch (piece) {
            case '车': case '車': case '俥': return t(R.string.piece_rook);
            case '马': case '馬': case '傌': return t(R.string.piece_horse);
            case '相': case '象': return t(R.string.piece_elephant_red);
            case '仕': case '士': return t(R.string.piece_advisor_red);
            case '帅': case '帥': case '将': case '將': return t(R.string.piece_king_red);
            case '炮': case '砲': return t(R.string.piece_cannon);
            default: return t(R.string.piece_pawn_red);
        }
    }

    private static String positionWord(char position) {
        if (position == '前') return t(R.string.notation_front);
        if (position == '中') return t(R.string.notation_middle);
        return t(R.string.notation_rear);
    }

    private static String actionWord(char action) {
        if (action == '平') return t(R.string.notation_traverse);
        if (action == '退') return t(R.string.notation_retreat);
        return t(R.string.notation_advance);
    }

    private static int digit(char ch) {
        int index = "一二三四五六七八九".indexOf(ch);
        if (index >= 0) return index + 1;
        if (ch >= '１' && ch <= '９') return ch - '０';
        return ch - '0';
    }
}
