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
import io.ltr8.unicode.identifier.IdentifierProfile.Misplaced;

import java.util.Objects;
import java.util.Optional;

/**
 * Reads a text as an identifier of one profile: puts it in the profile's {@link Normalization} form, judges what that
 * makes as {@link IdentifierProfile#violation} does, and answers it. {@code violation} judges a text as it stands and
 * refuses one that is not in the form; a parser normalizes for the caller, who compares and keeps the value answered
 * and never the text. A parser is immutable, safe to share between threads, and keeps nothing of what it read.
 *
 * <pre>
 *   IdentifierParser names = IdentifierParser.builder(Unicode.identifierProfile()
 *           .normalization(Normalization.NFKC_CASEFOLD).build()).build();
 *   names.parse("Total");   // "total"
 * </pre>
 *
 * <p><b>A text is judged in this order</b>, and is refused for the first that refuses it: its length against
 * {@link #minLength()}, then against {@link #maxLength()}, before anything else is asked of it; then the value its form
 * makes. The form is applied once, and a value that is not in it is refused as
 * {@link Violation.Rule#NOT_NORMALIZED NOT_NORMALIZED}. Only a text that is not well formed makes one: a character that
 * {@link Normalization#NFKC_CASEFOLD} removes from between two lone surrogates leaves them a pair.
 *
 * <p><b>A length is the text's as it is given, in bytes of UTF-8</b>, which every port of this library counts alike. A
 * lone surrogate, which has no UTF-8, counts three, and so does the half of a pair that a range cuts. No parser reads
 * more than 2,048 bytes: normalizing a text can take time that grows with the square of its length. The value has no
 * limit of its own, and may be longer than its text: up to 11 times as many bytes, in {@link Normalization#NFKC},
 * {@link Normalization#NFKD} and {@link Normalization#NFKC_CASEFOLD}.
 *
 * <p><b>The four ways in agree on every text.</b> {@link #parse(CharSequence) parse} answers the value and throws an
 * {@link IdentifierSyntaxException} for a text that is no identifier of the profile, or an
 * {@link IdentifierConstraintException} for a length the parser declines. {@link #tryParse(CharSequence) tryParse}
 * answers the value or empty, and {@link #isValid(CharSequence) isValid} whether there is one.
 * {@link #parse(CharSequence, int, int, IdentifierRefusal)} answers a refusal by a function of the caller's, and no
 * exception is made.
 *
 * <p>Text is any {@link CharSequence}, whole or as a range {@code [from, to)} of a larger one. It must not change during
 * a call. A text that is refused for its length is not read past {@link #maxLength()}.
 */
public final class IdentifierParser {

    /** The greatest {@link #maxLength()} a parser can be made with. */
    private static final int MAX_LENGTH_LIMIT = 2_048;

    private static final int DEFAULT_MAX_LENGTH = 256;

    /** Answers a refusal with null, which no value is. */
    private static final IdentifierRefusal<String> NO_VALUE = new IdentifierRefusal<>() {

        @Override
        public String syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value) {
            return null;
        }

