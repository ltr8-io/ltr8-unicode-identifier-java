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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * {@link Normalization#apply(CharSequence, int, int)}: the answer {@link Normalization#apply(String)} gives of the
 * range's own text, of every form, of a {@code String} and of another sequence, whatever stands outside the range; and
 * a whole {@code String} in the form answered with itself, as {@code apply(String)} answers it.
 */
class NormalizationRangeTest {

    /**
     * A sequence that fails the test where anything outside {@code [from, to)} of it is read, or the whole of it made a
     * {@code String} where the range is not the whole: a ranged form that reads past its range cannot pass with it.
     */
    private static final class Bounded implements CharSequence {

        private final String text;
        private final int from;
        private final int to;

        Bounded(String text, int from, int to) {
            this.text = text;
            this.from = from;
            this.to = to;
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            if (index < from || index >= to) {
                throw new AssertionError("read at " + index + ", outside [" + from + ", " + to + ")");
            }
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            if (start < from || end > to || start > end) {
                throw new AssertionError("[" + start + ", " + end + ") taken, outside [" + from + ", " + to + ")");
            }
            return text.substring(start, end);
        }

        @Override
        public String toString() {
            if (from != 0 || to != text.length()) {
                throw new AssertionError("the whole text made a String, of a range [" + from + ", " + to + ")");
            }
            return text;
        }
    }

    /** {@code form}'s ranged answer of {@code text[from, to)}, of each host, held to {@code apply(String)}. */
    private static void agrees(Normalization form, String text, int from, int to) {
        String slice = text.substring(from, to);
        String expected = form.apply(slice);
        String what = form + " of [" + from + ", " + to + ") of " + escaped(text);
        assertEquals(expected, form.apply(text, from, to), what);
        assertEquals(expected, form.apply(new StringBuilder(text), from, to), what);
        assertEquals(expected, form.apply(new Bounded(text, from, to), from, to), what);
        // A range that isNormalized calls normalized is answered with the range's own text, and only such a range.
        assertEquals(form.isNormalized(text, from, to), expected.equals(slice), what);
        if (form.isNormalized(new Bounded(text, from, to), from, to)) {
            assertEquals(slice, form.apply(text, from, to), what);
        }
    }

    private static String escaped(String text) {
        StringBuilder out = new StringBuilder();
        text.chars().forEach(c -> out.append(c >= 0x20 && c < 0x7F ? String.valueOf((char) c)
                : String.format("\\u%04X", c)));
        return out.toString();
    }

    /**
     * The texts on each side of a range would change the answer were they read: a combining mark just before the range
     * and just after it, which composes with what stands across the edge; a Hangul syllable whose jamo the range's end
     * splits; a lone surrogate at each edge, and a pair the range splits; a letter whose fold the range's start splits
     * from its marks.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aRangeIsAnsweredAsItsOwnTextWhateverStandsAroundIt(Normalization form) {
        List<String[]> around = List.of(
                new String[] {"e", "\u0301aE", "\u0301"},
                new String[] {"A\u0316", "\u0301", "\u0316"},
                new String[] {"x", "\uAC00\u1100", "\u1161\u11A8"},
                new String[] {"\u1100", "\u1161", "\u11A8"},
                new String[] {"\uD835", "\uDC00B\uD835", "\uDC00"},
                new String[] {"\uD83D\uDE00", "a\uDBFF", "\uDFFF\u0301"},
                new String[] {"\u1E9E", "\u0345\u0301", "\u0345"},
                new String[] {"\uFB01", "\u00AD", "\uFDFA"},
                new String[] {"", "\u212AE\u0301", ""},
                new String[] {"\u0F71", "\u0F72", "\u0F74"});
        for (String[] parts : around) {
            String text = parts[0] + parts[1] + parts[2];
            int from = parts[0].length();
            int to = from + parts[1].length();
            agrees(form, text, from, to);
            agrees(form, text, 0, to);
            agrees(form, text, from, text.length());
            agrees(form, text, from, from);
            agrees(form, text, 0, text.length());
        }
        // Read alone, e is e and U+0301 is itself in every form; read together they compose under NFC.
        assertEquals("e", form.apply("e\u0301", 0, 1));
        assertEquals("\u0301", form.apply("e\u0301", 1, 2));
    }

    /** A whole {@code String} in the form is answered with itself, as {@code apply(String)} answers it. */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aWholeStringInTheFormIsItself(Normalization form) {
        for (String written : List.of("total", "Caf\u00E9 \uFB01le", "\uAC00\u1100\u1161", "", "a\uD800",
                "\u0345\u0301\u03B1", "\uD835\uDC00")) {
            String text = form.apply(written);
            assertSame(text, form.apply(text), form + " " + escaped(text));
            assertSame(text, form.apply(text, 0, text.length()), form + " " + escaped(text));
        }
        String upper = "Total";
        assertSame(upper, Normalization.NONE.apply(upper, 0, upper.length()));
    }

    /** The README's examples of the forms answer as the README says. */
    @Test
    void theReadmesExamplesAnswerAsItSays() {
        assertEquals("file", Normalization.NFKC.apply("\uFB01le"));
        assertEquals("strasse", Normalization.NFKC_CASEFOLD.apply("Stra\u00DFe"));
        assertEquals("content-type", Normalization.ASCII_CASEFOLD.apply("Content-Type"));
        assertEquals(false, Normalization.NFC.isNormalized("cafe\u0301"));
        assertEquals("file", Normalization.NFKC.apply("x = \uFB01le;", 4, 7));
    }

    /**
     * Equal to {@code apply(String)} of the slice over random texts of the characters that move a form, and random
     * ranges of them, of every form: on whichever JDK runs it, so of its Unicode.
     */
    @Test
    void aRandomRangeIsAnsweredAsItsOwnText() {
        String[] pieces = {"a", "b", "E", "Z", "_", "1", "\u00E9", "\u00C9", "\u0301", "\u0316", "\u0345", "\u0344",
            "\u1100", "\u1161", "\u11A8", "\uAC00", "\uFB01", "\uFDFA", "\u00AD", "\u200C", "\u200D", "\uD800",
            "\uDC00", "\uD835\uDC00", "\u1E9E", "\u00DF", "\u212A", "\u0F77", "\u0F71", "\u13A0", "\uAB70", "\u03B1",
            "\u1FB4", "\u0CCB", "\u0E33", "\u3099", "\uFF9E", "\u2126", " "};
        Random random = new Random(20261228L);
        int asked = 0;
        for (int n = 0; n < 100_000; n++) {
            StringBuilder built = new StringBuilder();
            int length = random.nextInt(12);
            for (int i = 0; i < length; i++) {
                built.append(pieces[random.nextInt(pieces.length)]);
            }
            String text = built.toString();
            int from = random.nextInt(text.length() + 1);
            int to = from + random.nextInt(text.length() - from + 1);
            for (Normalization form : Normalization.values()) {
                agrees(form, text, from, to);
                asked++;
            }
        }
        assertEquals(700_000, asked);
    }

    /** A range that is not one of the text is the caller's fault, as every ranged form of the library has it. */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aRangeOutsideTheTextIsRefusedAsEveryRangedFormRefusesOne(Normalization form) {
        assertThrows(IndexOutOfBoundsException.class, () -> form.apply("abc", -1, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> form.apply("abc", 0, 4));
        assertThrows(IndexOutOfBoundsException.class, () -> form.apply("abc", 2, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> form.isNormalized("abc", 2, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> IdentifierFormat.STANDARD.readIdentifier("abc", 2, 1));
        assertThrows(NullPointerException.class, () -> form.apply(null, 0, 0));
    }

    /**
     * The port's own cost, which no rule promises: a whole {@code String} of ASCII in the form is answered with no
     * allocation in every form, and a range of one with the one copy that is the answer.
     */
    @Test
    void theRangedFormCostsNothingOfAWholeStringInTheForm() {
        var threads = ManagementFactory.getThreadMXBean();
        assumeTrue(threads instanceof com.sun.management.ThreadMXBean);
        var allocation = (com.sun.management.ThreadMXBean) threads;
        assumeTrue(allocation.isThreadAllocatedMemorySupported() && allocation.isThreadAllocatedMemoryEnabled());
        String name = "total_count";
        List<String> costs = new ArrayList<>();
        for (Normalization form : Normalization.values()) {
            int calls = 1_000;
            int same = 0;
            long least = Long.MAX_VALUE;
            for (int round = 0; round < 5; round++) {
                long before = allocation.getCurrentThreadAllocatedBytes();
                for (int i = 0; i < calls; i++) {
                    same += form.apply(name, 0, name.length()) == name ? 1 : 0;
                }
                least = Math.min(least, allocation.getCurrentThreadAllocatedBytes() - before);
            }
            assertEquals(5 * calls, same, form.toString());
            if (least != 0) {
                costs.add(form + " allocates " + least + " bytes in " + calls + " calls");
            }
        }
        assertTrue(costs.isEmpty(), costs::toString);
    }
}
