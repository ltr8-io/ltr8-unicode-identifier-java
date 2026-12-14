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

import java.util.Optional;

/**
 * What a parse of {@link IdentifierParser} answers in place of a value, where it refuses a text: a function of the
 * caller's, so that a caller with diagnostics of its own words them with no exception made or caught. A refusal of the
 * syntax alone is a lambda. Each method is given the sequence and the range the read was given, answers the read's
 * result, and may throw an exception of its own.
 *
 * <p>A lambda still throws an {@link IdentifierConstraintException} for a refused length, so that none is passed over
 * unseen. A caller that must not be thrown at overrides {@link #constraint}.
 *
 * @param <T> the value the read returns
 */
@FunctionalInterface
public interface IdentifierRefusal<T> {

    /**
     * Answers {@code text[from, to)}, which is no identifier of the parser's profile. {@link #detail} words it.
     *
     * @param rule  the rule broken, one of the six {@link IdentifierSyntaxException#rule()} names
     * @param index the index of the character refused: into {@code value} where there is one, from 0, and otherwise into
     *              {@code text}, not into the range
     * @param value what the profile's form made of the range, where that is not the text the range holds
     * @return the read's result
     */
    T syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value);

    /**
     * Answers {@code text[from, to)}, whose length the parser declines.
     *
     * @return the read's result
     * @throws IdentifierConstraintException unless overridden
     */
    default T constraint(CharSequence text, int from, int to, Constraint constraint) {
        throw new IdentifierConstraintException(constraint);
    }

    /**
     * The refusal that throws, as {@link IdentifierParser#parse(CharSequence)} does: an {@link IdentifierSyntaxException}
     * or an {@link IdentifierConstraintException}. It returns nothing, so it serves a read of any type.
     */
    static <T> IdentifierRefusal<T> throwing() {
        return (text, from, to, rule, index, value) -> {
            throw new IdentifierSyntaxException(text, from, to, rule, index, value);
        };
    }

    /**
     * What is wrong with {@code text[from, to)}, which a parse refused with these arguments, as
     * {@link IdentifierSyntaxException#detail()} words it: a predicate on the text that quotes neither it nor {@code value},
     * {@code "has U+0032 at index 0, which cannot start an identifier"}.
     */
    static String detail(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value) {
        if (rule == Violation.Rule.EMPTY) {
            return value.isPresent() ? "is empty once normalized, and an identifier may not be"
                    : "is empty, and an identifier may not be";
        }
        int codePoint = value.isPresent() ? TextRange.codePointAt(value.get(), index, value.get().length())
                : TextRange.codePointAt(text, index, to);
        return "has U+%04X at index %d".formatted(codePoint, index) + (value.isPresent() ? " of its normalized form" : "")
                + ", which" + IdentifierProfile.words(rule);
    }
}
