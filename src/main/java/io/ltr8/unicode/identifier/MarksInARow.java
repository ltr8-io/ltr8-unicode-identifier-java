/*
 * Copyright (c) 2026, Litterat Pty Ltd. All Rights Reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.ltr8.unicode.identifier;

/**
 * Where a text first has more than {@link #MOST} marks in a row, which {@link IdentifierParser} refuses before it puts a
 * text in a form: the JDK's normalizer sorts a run of marks in time that grows with the square of the run, and a run
 * of at most 30, which a form lengthens to 63 at most, keeps a form linear in the text. It reads each unit once, in
 * place, and allocates nothing.
 *
 * <p>The run is counted in the text as written, with no form applied, as the hub's {@code docs/parser.md} states it. A
 * character whose General_Category is a mark counts one, whatever its combining class, and so do U+FF9E and U+FF9F,
 * letters that NFKC makes the marks U+3099 and U+309A. A default ignorable that is no mark neither counts nor ends a
 * run, since {@link Normalization#NFKC_CASEFOLD} removes it and joins the runs on its two sides. Anything else ends
 * the run, a lone surrogate among it. General_Category is the JDK's.
 */
final class MarksInARow {

    /** UAX #15's Stream-Safe Text Format allows no more non-starters in a row. */
    static final int MOST = 30;

    /**
     * Whether each character of the Basic Multilingual Plane counts, and whether it is a default ignorable that is no
     * mark, a bit each, read when the class is loaded: {@link Character#getType} and the table of default ignorables,
     * asked of every character read, doubled the time of reading a long name of a script beyond Latin.
     */
    private static final long[] COUNTS_IN_THE_BMP = new long[(Character.MAX_VALUE + 1) / Long.SIZE];
    private static final long[] IGNORED_IN_THE_BMP = new long[(Character.MAX_VALUE + 1) / Long.SIZE];

    static {
        for (int c = 0; c <= Character.MAX_VALUE; c++) {
            if (counts(c)) {
                COUNTS_IN_THE_BMP[c >>> 6] |= 1L << c;
            } else if (NfkcCasefold.isDefaultIgnorable(c)) {
                IGNORED_IN_THE_BMP[c >>> 6] |= 1L << c;
            }
        }
    }

    private MarksInARow() {
    }

    /** Where the first run of more than {@link #MOST} marks in {@code text[from, to)} begins, into {@code text}, or -1. */
    static int longRun(CharSequence text, int from, int to) {
        // Most names are shorter than a run that is refused, and are not read.
        if (to - from <= MOST) {
            return -1;
        }
        int run = 0;
        int begun = -1;
        for (int i = from; i < to; ) {
            int at = i;
            char c = TextRange.charAt(text, i++);
            // No mark is below U+0300, and the soft hyphen is the one default ignorable there.
            if (c < 0x300) {
                if (c != 0xAD) {
                    run = 0;
                }
                continue;
            }
            boolean counts = (COUNTS_IN_THE_BMP[c >>> 6] & 1L << c) != 0;
            boolean ignored = (IGNORED_IN_THE_BMP[c >>> 6] & 1L << c) != 0;
            if (Character.isHighSurrogate(c) && i < to) {
                char low = TextRange.charAt(text, i);
                if (Character.isLowSurrogate(low)) {
                    int cp = Character.toCodePoint(c, low);
                    counts = counts(cp);
                    ignored = !counts && NfkcCasefold.isDefaultIgnorable(cp);
                    i++;
                }
            }
            if (counts) {
                if (run++ == 0) {
                    begun = at;
                }
                if (run > MOST) {
                    return begun;
                }
            } else if (!ignored) {
                run = 0;
            }
        }
        return -1;
    }

    private static boolean counts(int cp) {
        return switch (Character.getType(cp)) {
            case Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true;
            default -> cp == 0xFF9E || cp == 0xFF9F;
        };
    }
}
