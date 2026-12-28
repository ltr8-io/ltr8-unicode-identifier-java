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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The reader's check of the README's table of capabilities against the cases it marks, judged by planted tables: a
 * count that differs either way, a row missing and a capability of an answer without a row each give a fault, and the
 * table that agrees none.
 */
class HubSuiteCapabilitiesTest {

    private static final String TABLE = """
            # The cases

            ## The capabilities

            | Capability | Cases | What |
            |---|---|---|
            | `LONE_SURROGATE` | 9 | a lone surrogate |
            | `write_reasons` | 112 | a write's reason |
            | `count` | 178 | a length's count |

            ## After
            """;

    private static Path readme(Path dir, String text) throws IOException {
        Files.writeString(dir.resolve("README.md"), text, StandardCharsets.UTF_8);
        return dir;
    }

    @Test
    void eachDifferenceOfTheTableAndTheMarksIsAFault(@TempDir Path dir) throws IOException {
        Path cases = readme(dir, TABLE);
        Map<String, Integer> marked = Map.of("LONE_SURROGATE", 9, "write_reasons", 112, "count", 178);
        assertEquals(java.util.List.of(), HubSuite.capabilities(cases, marked));
        assertFalse(HubSuite.capabilities(cases, Map.of("LONE_SURROGATE", 8, "write_reasons", 112, "count", 178))
                .isEmpty(), "a count the reader marks fewer of");
        assertFalse(HubSuite.capabilities(cases, Map.of("LONE_SURROGATE", 9, "write_reasons", 113, "count", 178))
                .isEmpty(), "a count the reader marks more of");
        assertFalse(HubSuite.capabilities(cases, Map.of("LONE_SURROGATE", 9, "write_reasons", 112, "count", 178,
                "ENCODING", 4)).isEmpty(), "a mark with no row");
        String dropped = TABLE.replace("| `LONE_SURROGATE` | 9 | a lone surrogate |\n", "");
        assertFalse(HubSuite.capabilities(readme(dir, dropped), marked).isEmpty(), "a row dropped");
        assertFalse(HubSuite.capabilities(readme(dir, TABLE.replace("| `count` | 178 | a length's count |\n", "")),
                Map.of("LONE_SURROGATE", 9, "write_reasons", 112)).isEmpty(), "an answer's capability with no row");
    }
}
