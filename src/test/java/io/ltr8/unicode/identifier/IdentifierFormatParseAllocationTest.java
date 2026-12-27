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

import io.ltr8.unicode.identifier.IdentifierConstraintException.Constraint;
import io.ltr8.unicode.identifier.IdentifierFormat.ReadRefusal;
import io.ltr8.unicode.identifier.IdentifierFormat.WriteRefusal;
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What a read and a write of a format allocate, held exactly, in the interpreter: nothing for a {@code String} in the
 * profile's form, whether the identifier, the text as given or a value function's answer is read, nor for its write
 * into a sink of room enough; the name itself for a range; and, for a refusal whose function answers an exception it
 * holds, nothing beyond what finding the refusal does, which a try read of it does too. The {@code parseAllocation}
 * task runs it, and {@code test} depends on that.
 */
class IdentifierFormatParseAllocationTest {

    /** Thrown for every refusal, and made once, with no stack trace, so that answering it allocates nothing. */
    private static final RuntimeException HELD = new RuntimeException(null, null, false, false) {
    };

    private static final ReadRefusal HOLDING = new ReadRefusal() {

        @Override
        public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Violation.Rule rule,
                                       int index, Optional<String> value, int valueIndex) {
            return HELD;
        }

        @Override
        public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                       long count, long bound) {
            return HELD;
        }

        @Override
        public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit, long bound,
                                      int index) {
            return HELD;
        }
    };

    private static final WriteRefusal WRITE_HOLDING = new WriteRefusal() {

        @Override
        public RuntimeException syntax(CharSequence text, IdentifierFormat by, Violation.Rule rule, int index,
                                       Optional<String> value, int valueIndex) {
            return HELD;
        }

        @Override
        public RuntimeException length(IdentifierFormat by, Constraint constraint, long count, long bound) {
            return HELD;
        }

        @Override
        public RuntimeException limit(CharSequence text, IdentifierFormat by, Limit limit, long bound, int index) {
            return HELD;
        }
    };

    private static final IdentifierFormat FORMAT = IdentifierFormat.STANDARD;
    private static final IdentifierFormat HOLDING_FORMAT = IdentifierFormat.builder().readRefusal(HOLDING)
            .writeRefusal(WRITE_HOLDING).build();
    private static final IdentifierValue<String> AS_IT_IS = (text, from, to, value) -> value;

    private static final String NAME = "caf\u00E9_total";
    private static final String LARGER = "{ " + NAME + ": 1 }";
    private static final StringBuilder BUFFER = new StringBuilder(LARGER);
    private static final int FROM = 2;
    private static final int TO = FROM + NAME.length();
    private static final String REFUSED = "caf\u00E9 total";
    private static final IdentifierFormat AS_WRITTEN = IdentifierFormat.builder().profile(Unicode.identifierProfile()
            .normalization(Normalization.NONE).build()).maxLength(2_048).build();
    private static final String RUNS_OF_THIRTY = ("q" + "\u0316\u0301".repeat(15)).repeat(8);
    private static final String A_RUN_OF_THIRTY_ONE = "q" + "\u0316\u0301".repeat(15) + "\u0316";
    private static final StringBuilder SINK = new StringBuilder(1_024);

    @BeforeAll
    static void measurable() {
        assumeTrue(AllocationProbe.supported(), "needs HotSpot's per-thread allocation counter");
    }

    private static Runnable refused(Runnable read) {
        return () -> {
            try {
                read.run();
            } catch (RuntimeException e) {
                AllocationProbe.sink = e;
            }
        };
    }

    @Test
    void aTextInTheForm() {
        AllocationProbe.none("readIdentifier(text)", () -> AllocationProbe.sink = FORMAT.readIdentifier(NAME));
        AllocationProbe.none("readString(text)", () -> AllocationProbe.sink = FORMAT.readString(NAME));
        AllocationProbe.none("readValue(text, value)", () -> AllocationProbe.sink = FORMAT.readValue(NAME, AS_IT_IS));
        AllocationProbe.none("readIdentifier(text), a held refusal",
                () -> AllocationProbe.sink = HOLDING_FORMAT.readIdentifier(NAME));
        AllocationProbe.none("isValid(text)", () -> AllocationProbe.sink = FORMAT.isValid(NAME));
        AllocationProbe.none("isWritable(text)", () -> AllocationProbe.sink = FORMAT.isWritable(NAME));
        AllocationProbe.noneBeyond("tryReadIdentifier(text)", () -> AllocationProbe.sink = FORMAT.tryReadIdentifier(NAME),
                () -> AllocationProbe.sink = Optional.of(NAME));
        AllocationProbe.noneBeyond("tryReadString(text)", () -> AllocationProbe.sink = FORMAT.tryReadString(NAME),
                () -> AllocationProbe.sink = Optional.of(NAME));
        AllocationProbe.none("write(sink, text)", () -> {
            SINK.setLength(0);
            FORMAT.write(SINK, NAME);
        });
    }

    @Test
    void aRange() {
        Runnable name = () -> AllocationProbe.sink = LARGER.substring(FROM, TO);
        AllocationProbe.noneBeyond("readIdentifier(text, from, to)",
                () -> AllocationProbe.sink = FORMAT.readIdentifier(LARGER, FROM, TO), name);
        AllocationProbe.noneBeyond("readString(text, from, to)",
                () -> AllocationProbe.sink = FORMAT.readString(LARGER, FROM, TO), name);
        AllocationProbe.noneBeyond("readValue(text, from, to, value)",
                () -> AllocationProbe.sink = FORMAT.readValue(LARGER, FROM, TO, AS_IT_IS), name);
        AllocationProbe.none("isValid(text, from, to)", () -> AllocationProbe.sink = FORMAT.isValid(LARGER, FROM, TO));
        AllocationProbe.none("isWritable(text, from, to)",
                () -> AllocationProbe.sink = FORMAT.isWritable(LARGER, FROM, TO));
        Runnable read = () -> AllocationProbe.sink = FORMAT.readIdentifier(BUFFER, FROM, TO);
        AllocationProbe.noneBeyond("readValue(StringBuilder, from, to, value)",
                () -> AllocationProbe.sink = FORMAT.readValue(BUFFER, FROM, TO, AS_IT_IS), read);
    }

    /** Counting marks in a row allocates nothing, where the text passes and where a run is refused. */
    @Test
    void marksInARow() {
        AllocationProbe.none("readIdentifier(text), runs of 30",
                () -> AllocationProbe.sink = AS_WRITTEN.readIdentifier(RUNS_OF_THIRTY));
        AllocationProbe.none("isValid(text), runs of 30", () -> AllocationProbe.sink = AS_WRITTEN.isValid(RUNS_OF_THIRTY));
        AllocationProbe.none("readIdentifier(text), a held refusal, a run of 31",
                refused(() -> AllocationProbe.sink = HOLDING_FORMAT.readIdentifier(A_RUN_OF_THIRTY_ONE)));
        AllocationProbe.none("tryReadIdentifier(text), a run of 31",
                () -> AllocationProbe.sink = FORMAT.tryReadIdentifier(A_RUN_OF_THIRTY_ONE));
        AllocationProbe.none("isValid(text), a run of 31", () -> AllocationProbe.sink = FORMAT.isValid(A_RUN_OF_THIRTY_ONE));
    }

    /**
     * A refusal may allocate, its index and its rule being found apart, and a function that answers an exception it
     * holds adds nothing to what a try read of the same text allocates.
     */
    @Test
    void aRefusal() {
        Runnable tried = () -> AllocationProbe.sink = FORMAT.tryReadIdentifier(REFUSED);
        AllocationProbe.noneBeyond("readIdentifier(text) refused, a held refusal",
                refused(() -> AllocationProbe.sink = HOLDING_FORMAT.readIdentifier(REFUSED)), tried);
        AllocationProbe.noneBeyond("readString(text) refused, a held refusal",
                refused(() -> AllocationProbe.sink = HOLDING_FORMAT.readString(REFUSED)), tried);
        AllocationProbe.noneBeyond("tryReadValue(text, value) refused",
                () -> AllocationProbe.sink = FORMAT.tryReadValue(REFUSED, AS_IT_IS), tried);
        // A refused write is handed the caller's own text, and spells and copies nothing more than the read does.
        AllocationProbe.noneBeyond("write(sink, text) refused, a held refusal",
                refused(() -> HOLDING_FORMAT.write(SINK, REFUSED)), tried);
        AllocationProbe.noneBeyond("isWritable(text) refused", () -> AllocationProbe.sink = FORMAT.isWritable(REFUSED),
                () -> AllocationProbe.sink = FORMAT.isValid(REFUSED));
    }
}
