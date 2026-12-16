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
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import io.ltr8.unicode.identifier.IdentifierProfile.Misplaced;
import io.ltr8.unicode.units.Utf16;

import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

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
 * <p><b>A text is judged in this order</b>, and is refused for the first that refuses it: its length against the 8,192
 * code points a parser reads, before anything else is asked of it; then a lone surrogate, at the first; then a run of
 * more than 30 marks; then the length of the value its form makes, against {@link #minLength()} and then
 * {@link #maxLength()}; then the value as {@code violation} judges it. A text with a lone surrogate is not well formed,
 * has no value, and is refused whatever the profile and its form would make of it: where
 * {@link Normalization#NFKC_CASEFOLD} removes a character from between two halves, they would become a pair that the
 * text does not hold. It is refused in the text as it is given, as
 * {@link Violation.Rule#NOT_START_CHARACTER NOT_START_CHARACTER} where it comes first and
 * {@link Violation.Rule#NOT_IDENTIFIER_CHARACTER NOT_IDENTIFIER_CHARACTER} after that. A well-formed text's value is in the
 * form, so nothing is refused as {@link Violation.Rule#NOT_NORMALIZED NOT_NORMALIZED}.
 *
 * <p><b>{@code minLength} and {@code maxLength} are the value's, in code points</b>, which every port of this library
 * counts alike: the identifier that is kept and compared, and not the text as it was written. A lone surrogate counts
 * one, and so does the half of a pair that a range cuts. The value may be longer or shorter than its text: up to 18 times
 * as many code points in {@link Normalization#NFKC}, {@link Normalization#NFKD} and
 * {@link Normalization#NFKC_CASEFOLD}, and none of a run of characters {@code NFKC_CASEFOLD} removes.
 *
 * <p><b>No parser puts more than 8,192 code points of a text in a form</b>, whatever its options: a form can take time that
 * grows with the square of a text's length. A longer text is refused as {@link Limit#INPUT_LENGTH}, a limit no option
 * moves, at the 8,193rd code point. It is put in no form, and read no further than that code point: the limit is judged
 * from the text's length in UTF-16 units wherever that settles it, and otherwise from at most 16,384 of them.
 *
 * <p><b>Nor does it put in a form a text with more than 30 marks in a row</b>, UAX #15's Stream-Safe figure, whatever
 * the form, {@link Normalization#NONE} included: the JDK sorts a run of marks in time that grows with the square of
 * the run. Such a text is refused as {@link Limit#MARKS_IN_A_ROW}, at the run's first mark. The run is counted in the
 * text as written: a mark counts one, and so do U+FF9E and U+FF9F, which NFKC makes marks; a default ignorable that is
 * no mark neither counts nor ends a run; anything else ends it.
 *
 * <p><b>The ways in agree on every text.</b> {@link #parse(CharSequence) parse} answers the value and throws an
 * {@link IdentifierSyntaxException} for a text that is no identifier of the profile, or an
 * {@link IdentifierConstraintException} for a length the parser declines, or an {@link IdentifierLimitException} for a
 * text too long to read. {@link #tryParse(CharSequence) tryParse}
 * answers the value or empty, and {@link #isValid(CharSequence) isValid} whether there is one.
 *
 * <p>The caller can decide what a parse builds and what a refusal answers:
 * {@link #parse(CharSequence, IdentifierValue, IdentifierRefusal)} takes the function that makes the value and the one that
 * answers a refusal, with no exception made, and {@link #reader} binds the two once. {@link #parse(CharSequence)} is that
 * form with the value as it is and {@link IdentifierRefusal#throwing()}.
 *
 * <p>Text is any {@link CharSequence}, whole or as a range {@code [from, to)} of a larger one. It must not change during
 * a call.
 */
public final class IdentifierParser {

    /** The greatest {@link #maxLength()} a parser can be made with, eight times the default. */
    private static final int GREATEST_MAX_LENGTH = 2_048;

    /** The most code points of a text a parser puts in a form, whatever its options: {@link Limit#INPUT_LENGTH}. */
    static final int TEXT_LIMIT = 8_192;

    private static final int DEFAULT_MAX_LENGTH = 256;

    private static final IdentifierValue<String> AS_IT_IS = (text, from, to, value) -> value;

    /** Answers a refusal with null, which no value is. */
    private static final IdentifierRefusal<String> NO_VALUE = new IdentifierRefusal<>() {

        @Override
        public String syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value,
                             int valueIndex) {
            return null;
        }

        @Override
        public String constraint(CharSequence text, int from, int to, Constraint constraint) {
            return null;
        }

        @Override
        public String limit(CharSequence text, int from, int to, Limit limit, int bound, int index) {
            return null;
        }
    };

    private final IdentifierProfile profile;
    private final int minLength;
    private final int maxLength;
    /** Whether the profile admits a lone surrogate, which only one that adds it does. */
    private final boolean surrogateAdded;

    private IdentifierParser(Builder builder) {
        this.profile = builder.profile;
        this.minLength = builder.minLength;
        this.maxLength = builder.maxLength;
        this.surrogateAdded = IntStream.rangeClosed(Character.MIN_SURROGATE, Character.MAX_SURROGATE)
                .anyMatch(profile::adds);
    }

    /** A builder of a parser of {@code profile}'s identifiers, of a value of any length to 256 code points. */
    public static Builder builder(IdentifierProfile profile) {
        return new Builder(Objects.requireNonNull(profile, "profile"));
    }

    /** The lengths a parser admits, each in code points. */
    public static final class Builder {

        private final IdentifierProfile profile;
        private int minLength = 0;
        private int maxLength = DEFAULT_MAX_LENGTH;

        private Builder(IdentifierProfile profile) {
            this.profile = profile;
        }

        /** The fewest code points the value may hold, 0 or more: 0, which is every length, unless it is set. */
        public Builder minLength(int minLength) {
            this.minLength = minLength;
            return this;
        }

        /** The most code points the value may hold, 1 to 2,048: 256 unless it is set. */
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
            if (maxLength < 1 || maxLength > GREATEST_MAX_LENGTH) {
                throw new IllegalArgumentException("maxLength " + maxLength + " is not 1 to " + GREATEST_MAX_LENGTH);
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

    /** The fewest code points the value may hold. */
    public int minLength() {
        return minLength;
    }

    /** The most code points the value may hold. */
    public int maxLength() {
        return maxLength;
    }

    /**
     * The identifier {@code text} is, in the profile's form: {@code text} itself where it is a {@code String} in the form
     * already.
     *
     * @throws IdentifierSyntaxException     if it is no identifier of the profile
     * @throws IdentifierConstraintException if the parser declines its value's length
     * @throws IdentifierLimitException      if it is longer than a parser reads
     */
    public String parse(CharSequence text) {
        return parse(text, 0, text.length());
    }

    /**
     * The identifier {@code text[from, to)} is, as {@link #parse(CharSequence)} reads the text the range holds: nothing
     * outside it is read.
     *
     * @throws IdentifierSyntaxException     if it is no identifier of the profile
     * @throws IdentifierConstraintException if the parser declines its value's length
     * @throws IdentifierLimitException      if it is longer than a parser reads
     * @throws IndexOutOfBoundsException     if {@code [from, to)} is not a range of {@code text}
     */
    public String parse(CharSequence text, int from, int to) {
        return read(text, from, to, AS_IT_IS, IdentifierRefusal.throwing());
    }

    /**
     * What {@code value} makes of the identifier {@code text} is, and otherwise what {@code refusal} answers:
     * {@link #parse(CharSequence)} with the caller deciding what is built, and wording its own diagnostics with no exception
     * made. Whatever either function returns or throws is the parse's.
     *
     * @throws NullPointerException if an argument is null
     */
    public <T> T parse(CharSequence text, IdentifierValue<T> value, IdentifierRefusal<T> refusal) {
        return parse(text, 0, Objects.requireNonNull(text, "text").length(), value, refusal);
    }

    /**
     * {@link #parse(CharSequence, IdentifierValue, IdentifierRefusal)} of the text that {@code text[from, to)} holds.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if an argument is null
     */
    public <T> T parse(CharSequence text, int from, int to, IdentifierValue<T> value, IdentifierRefusal<T> refusal) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(refusal, "refusal");
        return read(text, from, to, value, refusal);
    }

    /**
     * This parser with {@code value} and {@code refusal} bound to it, for a caller that reads many texts with the same two
     * functions.
     *
     * @throws NullPointerException if an argument is null
     */
    public <T> IdentifierReader<T> reader(IdentifierValue<T> value, IdentifierRefusal<T> refusal) {
        return new IdentifierReader<>(this, value, refusal);
    }

    /** The one read behind every way in but {@code isValid}, which makes no value. */
    <T> T read(CharSequence text, int from, int to, IdentifierValue<T> made, IdentifierRefusal<T> refusal) {
        Objects.checkFromToIndex(from, to, text.length());
        if (TextRange.isLongerThan(text, from, to, TEXT_LIMIT)) {
            return refusal.limit(text, from, to, Limit.INPUT_LENGTH, TEXT_LIMIT, pastTheLimit(text, from, to));
        }
        int run = MarksInARow.longRun(text, from, to);
        if (run >= 0) {
            int lone = Utf16.loneSurrogateIndex(text, from, to);
            return lone >= 0 ? loneSurrogate(text, from, to, lone, refusal)
                    : refusal.limit(text, from, to, Limit.MARKS_IN_A_ROW, MarksInARow.MOST, run);
        }
        String given = TextRange.string(text, from, to);
        String value = profile.normalization().apply(given);
        Constraint broken = broken(value);
        Misplaced found = broken == null ? profile.misplaced(value, 0, value.length()) : null;
        // A lone surrogate is refused before the value is judged, its length included, and is looked for only where there
        // can be one: the profile refuses it in a text that the form did not change.
        if (value == given && broken == null && found == null && !surrogateAdded) {
            return made.of(text, from, to, value);
        }
        return judged(text, from, to, given, value, broken, found, profile.normalization(), made, refusal);
    }

    /** The bound the value's length breaks, or null. */
    private Constraint broken(String value) {
        return TextRange.isShorterThan(value, 0, value.length(), minLength) ? Constraint.MIN_LENGTH
                : TextRange.isLongerThan(value, 0, value.length(), maxLength) ? Constraint.MAX_LENGTH : null;
    }

    /** Where the code point past the first {@link #TEXT_LIMIT} of {@code text[from, to)} starts. */
    private static int pastTheLimit(CharSequence text, int from, int to) {
        int i = from;
        for (int n = 0; n < TEXT_LIMIT; n++) {
            i += Character.charCount(TextRange.codePointAt(text, i, to));
        }
        return i;
    }

    /**
     * What {@code read} answers for a range that the form changed to {@code value}, or whose value {@code broken} or
     * {@code found} refuses. It is apart from the read of an ordinary name, which is faster without it.
     */
    private static <T> T judged(CharSequence text, int from, int to, String given, String value, Constraint broken,
                                Misplaced found, Normalization form, IdentifierValue<T> made, IdentifierRefusal<T> refusal) {
        int lone = Utf16.loneSurrogateIndex(text, from, to);
        if (lone >= 0) {
            return loneSurrogate(text, from, to, lone, refusal);
        }
        if (broken != null) {
            return refusal.constraint(text, from, to, broken);
        }
        if (found == null) {
            return made.of(text, from, to, value);
        }
        if (value.equals(given)) {
            return refusal.syntax(text, from, to, found.rule(), from + found.index(), Optional.empty(), -1);
        }
        int index = found.rule() == Violation.Rule.EMPTY ? from : WrittenIndex.of(text, from, to, form, value,
                found.index());
        return refusal.syntax(text, from, to, found.rule(), index, Optional.of(value), found.index());
    }

    private static <T> T loneSurrogate(CharSequence text, int from, int to, int lone, IdentifierRefusal<T> refusal) {
        return refusal.syntax(text, from, to, lone == from ? Violation.Rule.NOT_START_CHARACTER
                : Violation.Rule.NOT_IDENTIFIER_CHARACTER, lone, Optional.empty(), -1);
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
        return Optional.ofNullable(read(text, from, to, AS_IT_IS, NO_VALUE));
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
        if (TextRange.isLongerThan(text, from, to, TEXT_LIMIT) || MarksInARow.longRun(text, from, to) >= 0) {
            return false;
        }
        if (profile.normalization().isNormalized(text, from, to)) {
            return !TextRange.isShorterThan(text, from, to, minLength) && !TextRange.isLongerThan(text, from, to, maxLength)
                    && profile.misplaced(text, from, to) == null
                    && !(surrogateAdded && Utf16.loneSurrogateIndex(text, from, to) >= 0);
        }
        if (Utf16.loneSurrogateIndex(text, from, to) >= 0) {
            return false;
        }
        String value = profile.normalization().apply(TextRange.string(text, from, to));
        return broken(value) == null && profile.misplaced(value, 0, value.length()) == null;
    }

}
