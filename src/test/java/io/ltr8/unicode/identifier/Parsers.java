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

/** The parsers a test reads with functions of its own, each of another parser's options. */
final class Parsers {

    private Parsers() {
    }

    /** A parser of {@code parser}'s profile and lengths that answers with {@code value} and {@code refusal}. */
    static <T> IdentifierParser<T> reading(IdentifierParser<?> parser, IdentifierValue<T> value,
                                           IdentifierRefusal<T> refusal) {
        return IdentifierParser.builder(parser.profile()).minLength(parser.minLength()).maxLength(parser.maxLength())
                .reading(value, refusal).build();
    }
}
