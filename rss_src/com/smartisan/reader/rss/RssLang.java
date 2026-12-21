package com.smartisan.reader.rss;

import java.util.Locale;

/**
 * v5.6.46: tiny offline language check for the "翻译系统相同语言内容" sub-option.
 *
 * Counts characters per writing system in the leading part of an article and maps the
 * system language to the script it is normally written in. That is enough to tell a Chinese
 * article from an English one on a Chinese phone — the common case where auto-translation
 * would otherwise ask the model to translate a text into its own language. Latin-script
 * languages are not told apart from one another (English / French / German all count as
 * Latin), which keeps the check cheap, predictable and network-free.
 *
 * Pure JVM (no Android imports) so the rules can be unit-tested.
 */
public final class RssLang {

    static final int HAN = 0, KANA = 1, HANGUL = 2, LATIN = 3, CYRILLIC = 4, ARABIC = 5,
            DEVANAGARI = 6, THAI = 7, GREEK = 8, HEBREW = 9, OTHER = 10, SCRIPTS = 11;

    /** Below this many letters the sample is too short to guess a language reliably. */
    static final int MIN_LETTERS = 12;
    /** Only the leading characters are inspected; enough to dominate the result, cheap to scan. */
    static final int SAMPLE = 1200;

    private static final String LATIN_LANGS = " en fr de es it pt nl sv da no nb nn fi pl cs sk "
            + "hu ro tr vi id ms tl ca hr sl lv lt et sw af ga cy is mt eu gl lb ";

    private RssLang() {
    }

    /** True when {@code text} is written in the same language as the device's system language. */
    public static boolean sameAsSystem(String text) {
        String lang;
        try {
            lang = Locale.getDefault().getLanguage();
        } catch (Throwable t) {
            lang = null;
        }
        return sameLanguage(lang, text);
    }

    /**
     * True when {@code text} is in {@code systemLang} (ISO 639-1, e.g. "zh", "en"; region and
     * script suffixes such as "zh-CN" / "pt_BR" are ignored). Unknown languages or samples too
     * short to classify answer false, so the caller keeps translating as before.
     */
    public static boolean sameLanguage(String systemLang, String text) {
        if (systemLang == null || text == null) return false;
        String lang = systemLang.trim().toLowerCase(Locale.US);
        int cut = lang.indexOf('-');
        if (cut < 0) cut = lang.indexOf('_');
        if (cut > 0) lang = lang.substring(0, cut);
        if (lang.length() == 0) return false;
        int[] c = count(text);
        int total = 0;
        int dom = OTHER;
        for (int i = 0; i < SCRIPTS; i++) {
            total += c[i];
            if (c[i] > c[dom]) dom = i;
        }
        if (total < MIN_LETTERS) return false;
        if ("zh".equals(lang)) {
            // Chinese: Han dominates and there is no meaningful kana (kana means Japanese).
            return dom == HAN && c[KANA] * 4 < c[HAN];
        }
        if ("ja".equals(lang)) {
            // Japanese: kana present and not a stray character inside a Chinese text.
            return c[KANA] >= 2 && (c[KANA] + c[HAN]) >= c[LATIN] && c[KANA] * 5 >= c[HAN];
        }
        if ("ko".equals(lang)) return dom == HANGUL;
        int want = scriptFor(lang);
        if (want < 0) return false;
        return dom == want;
    }

    private static int scriptFor(String lang) {
        if ("zh".equals(lang)) return HAN;
        if ("ja".equals(lang)) return KANA;
        if ("ko".equals(lang)) return HANGUL;
        if ("ru".equals(lang) || "uk".equals(lang) || "bg".equals(lang) || "sr".equals(lang)
                || "mk".equals(lang) || "be".equals(lang) || "kk".equals(lang)) return CYRILLIC;
        if ("ar".equals(lang) || "fa".equals(lang) || "ur".equals(lang) || "ps".equals(lang)) return ARABIC;
        if ("hi".equals(lang) || "mr".equals(lang) || "ne".equals(lang)) return DEVANAGARI;
        if ("th".equals(lang)) return THAI;
        if ("el".equals(lang)) return GREEK;
        if ("he".equals(lang) || "yi".equals(lang)) return HEBREW;
        if (LATIN_LANGS.contains(" " + lang + " ")) return LATIN;
        return -1;
    }

    /** Counts letters per writing system in the leading {@link #SAMPLE} characters of {@code text}. */
    static int[] count(String text) {
        int[] c = new int[SCRIPTS];
        int n = Math.min(text.length(), SAMPLE);
        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            if (ch < 128) {
                if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')) c[LATIN]++;
                continue;
            }
            if ((ch >= 0x4E00 && ch <= 0x9FFF) || (ch >= 0x3400 && ch <= 0x4DBF)
                    || (ch >= 0xF900 && ch <= 0xFAFF)) {
                c[HAN]++;
            } else if ((ch >= 0x3040 && ch <= 0x30FF) || (ch >= 0x31F0 && ch <= 0x31FF)) {
                c[KANA]++;
            } else if ((ch >= 0xAC00 && ch <= 0xD7AF) || (ch >= 0x1100 && ch <= 0x11FF)
                    || (ch >= 0x3130 && ch <= 0x318F)) {
                c[HANGUL]++;
            } else if (ch >= 0x0400 && ch <= 0x04FF) {
                c[CYRILLIC]++;
            } else if ((ch >= 0x0600 && ch <= 0x06FF) || (ch >= 0x0750 && ch <= 0x077F)) {
                c[ARABIC]++;
            } else if (ch >= 0x0900 && ch <= 0x097F) {
                c[DEVANAGARI]++;
            } else if (ch >= 0x0E00 && ch <= 0x0E7F) {
                c[THAI]++;
            } else if (ch >= 0x0370 && ch <= 0x03FF) {
                c[GREEK]++;
            } else if (ch >= 0x0590 && ch <= 0x05FF) {
                c[HEBREW]++;
            } else if (Character.isLetter(ch)) {
                c[OTHER]++;
            }
        }
        return c;
    }
}
