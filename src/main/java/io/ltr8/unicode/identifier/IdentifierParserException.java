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
 * A refusal of a text by a read or a write of {@link IdentifierFormat}, with the library's refusals: an
 * {@link IdentifierSyntaxException} where the text is no identifier of the profile, an
 * {@link IdentifierConstraintException} where the format declines its value's length, or an
 * {@link IdentifierLimitException} where it passes a limit no option moves, longer than any format reads or with more
 * marks in a row than any form is given. A read and a write of the same text throw the same one. A caller catches this
 * one type and switches over it, and the switch needs no {@code default}, as the permitted kinds are all there are:
 *
 * <pre>{@code
 * try {
 *     return names.readIdentifier(text);
 * } catch (IdentifierParserException e) {
 *     throw switch (e) {
 *         case IdentifierSyntaxException s -> new BadRequest("not a name: " + s.detail());
 *         case IdentifierConstraintException c -> new BadRequest("a name is at most " + c.bound() + " characters");
 *         case IdentifierLimitException l -> new BadRequest("far too long to read");
 *     };
 * }
 * }</pre>
 *
 * A caller may catch {@link IllegalArgumentException} instead, which this extends. A new kind of refusal, a new
 * permitted subtype, is a change a caller sees: it breaks a switch with no {@code default}.
 *
 * <p>Refusals are not meant to be serialized; no serialized form is kept between versions.
 */
public sealed abstract class IdentifierParserException extends IllegalArgumentException
        permits IdentifierSyntaxException, IdentifierConstraintException, IdentifierLimitException {

    IdentifierParserException(String message) {
        super(message);
    }
}
