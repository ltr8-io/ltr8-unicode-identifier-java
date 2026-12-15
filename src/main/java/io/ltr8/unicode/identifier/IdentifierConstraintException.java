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
 * Thrown by a {@code parse} of {@link IdentifierParser}, and by {@link IdentifierRefusal#throwing()}, for a text whose
 * length the parser declines. It says nothing of what the text holds, which was not judged, and so is no
 * {@link IdentifierSyntaxException}, nor one of these.
 */
public final class IdentifierConstraintException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /**
     * The option of the parser that refused a text. A minor version may add a constraint; a caller
     * that matches every constraint keeps a default arm.
     */
    public enum Constraint {

        /** The text is fewer bytes of UTF-8 than {@link IdentifierParser#minLength()}. */
        MIN_LENGTH,

        /** The text is more bytes of UTF-8 than {@link IdentifierParser#maxLength()}. */
        MAX_LENGTH
    }

    private final Constraint constraint;

    IdentifierConstraintException(Constraint constraint) {
        super(switch (constraint) {
            case MIN_LENGTH -> "the text is shorter than the parser's minLength, which is in bytes of UTF-8";
            case MAX_LENGTH -> "the text is longer than the parser's maxLength, which is in bytes of UTF-8";
        });
        this.constraint = constraint;
    }

    /** The option that refused the text. */
    public Constraint constraint() {
        return constraint;
    }
}
