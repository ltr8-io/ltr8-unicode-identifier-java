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

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What {@link Unicode#longRunOfMarks} allocates, held exactly, in the interpreter: nothing, whether it finds a run or
 * not, of a whole text or a range, of a {@code String} or another sequence. The {@code parseAllocation} task runs it.
 */
class MarksInARowAllocationTest {

    private static final String NAME = "café_total";
    private static final String MARKS = ("q" + "̖́".repeat(15)).repeat(8);
    private static final String RUN = MARKS + "q" + "̖́".repeat(16);
    private static final String LARGER = "{ " + RUN + " }";
    private static final StringBuilder BUFFER = new StringBuilder(LARGER);
    private static final int FROM = 2;
    private static final int TO = FROM + RUN.length();

    /** An index is no object, so it is kept in a field of its own: boxed past 127, it would be an allocation. */
    static volatile int found;

    @BeforeAll
    static void measurable() {
        assumeTrue(AllocationProbe.supported(), "needs HotSpot's per-thread allocation counter");
    }

    @Test
    void noRun() {
        AllocationProbe.none("longRunOfMarks(text), a name", () -> found = Unicode.longRunOfMarks(NAME));
        AllocationProbe.none("longRunOfMarks(text), runs of 30", () -> found = Unicode.longRunOfMarks(MARKS));
    }

    @Test
    void aRun() {
        AllocationProbe.none("longRunOfMarks(text), a run of 32", () -> found = Unicode.longRunOfMarks(RUN));
        AllocationProbe.none("longRunOfMarks(text, from, to)", () -> found = Unicode.longRunOfMarks(LARGER, FROM, TO));
        AllocationProbe.none("longRunOfMarks(StringBuilder, from, to)",
                () -> found = Unicode.longRunOfMarks(BUFFER, FROM, TO));
    }
}
