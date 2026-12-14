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
 * Reads a range {@code text[from, to)} as the text the range holds. {@link Character#codePointAt(CharSequence, int)}
 * and {@code codePointBefore} read to the end of the whole text: at a range that cuts a surrogate pair they would
 * answer a code point half of which lies outside it.
 */
final class TextRange {

    private TextRange() {
    }

    /**
     * The character at {@code i}. Every loop over a text reads it here: a {@code String} is asked as one, so that its
     * reads stay direct where a program passes other sequences too, and {@code charAt} would be a virtual call.
     */
    static char charAt(CharSequence text, int i) {
        return text instanceof String string ? string.charAt(i) : text.charAt(i);
    }

    /** The code point that begins at {@code i}, for {@code i} in a range that ends at {@code to}. */
    static int codePointAt(CharSequence text, int i, int to) {
        char high = charAt(text, i);
        if (Character.isHighSurrogate(high) && i + 1 < to) {
            char low = charAt(text, i + 1);
            if (Character.isLowSurrogate(low)) {
                return Character.toCodePoint(high, low);
            }
        }
        return high;
    }

    /** The code point that ends before {@code i}, for {@code i} past the start {@code from} of a range. */
    static int codePointBefore(CharSequence text, int i, int from) {
        char low = charAt(text, i - 1);
        if (Character.isLowSurrogate(low) && i - 1 > from) {
            char high = charAt(text, i - 2);
            if (Character.isHighSurrogate(high)) {
                return Character.toCodePoint(high, low);
            }
        }
        return low;
    }

    /** Where the first surrogate of the range with no other half in it stands, or -1. */
    static int loneSurrogate(CharSequence text, int from, int to) {
        for (int i = from; i < to; ) {
            int cp = codePointAt(text, i, to);
            if (cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE) {
                return i;
            }
            i += Character.charCount(cp);
        }
        return -1;
    }

    /** The range as a {@code String}, which is {@code text} itself where that is a {@code String} and whole. */
    static String string(CharSequence text, int from, int to) {
        return from == 0 && to == text.length() ? text.toString() : text.subSequence(from, to).toString();
    }
}
