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
 * Thrown by a read or a write of {@link IdentifierFormat}, through {@link ReadRefusal#throwing()} and
 * {@link WriteRefusal#throwing()}, for a text whose value, the text in the profile's form, has a length the format
 * declines. It says nothing of what the value holds,
 * which was not judged, and so is no {@link IdentifierSyntaxException}, nor one of these. {@link #constraint()} names the
 * option, and {@link #bound()} the figure a length was held to; the message states the two, and nothing of the text.
 */
public final class IdentifierConstraintException extends IdentifierParserException {

    /**
     * The option of the format that refused a text. A minor version may add a constraint; a caller
     * that matches every constraint keeps a default arm.
     */
    public enum Constraint {

        /** The value holds fewer code points than {@link IdentifierFormat#minLength()}. */
        MIN_LENGTH,

        /** The value holds more code points than {@link IdentifierFormat#maxLength()}. */
        MAX_LENGTH
    }

    private final Constraint constraint;
    private final int bound;

    IdentifierConstraintException(Constraint constraint, int bound) {
        super(switch (constraint) {
            case MIN_LENGTH -> "the text, in the profile's form, is shorter than the format's minLength, " + bound
                    + " code points";
            case MAX_LENGTH -> "the text, in the profile's form, is longer than the format's maxLength, " + bound
                    + " code points";
        });
        this.constraint = constraint;
        this.bound = bound;
    }

    /** The option that refused the text. */
    public Constraint constraint() {
        return constraint;
    }

    /**
     * The format's {@code minLength} or {@code maxLength} in code points, the one {@link #constraint()} names; -1 for a
     * constraint that is not on a length, of which there is none yet. It is the option's figure and nothing of the text.
     */
    public int bound() {
        return bound;
    }
}
