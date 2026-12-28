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

import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Judge;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The port's entry point into the suite, {@link HubVectorsTest#tests}, over a planted suite: that it judges each case
 * through the reader's own faults, holds the README's own sections and each of its tallies over the suite to their
 * figures, and refuses a suite of another version; and not only that each check, called alone, holds.
 */
class HubVectorsEntryTest {

    static final String README = """
            # A planted suite

            The cases are written to version 3 of the case format.

            <!-- common: begin -->
            <!-- common: end -->

            ## The options

            | Option | Value | Where a case does not set it |
            |---|---|---|
            | `min_length` | an integer: code points of the value | 0 |
            | `max_length` | the same | 256 |

            ## The writer's reasons

            No format of this library has a writer's reason.

            ## The writer's options

            No option of this library is a writer's.

            ## The capabilities

            | Capability | Cases | What |
            |---|---|---|
            | `count` | 1 | its length refusal carries no count |
            | `write_reasons` | 0 | its write's refusal carries no reason |
            | `joiners` | 1 | the two joiners in XID_Continue |
            | `octets` | 1 | a read of octets |

            ## The limits

            | Refusal | Reads | What it holds | Bound |
            |---|---|---|---|
            | `INPUT_LENGTH` | `identifier` | a text's code points | 8,192 |
            | `MARKS_IN_A_ROW` | `identifier` | a run of marks | 30 |

            | `max_length` of | Default | Ceiling |
            |---|---:|---:|
            | `identifier` | 256 | 2,048 |
            """;

    /**
     * A text read, whose identifier is not the text; a text refused for its syntax; a text refused for its length,
     * with its count, whose value is written again; a text with a joiner, which the hub's own capability marks; and
     * octets, which this port skips.
     */
    private static final String CASES = """
            {"family": "fam", "about": "A test.", "cases": [
            {"id": "fam.1", "format": "identifier", "input": "e\\u0301", "accepted": "%s"},
            {"id": "fam.2", "format": "identifier", "input": "a-b", "refused": {"reason": "NOT_IDENTIFIER_CHARACTER", \
            "index": 1}},
            {"id": "fam.3", "format": "identifier", "options": {"max_length": 2}, "input": "abc", \
            "refused": {"constraint": "max_length", "count": 3}},
            {"id": "fam.4", "format": "identifier", "input": "a\\u200Db", "refused": {"reason": \
            "JOINER_OUT_OF_CONTEXT", "index": 1}},
            {"id": "fam.5", "format": "identifier", "octets": "61", "accepted": "a"}
            ]}
            """;

    private static final Counts COUNTS = new Counts(4, Map.of("octets", 1));

    private static Path suite(Path dir, String accepted) throws IOException {
        return suite(dir, accepted, README);
    }

    static Path suite(Path dir, String accepted, String readme) throws IOException {
        Files.writeString(dir.resolve("README.md"), readme, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("fam.json"), CASES.formatted(accepted), StandardCharsets.UTF_8);
        return dir;
    }

    /** Runs every test the entry point makes, in order, and answers the first failure, or null. */
    static Throwable run(Path cases, int counted, int again, Map<String, Integer> asked, Judge judge)
            throws Throwable {
        List<DynamicTest> tests = new ArrayList<>(HubVectorsTest.tests(cases, COUNTS, counted, again, asked, judge));
        for (DynamicTest test : tests) {
            try {
                test.getExecutable().execute();
            } catch (AssertionFailedError e) {
                return e;
            }
        }
        return null;
    }

    private static boolean says(Throwable failed, String what) {
        return failed != null && failed.getMessage().contains(what);
    }

    @Test
    void thePlantedSuiteHoldsAndAWrongAnswerFailsIt(@TempDir Path dir) throws Throwable {
        assertNull(run(suite(dir, "\\u00E9"), 1, 1, null, HubVectorsTest::judge));
        Throwable wrong = run(suite(dir, "e"), 1, 1, null, HubVectorsTest::judge);
        assertTrue(says(wrong, "fam.1"), String.valueOf(wrong));
    }

    /** A README of another version is refused by the entry point before any case is judged. */
    @Test
    void aSuiteOfAnotherVersionIsRefused(@TempDir Path dir) throws Throwable {
        for (String other : List.of("version 2", "version 4")) {
            Throwable refused = run(suite(dir, "\\u00E9", README.replace("version 3 of", other + " of")), 1, 1, null,
                    HubVectorsTest::judge);
            assertTrue(says(refused, "this reader reads version 3"), String.valueOf(refused));
        }
    }