        @Override
        public String constraint(CharSequence text, int from, int to, Constraint constraint) {
            return null;
        }
    };

    private final IdentifierProfile profile;
    private final int minLength;
    private final int maxLength;

    private IdentifierParser(Builder builder) {
        this.profile = builder.profile;
        this.minLength = builder.minLength;
        this.maxLength = builder.maxLength;
    }

    /** A builder of a parser of {@code profile}'s identifiers, of a text of any length to 256 bytes of UTF-8. */
    public static Builder builder(IdentifierProfile profile) {
        return new Builder(Objects.requireNonNull(profile, "profile"));
    }

    /** The lengths a parser admits, each in bytes of UTF-8. */
    public static final class Builder {

        private final IdentifierProfile profile;
        private int minLength = 0;
        private int maxLength = DEFAULT_MAX_LENGTH;

        private Builder(IdentifierProfile profile) {
            this.profile = profile;
        }

        /** The fewest bytes of UTF-8 a text may be, 0 or more: 0, which is every length, unless it is set. */
        public Builder minLength(int minLength) {
            this.minLength = minLength;
            return this;
        }

        /** The most bytes of UTF-8 a text may be, 1 to 2,048: 256 unless it is set. */
        public Builder maxLength(int maxLength) {
            this.maxLength = maxLength;
            return this;
        }

        /**
         * The parser.
         *
         * @throws IllegalArgumentException if {@code minLength} is below 0, {@code maxLength} below 1 or above 2,048, or
         *                                  {@code minLength} above {@code maxLength}, set or by default
         */
        public IdentifierParser build() {
            if (minLength < 0) {
                throw new IllegalArgumentException("minLength " + minLength + " is below 0");
            }
            if (maxLength < 1 || maxLength > MAX_LENGTH_LIMIT) {
                throw new IllegalArgumentException("maxLength " + maxLength + " is not 1 to " + MAX_LENGTH_LIMIT);
            }
            if (minLength > maxLength) {
                throw new IllegalArgumentException("minLength " + minLength + " is above maxLength " + maxLength);
            }
            return new IdentifierParser(this);
        }
    }

    public IdentifierProfile profile() {
        return profile;
    }

    /** The fewest bytes of UTF-8 a text may be. */
    public int minLength() {
        return minLength;
    }

    /** The most bytes of UTF-8 a text may be. */
    public int maxLength() {
        return maxLength;
    }

    /**
     * The identifier {@code text} is, in the profile's form: {@code text} itself where it is a {@code String} in the form
     * already.
     *
     * @throws IdentifierSyntaxException     if it is no identifier of the profile
     * @throws IdentifierConstraintException if the parser declines its length
     */
    public String parse(CharSequence text) {
        return parse(text, 0, text.length());
    }

    /**
     * The identifier {@code text[from, to)} is, as {@link #parse(CharSequence)} reads the text the range holds: nothing
     * outside it is read.
     *
     * @throws IdentifierSyntaxException     if it is no identifier of the profile
     * @throws IdentifierConstraintException if the parser declines its length
     * @throws IndexOutOfBoundsException     if {@code [from, to)} is not a range of {@code text}
     */
    public String parse(CharSequence text, int from, int to) {
        return parse(text, from, to, IdentifierRefusal.throwing());
    }

    /**
     * The identifier {@code text[from, to)} is, and otherwise what {@code refusal} answers: for a caller that words its
     * own diagnostics, or that must not pay for an exception. {@link IdentifierRefusal#throwing()} is the refusal the
     * other two {@code parse} methods use.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public String parse(CharSequence text, int from, int to, IdentifierRefusal<String> refusal) {
        Objects.checkFromToIndex(from, to, text.length());
        Objects.requireNonNull(refusal, "refusal");
        Constraint broken = brokenLength(text, from, to);
        if (broken != null) {
            return refusal.constraint(text, from, to, broken);
        }
        String given = TextRange.string(text, from, to);
        String value = profile.normalization().apply(given);
        Misplaced found = misplaced(value, given);
        if (found == null) {
            return value;
        }
        return value.equals(given)
                ? refusal.syntax(text, from, to, found.rule(), from + found.index(), Optional.empty())
                : refusal.syntax(text, from, to, found.rule(), found.index(), Optional.of(value));
    }

    /** The identifier {@code text} is, as {@link #parse(CharSequence)} answers it, or empty where it is refused. */
    public Optional<String> tryParse(CharSequence text) {
        return tryParse(text, 0, text.length());
    }

    /**
     * The identifier {@code text[from, to)} is, or empty where it is refused.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public Optional<String> tryParse(CharSequence text, int from, int to) {
        return Optional.ofNullable(parse(text, from, to, NO_VALUE));
    }

    /**
     * Whether {@code text} reads. That one does is not that it is an identifier as it stands: a parser of a profile in
     * NFC reads {@code e} and U+0301, which {@link IdentifierProfile#violation} refuses.
     */
    public boolean isValid(CharSequence text) {
        return isValid(text, 0, text.length());
    }

    /**
     * Whether {@code text[from, to)} reads. A range in the profile's form already is judged in place, and copied only
     * where {@link Normalization#isNormalized(CharSequence, int, int)} copies it.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public boolean isValid(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        if (brokenLength(text, from, to) != null) {
            return false;
        }
        Normalization form = profile.normalization();
        if (form.isNormalized(text, from, to)) {
            return profile.misplaced(text, from, to) == null;
        }
        String given = TextRange.string(text, from, to);
        return misplaced(form.apply(given), given) == null;
    }

    /**
     * What {@code value} breaks, being {@code given} in the profile's form, or null. A value that is not in the form itself
     * is of a text with a lone surrogate: {@link Normalization#NFKC_CASEFOLD} removed a character between the two halves
     * of a pair, and the character they make has a form of its own.
     */
    private Misplaced misplaced(String value, String given) {
        if (value != given && !profile.normalization().isNormalized(value)) {
            return new Misplaced(Violation.Rule.NOT_NORMALIZED, 0, -1);
        }
        return profile.misplaced(value, 0, value.length());
    }

    /**
     * The length that refuses {@code text[from, to)}, or null. A UTF-16 unit is one byte of UTF-8 to three, a pair being
     * four of two, so most texts are told by their units alone, and no text is counted past {@code maxLength}.
     */
    private Constraint brokenLength(CharSequence text, int from, int to) {
        int units = to - from;
        if (units > maxLength) {
            return Constraint.MAX_LENGTH;
        }
        if (units >= minLength && 3 * units <= maxLength) {
            return null;
        }
        int bytes = 0;
        for (int i = from; i < to && bytes <= maxLength; ) {
            int cp = TextRange.codePointAt(text, i, to);
            bytes += cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4;
            i += Character.charCount(cp);
        }
        return bytes < minLength ? Constraint.MIN_LENGTH : bytes > maxLength ? Constraint.MAX_LENGTH : null;
    }
}
