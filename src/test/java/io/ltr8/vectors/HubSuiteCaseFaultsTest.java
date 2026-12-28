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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The reader's faults of a case, judged by planted files: what it must find before any port is asked the case. */
class HubSuiteCaseFaultsTest {

    private static final Map<String, HubSuite.Format> FORMATS = Map.of("pointer",
            new HubSuite.Format(Set.of("max_length", "max"), Map.of("START", true), Set.of("max_length", "max"),
                    Set.of(), Set.of("LONE_SURROGATE"), Set.of(), false, true));

    private static List<String> faults(Path dir, String refused) throws IOException {
        return caseFaults(dir, "\"input\": \"abc\", \"refused\": " + refused);
    }

    /** The faults of a file of one duration case, of the keys after its id and format. */
    private static List<String> caseFaults(Path dir, String keys) throws IOException {
        Path file = dir.resolve("fam.json");
        Files.writeString(file, "{\"family\": \"fam\", \"about\": \"A test.\", \"cases\": [\n"
                + "{\"id\": \"fam.1\", \"format\": \"pointer\", " + keys + "}\n"
                + "]}\n", StandardCharsets.US_ASCII);
        return HubSuite.read(file, FORMATS, c -> List.of(), new HashMap<>()).faults();
    }

    /** A count beside a refusal for a length alone, and always there; a writer's reason never beside a text read. */
    @Test
    void aCountAndAWritersReasonAreHeldToTheirPlace(@TempDir Path dir) throws IOException {
        String bounded = "\"options\": {\"max_length\": 2}, \"input\": \"abc\", \"refused\": ";
        assertEquals(List.of(), caseFaults(dir, bounded + "{\"constraint\": \"max_length\", \"count\": 3}"));
        assertEquals(1, caseFaults(dir, bounded + "{\"constraint\": \"max_length\"}").size(), "a length with no count");
        String max = "\"options\": {\"max\": \"9\"}, \"input\": \"abc\", \"refused\": ";
        assertEquals(List.of(), caseFaults(dir, max + "{\"constraint\": \"max\"}"));
        assertEquals(1, caseFaults(dir, max + "{\"constraint\": \"max\", \"count\": 3}").size(),
                "a count beside a bound on the value");
        assertEquals(1, faults(dir, "{\"reason\": \"LONE_SURROGATE\"}").size(), "a writer's reason beside a text read");
    }

    /** An index counts the text's code points and its end is its length: an index past it is the case's fault. */
    @Test
    void anIndexPastTheEndOfItsTextIsAFaultOfTheCase(@TempDir Path dir) throws IOException {
        assertEquals(List.of(), faults(dir, "{\"reason\": \"START\", \"index\": 3}"));
        List<String> past = faults(dir, "{\"reason\": \"START\", \"index\": 4}");
        assertTrue(past.size() == 1 && past.get(0).contains("past the end of its text"), past.toString());
    }
}
