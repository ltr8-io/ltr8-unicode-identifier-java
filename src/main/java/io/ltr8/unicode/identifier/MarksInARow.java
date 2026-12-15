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
 * {@link Unicode#longRunOfMarks}: one pass that reads each unit of a well-formed text once and normalizes nothing, since
 * what it guards is the time a normalizer takes over a long run.
 */
final class MarksInARow {

    /** UAX #15's Stream-Safe Text Format allows no more non-starters in a row. */
    static final int MOST = 30;

    private MarksInARow() {
    }

    static int longRun(CharSequence text, int from, int to) {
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
            int cp = c;
            if (Character.isHighSurrogate(c) && i < to) {
                char low = TextRange.charAt(text, i);
                if (Character.isLowSurrogate(low)) {
                    cp = Character.toCodePoint(c, low);
                    i++;
                }
            }
            if (counts(cp)) {
                if (run++ == 0) {
                    begun = at;
                }
                if (run > MOST) {
                    return begun;
                }
            } else if (!NfkcCasefold.isDefaultIgnorable(cp)) {
                run = 0;
            }
        }
        return -1;
    }

    /** A mark, or U+FF9E or U+FF9F, letters that NFKC makes U+3099 and U+309A, marks it puts in order. */
    private static boolean counts(int cp) {
        return switch (Character.getType(cp)) {
            case Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true;
            default -> cp == 0xFF9E || cp == 0xFF9F;
        };
    }
}