    /**
     * A README whose own sections part from the reader's fails the entry point: a writer's reason or option, a limit's
     * bound, the ceiling or the default of {@code max_length}, and the default of {@code min_length}.
     */
    @Test
    void theEntryPointHoldsTheReadmesOwnSections(@TempDir Path dir) throws Throwable {
        List<String[]> plants = List.of(
                new String[] {"No format of this library has a writer's reason.\n",
                        "| `LONE_SURROGATE` | `identifier` | a lone surrogate |\n"},
                new String[] {"No format of this library has a writer's reason.\n",
                        "No format of this library has a writer's reason.\n\n| `LONE_SURROGATE` | `identifier` | a |\n"},
                new String[] {"No option of this library is a writer's.\n", "| `max_length` | `identifier` |\n"},
                new String[] {"No option of this library is a writer's.\n",
                        "No option of this library is a writer's.\n\n| `max_length` | `identifier` |\n"},
                new String[] {"| a run of marks | 30 |", "| a run of marks | 31 |"},
                new String[] {"| `identifier` | 256 | 2,048 |", "| `identifier` | 256 | 4,096 |"},
                new String[] {"| the same | 256 |", "| the same | 255 |"},
                new String[] {"code points of the value | 0 |", "code points of the value | 1 |"});
        for (String[] plant : plants) {
            String from = plant[0];
            String to = plant[1];
            assertTrue(README.contains(from), from);
            Throwable failed;
            try {
                failed = run(suite(dir, "\\u00E9", README.replace(from, to)), 1, 1, null, HubVectorsTest::judge);
            } catch (Throwable e) {
                throw new AssertionError(e);
            }
            assertTrue(says(failed, "the README's"), from + " as " + to + ": " + failed);
        }
    }

    /** A judge that does not pass each case through the reader's own faults is seen by the tally of cases judged. */
    @Test
    void aJudgeThatBypassesTheReadersOwnFaultsFails(@TempDir Path dir) throws Throwable {
        Throwable bypassed = run(suite(dir, "\\u00E9"), 0, 0, null, c -> List.of());
        assertTrue(says(bypassed, "the cases judged through the reader's own faults"), String.valueOf(bypassed));
    }

    /**
     * The entry point holds the count of each entry point asked over the suite to the figure it is given: one more
     * of any, or one less, fails it, and so does a figure of its own where an entry point was never asked.
     */
    @Test
    void theEntryPointHoldsTheEntryPointsAskedToTheirFigures(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, "\\u00E9");
        assertNull(run(cases, 1, 1, null, HubVectorsTest::judge));
        Map<String, Integer> asked = Entries.counted();
        Set<String> every = new TreeSet<>(Entries.NAMES);
        every.addAll(Entries.FORMS);
        assertEquals(every, Entries.bases(asked.keySet()), "the planted suite asks every entry point");
        assertNull(run(cases, 1, 1, asked, HubVectorsTest::judge));
        for (String name : List.of("readIdentifier(CharSequence, int, int)[Recording]@told",
                "write(StringBuilder, String)@standard", "Normalization.apply(CharSequence, int, int)[String]@form")) {
            for (int by : new int[] {1, -1}) {
                Map<String, Integer> wrong = new TreeMap<>(asked);
                wrong.merge(name, by, Integer::sum);
                Throwable failed = run(cases, 1, 1, wrong, HubVectorsTest::judge);
                assertTrue(says(failed, "the count of each entry point"), name + " " + by + ": " + failed);
            }
        }
        Map<String, Integer> fewer = new TreeMap<>(asked);
        fewer.keySet().removeIf(name -> name.startsWith("isWritable(CharSequence, int, int)"));
        assertTrue(run(cases, 1, 1, fewer, HubVectorsTest::judge) != null, "an entry point never asked");
    }

    /** The entry point holds the counts compared and the values written again to the figures it is given. */
    @Test
    void theEntryPointHoldsItsTallies(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, "\\u00E9");
        Throwable counted = run(cases, 2, 1, null, HubVectorsTest::judge);
        assertTrue(says(counted, "whose count was compared"), String.valueOf(counted));
        Throwable again = run(cases, 1, 0, null, HubVectorsTest::judge);
        assertTrue(says(again, "the values written again"), String.valueOf(again));
    }

    /** The joiners the hub's own capability marks are counted against the README's row of them. */
    @Test
    void theEntryPointHoldsTheJoinersToTheReadme(@TempDir Path dir) throws Throwable {
        Throwable failed = run(suite(dir, "\\u00E9", README.replace("| `joiners` | 1 |", "| `joiners` | 2 |")), 1, 1,
                null, HubVectorsTest::judge);
        assertTrue(says(failed, "joiners marks 2 cases"), String.valueOf(failed));
    }
}
