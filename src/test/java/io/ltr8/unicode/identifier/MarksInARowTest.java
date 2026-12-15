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
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link Unicode#longRunOfMarks}: the rule of each kind of character, and an index into the text passed. The hub's
 * family {@code choice-marks-in-a-row} states the rule case by case ({@link HubVectorsTest}); this holds what no case
 * can, the cost and a range read in place.
 */
class MarksInARowTest {

    private static final String ABOVE = "́";
    private static final String BELOW = "̖";
    private static final int MEBI = 1 << 20;

    /** U+0301 and U+0316 in turn, the text issue #34 timed. */
    private static String inTurn(int length) {
        return (ABOVE + BELOW).repeat(length / 2 + 1).substring(0, length);
    }

    /** The count is of what the scan reads, and no clock's, so it holds on any machine and under any compiler. */
    @Test
    void aMebiOfCharactersIsReadOnceAtMost() {
        Counted marks = new Counted(inTurn(MEBI), 0, MEBI);
        assertEquals(0, Unicode.longRunOfMarks(marks));
        assertEquals(31, marks.reads, "nothing past the 31st mark is read");

        String runsOfThirty = ("q" + inTurn(30)).repeat(MEBI / 31 + 1).substring(0, MEBI);
        Counted runs = new Counted(runsOfThirty, 0, MEBI);
        assertEquals(-1, Unicode.longRunOfMarks(runs));
        assertEquals(MEBI, runs.reads);

        String last = "q" + inTurn(31);
        String joined = ("q" + inTurn(15) + "‌" + inTurn(15)).repeat(MEBI / 32).substring(0, MEBI - last.length())
                + last;
        Counted atTheEnd = new Counted(joined, 0, MEBI);
        assertEquals(MEBI - 31, Unicode.longRunOfMarks(atTheEnd));
        assertEquals(MEBI, atTheEnd.reads);
    }

    @Test
    void thirtyMarksOfEachCategoryAreAllowedAndThirtyOneAreNot() {
        for (String mark : List.of(ABOVE, "ั", "ः", "⃝", "𝅧", "𝅥")) {
            assertEquals(-1, Unicode.longRunOfMarks("q" + mark.repeat(30)), mark);
            assertEquals(1, Unicode.longRunOfMarks("q" + mark.repeat(31)), mark);
            assertEquals(0, Unicode.longRunOfMarks(mark.repeat(31)), mark);
        }
    }

    @Test
    void theHalfWidthSoundMarksCountAndOtherLettersDoNot() {
        for (String c : List.of("ﾞ", "ﾟ")) {
            assertEquals(-1, Unicode.longRunOfMarks("ｶ" + c.repeat(30)), c);
            assertEquals(1, Unicode.longRunOfMarks("ｶ" + c.repeat(31)), c);
            assertEquals(1, Unicode.longRunOfMarks("q" + ABOVE.repeat(15) + c + ABOVE.repeat(15)), c);
        }
        for (String c : List.of("゛", "゜", "ｰ", "ʼ")) {
            assertEquals(-1, Unicode.longRunOfMarks("q" + ABOVE.repeat(15) + c + ABOVE.repeat(16)), c);
        }
    }

    /** U+00AD is below U+0300, where no mark is, and U+2065 and U+E0FFF are default ignorable and assigned nowhere. */
    @Test
    void aDefaultIgnorableThatIsNoMarkJoinsTheTwoSidesOfIt() {
        for (String c : List.of("‌", "­", "ᅟ", "⁥", "󠏿")) {
            assertEquals(1, Unicode.longRunOfMarks("q" + ABOVE.repeat(15) + c + ABOVE.repeat(16)), c);
            assertEquals(-1, Unicode.longRunOfMarks("q" + ABOVE.repeat(15) + c + ABOVE.repeat(15)), c);
            assertEquals(1 + c.length(), Unicode.longRunOfMarks("q" + c + ABOVE.repeat(31)), c);
        }
        assertEquals(1, Unicode.longRunOfMarks("q" + ABOVE.repeat(15) + "‌".repeat(1_000) + ABOVE.repeat(16)));
    }

    @Test
    void aDefaultIgnorableThatIsAMarkCounts() {
        for (String c : List.of("͏", "️", "󠄀")) {
            assertEquals(1, Unicode.longRunOfMarks("q" + ABOVE.repeat(30) + c), c);
            assertEquals(-1, Unicode.longRunOfMarks("q" + ABOVE.repeat(29) + c), c);
        }
    }

    @Test
    void anythingElseEndsARunALoneSurrogateAmongIt() {
        for (String c : List.of("q", "1", " ", "\u0000", "ᅡ", "�", "😀", "\uD835", "\uDC00")) {
            assertEquals(-1, Unicode.longRunOfMarks("q" + ABOVE.repeat(30) + c + ABOVE.repeat(30)), c);
            assertEquals(31 + c.length(), Unicode.longRunOfMarks("q" + ABOVE.repeat(30) + c + ABOVE.repeat(31)), c);
        }
    }

    @Test
    void theIndexIsOfTheFirstRunsFirstMarkInUtf16UnitsOfTheTextPassed() {
        assertEquals(6, Unicode.longRunOfMarks("𠀀".repeat(3) + ABOVE.repeat(31)));
        assertEquals(1, Unicode.longRunOfMarks("q" + ABOVE.repeat(31) + "q" + ABOVE.repeat(31)));
        String larger = "{ " + "q" + ABOVE.repeat(31) + " }";
        assertEquals(3, Unicode.longRunOfMarks(larger, 2, larger.length() - 2));
        assertEquals(-1, Unicode.longRunOfMarks(larger, 2, 33));
        assertEquals(3, Unicode.longRunOfMarks(larger, 3, 34));
    }

    /** Marks either side of a range would make a run of more than 30 with the marks inside it, were they read. */
    @Test
    void aRangeIsReadInPlaceAndNothingOutsideIt() {
        String larger = ABOVE.repeat(30) + "q" + BELOW.repeat(30) + ABOVE.repeat(30);
        Counted range = new Counted(larger, 31, 61);
        assertEquals(-1, Unicode.longRunOfMarks(range, 31, 61));
        assertEquals(30, range.reads);
        assertEquals(31, Unicode.longRunOfMarks(larger, 31, 91));
        assertEquals(-1, Unicode.longRunOfMarks(larger, 0, 30));
    }

    @Test
    void aRangeOutsideTheTextIsACallersError() {
        assertThrows(IndexOutOfBoundsException.class, () -> Unicode.longRunOfMarks("abc", 2, 4));
        assertThrows(IndexOutOfBoundsException.class, () -> Unicode.longRunOfMarks("abc", 2, 1));
        assertThrows(NullPointerException.class, () -> Unicode.longRunOfMarks(null));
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
