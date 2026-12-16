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

import java.util.Arrays;

/**
 * Where, in a text a form changed, the character written starts whose form holds the value's character at an index:
 * the last code point boundary whose prefix normalizes to a prefix of the value that stops at or before the index. A
 * form normalizes a text in segments that normalize apart, so such a boundary ends a segment; between two is a run the
 * form composes or reorders as one, which is answered by its start, and a character the form deletes is passed over.
 *
 * <p>The boundaries are bisected by the length of their prefix's form, so that a text of n code points is normalized
 * O(log n) times and not n: the scan of every prefix takes most of a second over the longest text in
 * {@link Normalization#NFKC_CASEFOLD}, and a refusal is something anyone who sends a name can ask for. Two properties
 * of the forms make the bisection exact, and {@code WrittenIndexTest} holds both over every form:
 *
 * <ul>
 *   <li>a boundary whose prefix's form is the value's ends a segment, so the form of every longer prefix begins with
 *       it; and</li>
 *   <li>a prefix's form is never more than {@link #SHRINK} units longer than the form of a longer prefix that is the
 *       value's.</li>
 * </ul>
 *
 * <p>The length is not monotone: {@code L} and U+0304 are two characters in NFC, and with U+0323 after them one,
 * U+1E38, U+0323 being reordered before U+0304 and each composing. So a bisection that stops at a boundary whose
 * prefix's form is too long has proved only the boundaries {@link #SHRINK} units further on not to be the answer.
 */
final class WrittenIndex {

    /**
     * The most a prefix's form shrinks once more of the text is read, in UTF-16 units: one in every Unicode version a
     * JDK carries, by a composition that waits on a mark reordered before another. Four leaves room for a chain of them.
     */
    static final int SHRINK = 4;

    private final CharSequence text;
    private final int from;
    private final Normalization form;
    private final String value;
    /** The code point boundaries of the range, from {@code from} to {@code to}. */
    private final int[] at;
    /** The length of each boundary's prefix's form, or -1 until it is normalized. */
    private final int[] length;
    /** How much of each boundary's prefix's form is the value's, from its start. */
    private final int[] agree;

    private WrittenIndex(CharSequence text, int from, int to, Normalization form, String value) {
        this.text = text;
        this.from = from;
        this.form = form;
        this.value = value;
        int[] boundaries = new int[to - from + 1];
        int n = 0;
        boundaries[n++] = from;
        for (int i = from; i < to; ) {
            i += Character.charCount(TextRange.codePointAt(text, i, to));
            boundaries[n++] = i;
        }
        this.at = Arrays.copyOf(boundaries, n);
        this.length = new int[n];
        this.agree = new int[n];
        Arrays.fill(length, 1, n, -1);
    }

    /**
     * The index in {@code text} of the character written whose form, in {@code text[from, to)}'s, is {@code value}'s at
     * {@code valueIndex}.
     */
    static int of(CharSequence text, int from, int to, Normalization form, String value, int valueIndex) {
        return new WrittenIndex(text, from, to, form, value).last(valueIndex);
    }

    /**
     * Each round bisects the boundaries below {@code below} for the last whose prefix's form is short enough to be the
     * answer, and judges it. Where its form is not the value's, the answer's form is a prefix of its own, which bounds
     * the answer's length by how much of it agrees. Every round lowers {@code below}, and the first boundary, whose form
     * is empty, is always one.
     */
    private int last(int valueIndex) {
        int below = at.length;
        int most = valueIndex;
        // A boundary that is the value's, with a form no longer than {@code most}: the answer is no earlier.
        int known = 0;
        while (true) {
            int lo = known;
            for (int hi = below; hi - lo > 1; ) {
                int mid = (lo + hi) >>> 1;
                if (measured(mid) > most + SHRINK) {
                    hi = mid;
                } else {
                    lo = mid;
                    if (length[mid] <= most && agree[mid] == length[mid]) {
                        known = mid;
                    }
                }
            }
            measured(lo);
            if (agree[lo] == length[lo]) {
                if (length[lo] <= most) {
                    return at[lo];
                }
            } else {
                most = Math.min(most, agree[lo]);
                if (length[known] > most) {
                    known = 0;
                }
            }
            below = lo;
        }
    }

    /** The length of boundary {@code k}'s prefix's form, normalizing the prefix the first time it is asked. */
    private int measured(int k) {
        if (length[k] < 0) {
            String prefix = form.apply(TextRange.string(text, from, at[k]));
            int n = Math.min(prefix.length(), value.length());
            int i = 0;
            while (i < n && TextRange.charAt(prefix, i) == TextRange.charAt(value, i)) {
                i++;
            }
            length[k] = prefix.length();
            agree[k] = i;
        }
        return length[k];
    }
}
