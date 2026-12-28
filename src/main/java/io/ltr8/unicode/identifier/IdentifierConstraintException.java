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
 * Thrown by a read or a write of {@link IdentifierFormat}, through the {@code length} of
 * {@link IdentifierFormat.ReadRefusal#throwing()} and {@link IdentifierFormat.WriteRefusal#throwing()}, for a text whose
 * value, the text in the profile's form, has a length the format declines. It says nothing of what the value holds,
 * which was not judged, and so is no {@link IdentifierSyntaxException}, nor one of these. {@link #constraint()} names
 * the option, {@link #bound()} the figure a length was held to, and {@link #count()} the value's length that was held
 * to it; the message states the option and the bound, and nothing of the text.
 */
public final class IdentifierConstraintException extends IdentifierParserException {

    /**
     * The option of the format that refused a text. A minor version may add a constraint; a caller that matches every
     * constraint keeps a default arm. Both are bounds on the value's length, and reach a caller's refusal through
     * {@link IdentifierFormat.ReadRefusal#length} and {@link IdentifierFormat.WriteRefusal#length} alone, which are
     * handed the bound broken; no refusal method takes a constraint of another kind, as there is none.
     */
    public enum Constraint {

        /** The value holds fewer code points than {@link IdentifierFormat#minLength()}. */
        MIN_LENGTH,

        /** The value holds more code points than {@link IdentifierFormat#maxLength()}. */
        MAX_LENGTH
    }

    private final Constraint constraint;
    private final long bound;
    private final long count;

    IdentifierConstraintException(Constraint constraint, long bound, long count) {
        super(switch (constraint) {
            case MIN_LENGTH -> "the text, in the profile's form, is shorter than the format's minLength, " + bound
                    + " code points";
            case MAX_LENGTH -> "the text, in the profile's form, is longer than the format's maxLength, " + bound
                    + " code points";
        });
        this.constraint = constraint;
        this.bound = bound;
        this.count = count;
    }

    /** The option that refused the text. */
    public Constraint constraint() {
        return constraint;
    }

    /**
     * The format's {@code minLength} or {@code maxLength} in code points, the one {@link #constraint()} names. It is the
     * option's figure and nothing of the text.
     */
    public long bound() {
        return bound;
    }

    /**
     * The value's length in code points, the count that {@link #bound()} was held to: the code points of the text in
     * the profile's form, of a read and of a write alike, which is what {@code minLength} and {@code maxLength} count,
     * and the {@code count} that {@link IdentifierFormat.ReadRefusal#length} and
     * {@link IdentifierFormat.WriteRefusal#length} are handed. It is -1 for a constraint that bounds no length, of
     * which this version has none. It is a figure, and nothing of the text.
     */
    public long count() {
        return count;
    }
}
