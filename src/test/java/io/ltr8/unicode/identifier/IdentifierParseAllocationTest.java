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

import java.util.Optional;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What a parse allocates, held exactly, in the interpreter: nothing for a {@code String} in the profile's form, the name
 * itself for a range, and nothing more where the caller's functions capture nothing and build nothing, given to the parse
 * or bound to a reader. The {@code parseAllocation} task runs it, and {@code test} depends on that.
 */
class IdentifierParseAllocationTest {

    private static final IdentifierParser PARSER = IdentifierParser.builder(Unicode.identifierProfile().build()).build();
    private static final IdentifierValue<String> AS_IT_IS = (text, from, to, value) -> value;
    private static final IdentifierRefusal<String> NULL = IdentifierRefusal.of(
            (text, from, to, rule, index, value, valueIndex) -> null, (text, from, to, constraint) -> null,
            (text, from, to, limit, bound, index) -> null);
    private static final IdentifierReader<String> READER = PARSER.reader(AS_IT_IS, NULL);
    private static final IdentifierReader<String> THROWING = PARSER.reader(AS_IT_IS, IdentifierRefusal.throwing());

    private static final String NAME = "caf\u00E9_total";
    private static final String LARGER = "{ " + NAME + ": 1 }";
    private static final StringBuilder BUFFER = new StringBuilder(LARGER);
    private static final int FROM = 2;
    private static final int TO = FROM + NAME.length();
    private static final String REFUSED = "caf\u00E9 total";

    @BeforeAll
    static void measurable() {
        assumeTrue(AllocationProbe.supported(), "needs HotSpot's per-thread allocation counter");
    }

    @Test
    void aTextInTheForm() {
        AllocationProbe.none("parse(text)", () -> AllocationProbe.sink = PARSER.parse(NAME));
        AllocationProbe.none("parse(text, value, refusal)", () -> AllocationProbe.sink = PARSER.parse(NAME, AS_IT_IS, NULL));
        AllocationProbe.none("reader.read(text)", () -> AllocationProbe.sink = READER.read(NAME));
        AllocationProbe.none("reader.read(text), a throwing refusal", () -> AllocationProbe.sink = THROWING.read(NAME));
        AllocationProbe.none("isValid(text)", () -> AllocationProbe.sink = PARSER.isValid(NAME));
        AllocationProbe.noneBeyond("tryParse(text)", () -> AllocationProbe.sink = PARSER.tryParse(NAME),
                () -> AllocationProbe.sink = Optional.of(NAME));
    }

    @Test
    void aRange() {
        Runnable name = () -> AllocationProbe.sink = LARGER.substring(FROM, TO);
        AllocationProbe.noneBeyond("parse(text, from, to)",
                () -> AllocationProbe.sink = PARSER.parse(LARGER, FROM, TO), name);
        AllocationProbe.noneBeyond("parse(text, from, to, value, refusal)",
                () -> AllocationProbe.sink = PARSER.parse(LARGER, FROM, TO, AS_IT_IS, NULL), name);
        AllocationProbe.noneBeyond("reader.read(text, from, to)",
                () -> AllocationProbe.sink = READER.read(LARGER, FROM, TO), name);
        AllocationProbe.none("isValid(text, from, to)", () -> AllocationProbe.sink = PARSER.isValid(LARGER, FROM, TO));
        Runnable parsed = () -> AllocationProbe.sink = PARSER.parse(BUFFER, FROM, TO);
        AllocationProbe.noneBeyond("reader.read(StringBuilder, from, to)",
                () -> AllocationProbe.sink = READER.read(BUFFER, FROM, TO), parsed);
    }

    /** A refusal may allocate, its index and its rule being found apart, and a function that answers it adds nothing. */
    @Test
    void aRefusal() {
        Runnable tried = () -> AllocationProbe.sink = PARSER.tryParse(REFUSED);
        AllocationProbe.noneBeyond("parse(text, value, refusal) refused",
                () -> AllocationProbe.sink = PARSER.parse(REFUSED, AS_IT_IS, NULL), tried);
        AllocationProbe.noneBeyond("reader.read(text) refused", () -> AllocationProbe.sink = READER.read(REFUSED), tried);
    }
}
