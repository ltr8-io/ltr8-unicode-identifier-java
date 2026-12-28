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
package io.ltr8.vectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

/**
 * The suite's entry point over a planted suite: that it calls each check of the whole suite, and not only that each
 * check, called alone, holds.
 */
class HubSuiteEntryTest {

    private static final Map<String, HubSuite.Format> FORMATS = Map.of("pointer",
            new HubSuite.Format(Set.of(), Map.of("START", true), Set.of()));

    private static Path suite(Path dir, int octets) throws IOException {
        Files.writeString(dir.resolve("README.md"), """
                # A planted suite

                The cases are written to version 3 of the case format.

                <!-- common: begin -->
                <!-- common: end -->

                ## The capabilities

                | Capability | Cases | What |
                |---|---|---|
                | `octets` | %d | its read takes no octets |
                | `write_reasons` | 0 | its write's refusal carries no reason |
                | `count` | 0 | its length refusal carries no count |
                """.formatted(octets), StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("fam.json"), "{\"family\": \"fam\", \"about\": \"A test.\", \"cases\": [\n"
                + "{\"id\": \"fam.1\", \"format\": \"pointer\", \"octets\": \"61ff\", \"refused\": {\"reason\":"
                + " \"START\", \"index\": 1}}\n]}\n", StandardCharsets.US_ASCII);
        return dir;
    }

    /** Runs every test the entry point makes, in order, and answers the last's failure, or null. */
    private static Throwable run(Path cases) throws Throwable {
        return run(cases, Set.of(), new HubSuite.Counts(1, Map.of()));
    }

    private static Throwable run(Path cases, Set<String> lacks, HubSuite.Counts counts) throws Throwable {
        List<DynamicTest> tests = HubSuite.tests(cases, "planted", FORMATS, c -> List.of(), lacks, counts,
                c -> List.of());
        for (DynamicTest test : tests.subList(0, tests.size() - 1)) {
            test.getExecutable().execute();
        }
        try {
            tests.get(tests.size() - 1).getExecutable().execute();
            return null;
        } catch (AssertionFailedError e) {
            return e;
        }
    }

    /**
     * The reader reads version 3 alone: a README stating another version, or none before the contract, is refused,
     * and the entry point refuses that suite before any case is judged.
     */
    @Test
    void aSuiteOfAnotherVersionIsRefused(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, 1);
        assertNull(HubSuite.version(cases));
        String readme = Files.readString(cases.resolve("README.md"), StandardCharsets.UTF_8);
        for (String other : List.of("version 2", "version 4", "version 30")) {
            Files.writeString(cases.resolve("README.md"), readme.replace("version 3 of", other + " of"),
                    StandardCharsets.UTF_8);
            assertEquals("fault of the suite: it is written to " + other + " of the case format; this reader reads"
                    + " version 3", HubSuite.version(cases));
            Throwable refused = run(cases);
            assertTrue(refused != null && refused.getMessage().contains("written to " + other), other);
        }
        Files.writeString(cases.resolve("README.md"), readme.replace("The cases are written to version 3 of the case"
                + " format.\n", "").replace("<!-- common: end -->", "The cases are written to version 3 of the case"
                + " format.\n<!-- common: end -->"), StandardCharsets.UTF_8);
        assertTrue(HubSuite.version(cases).contains("states no version"), "a version quoted in the contract alone");
        assertEquals(Set.of(3), HubSuite.READS);
    }

    @Test
    void theEntryPointHoldsTheReadmesCapabilitiesToTheMarks(@TempDir Path dir) throws Throwable {
        assertDoesNotThrow(() -> {
            Throwable none = run(suite(dir, 1));
            if (none != null) {
                throw none;
            }
        });
        Throwable wrong = run(suite(dir, 5));
        assertTrue(wrong != null && wrong.getMessage().contains("the README's capabilities say octets marks 5 cases"),
                String.valueOf(wrong));
        assertThrows(AssertionFailedError.class, () -> {
            throw run(suite(dir, 0));
        });
    }

    /** The entry point holds the cases run to the figure at the pin, and a declaration to a case it marks. */
    @Test
    void theEntryPointHoldsTheCountsAndTheDeclarations(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, 1);
        Throwable counted = run(cases, Set.of(), new HubSuite.Counts(2, Map.of()));
        assertTrue(counted != null && counted.getMessage().contains("the suite at the pin comes to"),
                String.valueOf(counted));
        Throwable declared = run(cases, Set.of("lone_surrogates"), new HubSuite.Counts(1, Map.of()));
        assertTrue(declared != null && declared.getMessage().contains("which marks no case of the suite"),
                String.valueOf(declared));
    }
}
