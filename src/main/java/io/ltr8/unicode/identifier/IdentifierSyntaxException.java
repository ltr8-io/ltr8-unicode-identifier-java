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

import java.util.Optional;

/**
 * Thrown by a {@code parse} of {@link IdentifierParser}, and by {@link IdentifierRefusal#throwing()}, for a text that is
 * no identifier of the parser's profile. {@link #rule()}, {@link #index()} and {@link #value()} are the contract a
 * caller routes on, and are the same in every port of this library; the message is English for a person, and may change.
 *
 * <p>The character refused is at the index of the value, where there is a value, and of the text otherwise.
 */
public final class IdentifierSyntaxException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final Violation.Rule rule;
    private final int index;
    /** Null where the index is into the text, an {@code Optional} being no field of a serializable class. */
    private final String value;

    IdentifierSyntaxException(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value) {
        super(message(text, from, to, rule, index, value));
        this.rule = rule;
        this.index = index;
        this.value = value.orElse(null);
    }

    /**
     * The rule broken: {@link Violation.Rule#EMPTY EMPTY}, {@link Violation.Rule#NOT_NORMALIZED NOT_NORMALIZED},
     * {@link Violation.Rule#NOT_START_CHARACTER NOT_START_CHARACTER},
     * {@link Violation.Rule#JOINER_OUT_OF_CONTEXT JOINER_OUT_OF_CONTEXT},
     * {@link Violation.Rule#MEDIAL_AFTER_MEDIAL MEDIAL_AFTER_MEDIAL},
     * {@link Violation.Rule#NOT_IDENTIFIER_CHARACTER NOT_IDENTIFIER_CHARACTER} or
     * {@link Violation.Rule#MEDIAL_AT_END MEDIAL_AT_END}, and no other.
     */
    public Violation.Rule rule() {
        return rule;
    }

    /**
     * Where the character refused starts, in UTF-16 units: into {@link #value()} where there is one, from 0, and
     * otherwise into the sequence passed, which where a range of it was read is the larger text. An empty text is
     * refused at its start, and a value that is not in the form at 0, where a {@link Violation} has no index.
     */
    public int index() {
        return index;
    }

    /**
     * What the profile's form made of the text, where that is not the text itself: normalizing can move a character, and
     * refuse one that the text does not hold. Empty where the text was in the form.
     */
    public Optional<String> value() {
        return Optional.ofNullable(value);
    }

    private static String message(CharSequence text, int from, int to, Violation.Rule rule, int index,
                                  Optional<String> value) {
        String normalized = value.isPresent() ? "once normalized, " : "";
        if (rule == Violation.Rule.EMPTY) {
            return normalized + "an identifier may not be empty";
        }
        if (rule == Violation.Rule.NOT_NORMALIZED) {
            return normalized + "'" + value.orElseGet(() -> TextRange.string(text, from, to))
                    + "' is not in the form of its profile";
        }
        int codePoint = value.isPresent() ? TextRange.codePointAt(value.get(), index, value.get().length())
                : TextRange.codePointAt(text, index, to);
        return normalized + IdentifierProfile.message(value.orElseGet(() -> TextRange.string(text, from, to)), codePoint,
                index, IdentifierProfile.words(rule));
    }
}
