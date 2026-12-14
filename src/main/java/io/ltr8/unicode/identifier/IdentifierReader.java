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

import java.util.Objects;

/**
 * An {@link IdentifierParser} with a value function and a refusal function bound to it once, from
 * {@link IdentifierParser#reader}: each read is the parser's
 * {@link IdentifierParser#parse(CharSequence, int, int, IdentifierValue, IdentifierRefusal)} with those two functions.
 * Immutable, and safe to share between threads where the two functions are.
 *
 * @param <T> the value a read returns
 */
public final class IdentifierReader<T> {

    private final IdentifierParser parser;
    private final IdentifierValue<T> value;
    private final IdentifierRefusal<T> refusal;

    IdentifierReader(IdentifierParser parser, IdentifierValue<T> value, IdentifierRefusal<T> refusal) {
        this.parser = parser;
        this.value = Objects.requireNonNull(value, "value");
        this.refusal = Objects.requireNonNull(refusal, "refusal");
    }

    /**
     * What the value function makes of the identifier {@code text} is, and otherwise what the refusal function answers.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public T read(CharSequence text) {
        return read(text, 0, Objects.requireNonNull(text, "text").length());
    }

    /**
     * {@link #read(CharSequence)} of the text that {@code text[from, to)} holds.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public T read(CharSequence text, int from, int to) {
        return parser.read(text, from, to, value, refusal);
    }

    public IdentifierParser parser() {
        return parser;
    }
}
