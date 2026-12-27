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
 * {@link IdentifierFormat.WriteRefusal#throwing()}, for a text that is no identifier of the format's profile.
 * {@link #rule()} and {@link #index()} are the contract a caller routes on, and are the same in every port of this
 * library; the message is English for a person, and may change. It holds nothing of the text, and is safe to log: a
 * caller that shows the text, or what the profile's form made of it, passes a refusal of its own, which is given
 * both.
 */
public final class IdentifierSyntaxException extends IdentifierParserException {

    private final Violation.Rule rule;
    private final int index;
    private final String detail;

    IdentifierSyntaxException(Violation.Rule rule, int index) {
        this(rule, index, IdentifierFormat.ReadRefusal.detail(rule, index));
    }

    private IdentifierSyntaxException(Violation.Rule rule, int index, String detail) {
        super("the text " + detail);
        this.rule = rule;
        this.index = index;
        this.detail = detail;
    }

    /**
     * The rule broken: {@link Violation.Rule#EMPTY EMPTY},
     * {@link Violation.Rule#NOT_START_CHARACTER NOT_START_CHARACTER},
     * {@link Violation.Rule#JOINER_OUT_OF_CONTEXT JOINER_OUT_OF_CONTEXT},
     * {@link Violation.Rule#MEDIAL_AFTER_MEDIAL MEDIAL_AFTER_MEDIAL},
     * {@link Violation.Rule#NOT_IDENTIFIER_CHARACTER NOT_IDENTIFIER_CHARACTER} or
     * {@link Violation.Rule#MEDIAL_AT_END MEDIAL_AT_END}, and no other. A minor version may add a
     * reason; a caller that matches every reason keeps a default arm.
     */
    public Violation.Rule rule() {
        return rule;
    }

    /**
     * Where the character refused starts, in UTF-16 units, in the sequence passed, which where a range of it was read is
     * the larger text: as {@link IdentifierFormat.ReadRefusal#syntax}'s {@code index}, where the form changed the
     * text. An empty text is refused at its start, where a {@link Violation} has no index.
     */
    public int index() {
        return index;
    }

    /**
     * What is wrong, for a person, as a predicate on the text that holds no character of it, so a caller can lead with
     * its own subject: {@code "has a character at index 0 that cannot start an identifier"}. Its words may change; it is
     * not the contract and not a format to parse.
     */
    public String detail() {
        return detail;
    }
}
