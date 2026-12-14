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
 * Compares the length of a range {@code text[from, to)}, in bytes of UTF-8, with a limit. A UTF-16 unit is one byte to
 * three, a pair being four of two, so each unit is counted as one and has at most two more. Each check stops as soon as the
 * characters left can change nothing either way, and reads no character of most texts. A lone surrogate, which has no
 * UTF-8, counts three, and so does the half of a pair that the range cuts.
 */
final class Utf8Length {

    private Utf8Length() {
    }

    /** Whether the range is more than {@code maxBytes} bytes of UTF-8. */
    static boolean isLongerThan(CharSequence text, int from, int to, int maxBytes) {
        int spare = maxBytes - (to - from);
        for (int i = from; spare >= 0 && spare < 2L * (to - i); ) {
            int cp = TextRange.codePointAt(text, i, to);
            spare -= bytesPastUnits(cp);
            i += Character.charCount(cp);
        }
        return spare < 0;
    }

    /** Whether the range is fewer than {@code minBytes} bytes of UTF-8. */
    static boolean isShorterThan(CharSequence text, int from, int to, int minBytes) {
        int missing = minBytes - (to - from);
        for (int i = from; missing > 0 && missing <= 2L * (to - i); ) {
            int cp = TextRange.codePointAt(text, i, to);
            missing -= bytesPastUnits(cp);
            i += Character.charCount(cp);
        }
        return missing > 0;
    }

    /** How many bytes of UTF-8 a character has more than its UTF-16 units. */
    private static int bytesPastUnits(int cp) {
        return cp < 0x80 ? 0 : cp < 0x800 ? 1 : 2;
    }
}
