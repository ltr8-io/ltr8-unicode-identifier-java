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
 * Thrown by a {@code parse} of {@link IdentifierParser}, and by {@link IdentifierRefusal#throwing()}, for a text past a
 * limit of this library's that no option moves: one too long to put in a form at all. Its caller stores the text
 * another way, or reads it with another reader; no option of the parser admits it. It says nothing of what the text
 * holds, which was not judged.
 */
public final class IdentifierLimitException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /**
     * The limit a text passed. A minor version may add a limit; a caller that matches every limit keeps a default arm.
     */
    public enum Limit {

        /**
         * The text holds more than 8,192 code points, the most a parser puts in a form, whatever its
         * {@link IdentifierParser#maxLength()}: a form can take time that grows with the square of a text's length. The
         * bound is 8,192, and the index is where the code point past it starts, the 8,193rd.
         */
        INPUT_LENGTH
    }

    private final Limit limit;
    private final int bound;
    private final int index;

    IdentifierLimitException(Limit limit, int bound, int index) {
        super("the text is longer than " + bound + " code points, the most a parser reads, from index " + index);
        this.limit = limit;
        this.bound = bound;
        this.index = index;
    }

    /** The limit the text passed. */
    public Limit limit() {
        return limit;
    }

    /** The figure the text passed, as {@link Limit} gives it: 8,192 code points for {@link Limit#INPUT_LENGTH}. */
    public int bound() {
        return bound;
    }

    /** Where the {@link Limit} was passed, in UTF-16 units, into the sequence passed and not into the range read. */
    public int index() {
        return index;
    }
}
