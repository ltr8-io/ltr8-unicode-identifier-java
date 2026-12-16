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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link MarksInARow}, the scan behind {@link IdentifierLimitException.Limit#MARKS_IN_A_ROW}: the rule of each kind of
 * character, an index into the text passed, and what it reads. The hub's cases state the rule through the parser
 * ({@link HubVectorsTest}); this holds what no case can, the reads, and the rule where no parser would reach it.
 * Characters beyond ASCII are escapes.
 */
class MarksInARowTest {

    private static final String ABOVE = "\u0301";
    private static final String BELOW = "\u0316";
    private static final int MEBI = 1 << 20;

    private static int longRun(CharSequence text) {
        return MarksInARow.longRun(text, 0, text.length());
    }

    /** U+0301 and U+0316 in turn. */
    private static String inTurn(int length) {
        return (ABOVE + BELOW).repeat(length / 2 + 1).substring(0, length);
    }

    /** The count is of what the scan reads, and no clock's, so it holds on any machine and under any compiler. */
    @Test
    void aMebiOfCharactersIsReadOnceAtMost() {
        Counted marks = new Counted(inTurn(MEBI), 0, MEBI);
        assertEquals(0, longRun(marks));
        assertEquals(31, marks.reads, "nothing past the 31st mark is read");

        String runsOfThirty = ("q" + inTurn(30)).repeat(MEBI / 31 + 1).substring(0, MEBI);
        Counted runs = new Counted(runsOfThirty, 0, MEBI);
        assertEquals(-1, longRun(runs));
        assertEquals(MEBI, runs.reads);

        String last = "q" + inTurn(31);
        String joined = ("q" + inTurn(15) + "\u200C" + inTurn(15)).repeat(MEBI / 32).substring(0, MEBI - last.length())
                + last;
        Counted atTheEnd = new Counted(joined, 0, MEBI);
        assertEquals(MEBI - 31, longRun(atTheEnd));
        assertEquals(MEBI, atTheEnd.reads);
    }

    /** Mn, Mn of class 0, Mc, Me, and two supplementary marks. */
    @Test
    void thirtyMarksOfEachCategoryAreAllowedAndThirtyOneAreNot() {
        for (String mark : List.of(ABOVE, "\u0E31", "\u0903", "\u20DD", "\uD834\uDD67", "\uD834\uDD65")) {
            assertEquals(-1, longRun("q" + mark.repeat(30)), mark);
            assertEquals(1, longRun("q" + mark.repeat(31)), mark);
            assertEquals(0, longRun(mark.repeat(31)), mark);
        }
    }

    @Test
    void theHalfWidthSoundMarksCountAndOtherLettersDoNot() {
        for (String c : List.of("\uFF9E", "\uFF9F")) {
            assertEquals(-1, longRun("\uFF76" + c.repeat(30)), c);
            assertEquals(1, longRun("\uFF76" + c.repeat(31)), c);
            assertEquals(1, longRun("q" + ABOVE.repeat(15) + c + ABOVE.repeat(15)), c);
        }
        for (String c : List.of("\u309B", "\u309C", "\uFF70", "\u02BC")) {
            assertEquals(-1, longRun("q" + ABOVE.repeat(15) + c + ABOVE.repeat(16)), c);
        }
    }

    /** U+00AD is below U+0300, where no mark is, and U+2065 and U+E0FFF are default ignorable and assigned nowhere. */
    @Test
    void aDefaultIgnorableThatIsNoMarkJoinsTheTwoSidesOfIt() {
        for (String c : List.of("\u200C", "\u00AD", "\u115F", "\u2065", "\uDB43\uDFFF")) {
            assertEquals(1, longRun("q" + ABOVE.repeat(15) + c + ABOVE.repeat(16)), c);
            assertEquals(-1, longRun("q" + ABOVE.repeat(15) + c + ABOVE.repeat(15)), c);
            assertEquals(1 + c.length(), longRun("q" + c + ABOVE.repeat(31)), c);
        }
        assertEquals(1, longRun("q" + ABOVE.repeat(15) + "\u200C".repeat(1_000) + ABOVE.repeat(16)));
    }

    @Test
    void aDefaultIgnorableThatIsAMarkCounts() {
        for (String c : List.of("\u034F", "\uFE0F", "\uDB40\uDD00")) {
            assertEquals(1, longRun("q" + ABOVE.repeat(30) + c), c);
            assertEquals(-1, longRun("q" + ABOVE.repeat(29) + c), c);
        }
    }

    @Test
    void anythingElseEndsARunALoneSurrogateAmongIt() {
        for (String c : List.of("q", "1", " ", "\u0000", "\u1161", "\uFFFD", "\uD83D\uDE00", "\uD835", "\uDC00")) {
            assertEquals(-1, longRun("q" + ABOVE.repeat(30) + c + ABOVE.repeat(30)), c);
            assertEquals(31 + c.length(), longRun("q" + ABOVE.repeat(30) + c + ABOVE.repeat(31)), c);
        }
    }

    @Test
    void theIndexIsOfTheFirstRunsFirstMarkInUtf16UnitsOfTheTextPassed() {
        assertEquals(6, longRun("\uD840\uDC00".repeat(3) + ABOVE.repeat(31)));
        assertEquals(1, longRun("q" + ABOVE.repeat(31) + "q" + ABOVE.repeat(31)));
        String larger = "{ " + "q" + ABOVE.repeat(31) + " }";
        assertEquals(3, MarksInARow.longRun(larger, 2, larger.length() - 2));
        assertEquals(-1, MarksInARow.longRun(larger, 2, 33));
        assertEquals(3, MarksInARow.longRun(larger, 3, 34));
    }

    /** Marks either side of a range would make a run of more than 30 with the marks inside it, were they read. */
    @Test
    void aRangeIsReadInPlaceAndNothingOutsideIt() {
        String larger = ABOVE.repeat(30) + "q" + BELOW.repeat(30) + ABOVE.repeat(30);
        Counted range = new Counted(larger, 30, 61);
        assertEquals(-1, MarksInARow.longRun(range, 30, 61));
        assertEquals(31, range.reads);
        Counted shorter = new Counted(larger, 31, 61);
        assertEquals(-1, MarksInARow.longRun(shorter, 31, 61));
        assertEquals(0, shorter.reads, "a range of 30 units holds no run of 31, and is not read");
        assertEquals(31, MarksInARow.longRun(larger, 31, 91));
        assertEquals(-1, MarksInARow.longRun(larger, 0, 30));
    }

    /** A sequence that counts each read, fails one outside {@code [from, to)}, and cannot be copied. */
    private static final class Counted implements CharSequence {

        private final String backing;
        private final int from;
        private final int to;
        long reads;

        Counted(String backing, int from, int to) {
            this.backing = backing;
            this.from = from;
            this.to = to;
        }

        @Override
        public int length() {
            return backing.length();
        }

        @Override
        public char charAt(int index) {
            if (index < from || index >= to) {
                throw new AssertionError("read index " + index + " outside [" + from + ", " + to + ")");
            }
            reads++;
            return backing.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            throw new AssertionError("subSequence(" + start + ", " + end + ")");
        }

        @Override
        public String toString() {
            throw new AssertionError("toString()");
        }
    }
}
