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

/**
 * Thrown by a read or a write of {@link IdentifierFormat}, through {@link IdentifierFormat.ReadRefusal#throwing()} and
 * {@link IdentifierFormat.WriteRefusal#throwing()}, for a text past a limit of this library's that no option moves: one
 * too long, or with too long a run of marks, to put in a form at all.
 * Its caller stores the text another way, or reads it with another reader; no option of the format admits it. It says
 * nothing else of what the text holds, which was put in no form and judged by no profile.
 */
public final class IdentifierLimitException extends IdentifierParserException {

    /**
     * The limit a text passed. A minor version may add a limit; a caller that matches every limit keeps a default arm.
     */
    public enum Limit {

        /**
         * The text holds more than 8,192 code points, the most a format puts in a form, whatever its
         * {@link IdentifierFormat#maxLength()}: a form can take time that grows with the square of a text's length. The
         * bound is 8,192, and the index is where the code point past it starts, the 8,193rd.
         */
        INPUT_LENGTH,

        /**
         * The text holds more than 30 marks in a row, as written, the most a format puts in a form, whatever the form:
         * the JDK sorts a run of marks in time that grows with the square of the run. The bound is 30, UAX #15's
         * Stream-Safe figure, and the index is where the run's first mark starts. {@link IdentifierFormat} says what
         * counts.
         */
        MARKS_IN_A_ROW
    }

    private final Limit limit;
    private final long bound;
    private final int index;

    IdentifierLimitException(Limit limit, long bound, int index) {
        super(switch (limit) {
            case INPUT_LENGTH -> "the text is longer than " + bound + " code points, the most a format reads, from index "
                    + index;
            case MARKS_IN_A_ROW -> "the text has more than " + bound
                    + " marks in a row, the most a format puts in a form, from index " + index;
        });
        this.limit = limit;
        this.bound = bound;
        this.index = index;
    }

    /** The limit the text passed. */
    public Limit limit() {
        return limit;
    }

    /**
     * The figure the text passed, as {@link Limit} gives it: 8,192 code points for {@link Limit#INPUT_LENGTH}, and 30
     * marks for {@link Limit#MARKS_IN_A_ROW}.
     */
    public long bound() {
        return bound;
    }

    /** Where the {@link Limit} was passed, in UTF-16 units, into the sequence passed and not into the range read. */
    public int index() {
        return index;
    }
}
