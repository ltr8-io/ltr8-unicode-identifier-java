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
 * Reads a text as an identifier of one profile, and writes one, under one set of options: from {@link #builder()}. A
 * read puts the text in the profile's {@link Normalization} form, judges what that makes as
 * {@link IdentifierProfile#violation} does, and answers it; {@code violation} judges a text as it stands and refuses
 * one that is not in the form. A format is immutable, as safe to share between threads as the refusals it is built
 * with, safe where it is given none, and keeps nothing of what it read.
 *
 * <pre>
 *   IdentifierFormat names = IdentifierFormat.builder().profile(Unicode.identifierProfile()
 *           .normalization(Normalization.NFKC_CASEFOLD).build()).build();
 *   names.readIdentifier("Total");   // "total", the identifier, which is the one to compare and keep
 *   names.readString("Total");       // "Total", the text as it was given, judged as the identifier is
 * </pre>
 *
 * <p><b>Each read is named for what it answers.</b> {@link #readIdentifier} answers the identifier, the text in the
 * profile's form: the value that is kept and compared. {@link #readString} answers the text as it was given, judged by
 * every option as {@code readIdentifier} judges it. {@link #readValue(CharSequence, IdentifierValue)} answers what the
 * caller's value function, given at the read, makes of the text and the identifier. A refused read throws what the
 * format's {@link ReadRefusal} answers. {@code tryRead} and its siblings answer empty in place of refusing, and
 * {@link #isValid} a boolean; neither calls the refusal, and neither makes an exception. Every read of a text agrees with
 * every other: one reads it exactly where another does, and refuses it for the same reason at the same index.
 *
 * <p><b>Two reads answer a {@code String}</b>, and both have the shape {@code (CharSequence)String}. A caller that binds
 * a field of type {@code String} to a read by its type binds {@code readIdentifier}, the value: the identifier is what
 * is kept and compared. {@code readString} is the text as given, which a caller asks for by name, and is the read that
 * {@link #write} round-trips: a write appends the text as given, which {@code readString} gives back unchanged.
 *
 * <p><b>A write appends a {@code String} as it is given</b>, where {@code readString} reads it, and so where
 * {@code readIdentifier} reads it to the same identifier as the text it gives back. It refuses, through the format's
 * {@link WriteRefusal}, where that read would refuse the text, for the same reason at the same index, and the sink is
 * then as it was. An identifier has no parts, so there is no other write: a caller's own type is written by the
 * {@code String} it holds. A write chooses no spelling, so a bound on a length, which elsewhere in the family can refuse
 * the one spelling a write chooses of a value read, never does here: {@code minLength} and {@code maxLength} count the
 * identifier, which a write of the text as given and a write of the identifier itself make alike, since the identifier
 * is in the form already. The one exception to the rule that a value read is written is the run of marks a form
 * lengthens, below.
 *
 * <p><b>A text is judged in this order</b>, and is refused for the first that refuses it: its length against the 8,192
 * code points a format reads, before anything else is asked of it; then a lone surrogate, at the first; then a run of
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
 * counts alike: the identifier that is kept and compared, and not the text as it was written, which {@code readString}
 * answers. A lone surrogate counts one, and so does the half of a pair that a range cuts. The value may be longer or
 * shorter than its text: up to 18 times as many code points in {@link Normalization#NFKC}, {@link Normalization#NFKD}
 * and {@link Normalization#NFKC_CASEFOLD}, and none of a run of characters {@code NFKC_CASEFOLD} removes.
 *
 * <p><b>No format puts more than 8,192 code points of a text in a form</b>, whatever its options: a form can take time
 * that grows with the square of a text's length. A longer text is refused as {@link Limit#INPUT_LENGTH}, a limit no
 * option moves, at the 8,193rd code point. It is put in no form, and read no further than that code point: the limit is
 * judged from the text's length in UTF-16 units wherever that settles it, and otherwise from at most 16,384 of them.
 *
 * <p><b>Nor does it put in a form a text with more than 30 marks in a row</b>, UAX #15's Stream-Safe figure, whatever
 * the form, {@link Normalization#NONE} included: the JDK sorts a run of marks in time that grows with the square of
 * the run. Such a text is refused as {@link Limit#MARKS_IN_A_ROW}, at the run's first mark. The run is counted in the
 * text as written: a mark counts one, and so do U+FF9E and U+FF9F, which NFKC makes marks; a default ignorable that is
 * no mark neither counts nor ends a run; anything else ends it. A form can make a run longer, so the identifier a read
 * answers can itself be a text that the format refuses: {@code a} and 30 of U+0344 read under every form, and under
 * NFC to an identifier of 59 marks in a row, which a write refuses, as it refuses the identifier of NFD, NFKC, NFKD and
 * NFKC_CASEFOLD; only under {@link Normalization#NONE} and {@link Normalization#ASCII_CASEFOLD} does it go both
 * ways.
 *
 * <p>Text is any {@link CharSequence}, whole or as a range {@code [from, to)} of a larger one. It must not change during
 * a call, and nothing retains it after the call returns.
 */
public final class IdentifierFormat {

    /**
     * The greatest {@link #maxLength()} a format can be made with, eight times the default: what {@link Builder#build()}
     * holds the option to and {@link #maxLengthCeiling()} answers.
     */
    private static final int GREATEST_MAX_LENGTH = 2_048;

    /** The most code points of a text a format puts in a form, whatever its options: {@link Limit#INPUT_LENGTH}. */
    static final int TEXT_LIMIT = 8_192;

    private static final int DEFAULT_MAX_LENGTH = 256;

    private static final IdentifierValue<String> IDENTIFIER = (text, from, to, value) -> value;

    /** Answers the text as it was given, which {@link #judged} hands back itself, as no value function is handed it. */
    private static final IdentifierValue<String> GIVEN = (text, from, to, value) -> {
        throw new AssertionError("the text as given is not made by a function");
    };

    /** What a quiet read answers for a refusal: no value function answers it. */
    private static final Object REFUSED = new Object();

    private static final int READ = 0;
    private static final int QUIET = 1;
    private static final int WRITE = 2;

    /**
     * The format of the profile of no option set, UAX #31's default identifier in NFC under the library's default
     * bounds, a value of any length to 256 code points, with the library's refusals.
     */
    public static final IdentifierFormat STANDARD = builder().build();

    private final IdentifierProfile profile;
    private final int minLength;
    private final int maxLength;
    /** Whether the profile admits a lone surrogate, which only one that adds it does. */
    private final boolean surrogateAdded;
    private final ReadRefusal readRefusal;
    private final WriteRefusal writeRefusal;

    private IdentifierFormat(Builder builder, IdentifierProfile profile, int minLength, int maxLength) {
        // The builder's figures are checked to be 0 to 2,048, and so are held as an int, which the scans take.
        this.profile = profile;
        this.minLength = minLength;
        this.maxLength = maxLength;
        this.surrogateAdded = IntStream.rangeClosed(Character.MIN_SURROGATE, Character.MAX_SURROGATE)
                .anyMatch(profile::adds);
        this.readRefusal = builder.readRefusal;
        this.writeRefusal = builder.writeRefusal;
    }

    /**
     * A builder of a format of UAX #31's default identifier in NFC, the profile {@link Unicode#identifierProfile()}
     * starts as, of a value of any length to 256 code points, with the library's refusals.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * The profile, the lengths a format admits, each in code points, and its refusals, each at its default until given;
     * one given twice is the second.
     */
    public static final class Builder {

        private IdentifierProfile profile;
        private long minLength = 0;
        private long maxLength = DEFAULT_MAX_LENGTH;
        private ReadRefusal readRefusal = ReadRefusal.throwing();
        private WriteRefusal writeRefusal = WriteRefusal.throwing();

        private Builder() {
        }

        /**
         * The profile whose identifiers the format reads, and whose form it puts a text in: UAX #31's default identifier
         * in NFC unless it is set.
         *
         * @throws NullPointerException if {@code profile} is null
         */
        public Builder profile(IdentifierProfile profile) {
            this.profile = Objects.requireNonNull(profile, "profile");
            return this;
        }

        /** The fewest code points the value may hold, 0 or more: 0, which is every length, unless it is set. */
        public Builder minLength(long minLength) {
            this.minLength = minLength;
            return this;
        }

        /**
         * The most code points the value may hold, 1 to 2,048, the most a format answers as
         * {@link IdentifierFormat#maxLengthCeiling()}: 256 unless it is set.
         */
        public Builder maxLength(long maxLength) {
            this.maxLength = maxLength;
            return this;
        }

        /**
         * What a read throws in place of a value it refuses: {@link ReadRefusal#throwing()} until given.
         *
         * @throws NullPointerException if {@code refusal} is null
         */
        public Builder readRefusal(ReadRefusal refusal) {
            readRefusal = Objects.requireNonNull(refusal, "refusal");
            return this;
        }

        /**
         * What a write throws in place of a text it refuses: {@link WriteRefusal#throwing()} until given.
         *
         * @throws NullPointerException if {@code refusal} is null
         */
        public Builder writeRefusal(WriteRefusal refusal) {
            writeRefusal = Objects.requireNonNull(refusal, "refusal");
            return this;
        }

        /**
         * The format of these options and refusals.
         *
         * @throws IllegalArgumentException if {@code minLength} is below 0, {@code maxLength} below 1 or above 2,048, or
         *                                  {@code minLength} above {@code maxLength}, set or by default
         */
        public IdentifierFormat build() {
            long min = minLength;
            long max = maxLength;
            if (min < 0) {
                throw new IllegalArgumentException("minLength " + min + " is below 0");
            }
            if (max < 1 || max > GREATEST_MAX_LENGTH) {
                throw new IllegalArgumentException("maxLength " + max + " is not 1 to " + GREATEST_MAX_LENGTH);
            }
            if (min > max) {
                throw new IllegalArgumentException("minLength " + min + " is above maxLength " + max);
            }
            return new IdentifierFormat(this, profile == null ? Unicode.identifierProfile().build() : profile, (int) min,
                    (int) max);
        }
    }

    /**
     * What a read of a format throws in place of a value, where it refuses a text: the format is built with one, by
     * {@link Builder#readRefusal}, and throws what it answers, so that the caller owns the refusal's type and its words.
     * Each method is given the sequence and the range the read was given, the format that refused, whose options a
     * refusal can read back, and why it refused, and answers the exception to throw, which must not be null. It is
     * called only where a read refuses, and never by a {@code tryRead} or by {@link #isValid(CharSequence)}. The
     * sequence must not be retained past the call.
     *
     * <p><b>A refusal is handed the very sequence the read was given</b>, the same reference and not a copy, with the
     * range read, so that a caller may know its call by it. Nothing is copied or spelled to hand it over.
     *
     * <p>There are three methods, one for each kind of refusal a read can reach. {@link #syntax} is reached by a text
     * that is no identifier of the profile, and is handed what the form made of the text where it changed it, since the
     * index into the text can be of a character the text does not hold, a space of U+FDFA in NFKC, and only the index
     * into that value shows the character refused; the read has made it already, so it costs nothing to hand.
     * {@link #length} is reached by a value shorter than {@code minLength} or longer than {@code maxLength}, and is
     * handed the value's length and the bound it broke, for a message that states both. {@link #limit} is reached by a
     * text past 8,192 code points or with more than 30 marks in a row, and is handed the limit's figure and where it was
     * passed, for a message that says to store the text another way.
     *
     * <p>Each method is required, and none has a default, since every format has a bound on a value's length and a
     * limit on what it reads, whatever its options. Every figure is a {@code long}, and every index an {@code int} into
     * {@code text} from its start, not from {@code from}.
     */
    public interface ReadRefusal {

        /**
         * The exception for {@code text[from, to)}, which is no identifier of the format's profile. {@link #detail}
         * words it.
         *
         * @param format     the format that refused the text
         * @param rule       the rule broken, one of the six {@link IdentifierSyntaxException#rule()} names
         * @param index      where the character refused starts in {@code text}, not in the range. Where the form
         *                   changed the range, it is the start of the character written whose form holds the one
         *                   refused, and of a run that the form composes or reorders as one, the run's first; an empty
         *                   value has none, and is refused at {@code from}
         * @param value      what the profile's form made of the range, where that is not the text the range holds;
         *                   otherwise {@code Optional.empty()}, and so wherever the range holds a lone surrogate, which
         *                   is refused before any form, even where the form would change the range
         * @param valueIndex the index of the character refused in {@code value}: 0 for an {@code EMPTY} of a range the
         *                   form emptied, whose {@code value} is {@code Optional.of("")}, and -1 where {@code value} is
         *                   {@code Optional.empty()}
         */
        RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat format, Violation.Rule rule,
                                int index, Optional<String> value, int valueIndex);

        /**
         * The exception for {@code text[from, to)}, whose value, the text in the profile's form, has a length the
         * format declines. Nothing else of the value was judged.
         *
         * @param format     the format that refused the text
         * @param constraint which bound the length breaks, {@code MIN_LENGTH} or {@code MAX_LENGTH}
         * @param count      the value's length, in code points
         * @param bound      the format's {@link IdentifierFormat#minLength()} or {@link IdentifierFormat#maxLength()},
         *                   the one {@code constraint} names, in code points
         */
        RuntimeException length(CharSequence text, int from, int to, IdentifierFormat format, Constraint constraint,
                                long count, long bound);

        /**
         * The exception for {@code text[from, to)}, which passes {@code limit}, a limit of this library's that no
         * option moves. The text was put in no form and judged by no profile.
         *
         * @param format the format that refused the text
         * @param bound  the figure passed, as {@link IdentifierLimitException#bound()} says it
         * @param index  where, as {@link IdentifierLimitException#index()} says it: into {@code text}, not into the
         *               range
         */
        RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat format, Limit limit, long bound,
                               int index);

        /**
         * The refusal a format reads with where it is given none: an {@link IdentifierSyntaxException}, an
         * {@link IdentifierConstraintException} or an {@link IdentifierLimitException}, holding nothing of the text.
         */
        static ReadRefusal throwing() {
            return ThrowingRefusals.INSTANCE;
        }

        /**
         * What is wrong with a text, which a read refused with this rule at this index into it, as
         * {@link IdentifierSyntaxException#detail()} and its message word it: a predicate on the text that holds no
         * character of it, {@code "has a character at index 0 that cannot start an identifier"}.
         */
        static String detail(Violation.Rule rule, int index) {
            if (rule == Violation.Rule.EMPTY) {
                return "is empty, or empty once normalized, and an identifier may not be";
            }
            return "has a character at index " + index + " that " + IdentifierProfile.predicate(rule);
        }
    }

    /**
     * What a write of a format throws in place of a text it refuses: the format is built with one, by
     * {@link Builder#writeRefusal}, and throws what it answers. A write refuses where the format's read would refuse
     * the text, for the same reason at the same index, and each method is given the format that refused it. Each
     * answers the exception to throw, which must not be null; it is called only where a write refuses, and the sink is
     * then as it was. No method has a default.
     *
     * <p>A write of an identifier is of text already, so {@link #syntax} and {@link #limit} are handed the caller's own
     * {@code String}, the same reference, whose every index is into it from its start, and nothing is spelled or copied
     * to hand it over: a refused write allocates what judging the text does, as a refused read of it does.
     * {@link #length} is handed no text, in every format of the family, since a message of a length the format declines
     * is worded by the length and the bound alone. A text a write is asked for is at most 8,192 code points where it
     * reaches {@code syntax} or {@code length}, since a longer one is refused as {@code limit} before anything else. The
     * three methods are the read's three kinds, for the same uses: a write refuses what a read refuses, for the same
     * reason at the same index, so that one caller's words serve both.
     */
    public interface WriteRefusal {

        /**
         * The exception for {@code text}, which is no identifier of the format's profile: as
         * {@link ReadRefusal#syntax}, of the whole of {@code text}.
         */
        RuntimeException syntax(CharSequence text, IdentifierFormat format, Violation.Rule rule, int index,
                                Optional<String> value, int valueIndex);

        /**
         * The exception for a text whose value has a length the format declines: as {@link ReadRefusal#length}, and
         * handed no text.
         *
         * @param format     the format that refused the text
         * @param constraint which bound the length breaks, {@code MIN_LENGTH} or {@code MAX_LENGTH}
         * @param count      the value's length, in code points
         * @param bound      the format's {@link IdentifierFormat#minLength()} or {@link IdentifierFormat#maxLength()},
         *                   the one {@code constraint} names, in code points
         */
        RuntimeException length(IdentifierFormat format, Constraint constraint, long count, long bound);

        /** The exception for {@code text}, which passes a limit no option moves: as {@link ReadRefusal#limit}. */
        RuntimeException limit(CharSequence text, IdentifierFormat format, Limit limit, long bound, int index);

        /**
         * The refusal a format writes with where it is given none: what {@link ReadRefusal#throwing()} throws for the
         * same text, holding nothing of it.
         */
        static WriteRefusal throwing() {
            return ThrowingRefusals.INSTANCE;
        }
    }

    /**
     * The profile the format reads: the one the builder was given, or UAX #31's default identifier in NFC,
     * {@link Unicode#identifierProfile()} as it starts, where it was given none.
     */
    public IdentifierProfile profile() {
        return profile;
    }

    /** The fewest code points the value may hold: what the builder was given, or 0, every length, where it was not. */
    public long minLength() {
        return minLength;
    }

    /** The most code points the value may hold: what the builder was given, or 256 where it was not. */
    public long maxLength() {
        return maxLength;
    }

    /**
     * The greatest {@code maxLength} the builder takes, 2,048 code points, eight times the default: a bound on the
     * option, judged as the option is, on the value after its form. It is not the limit
     * {@link Limit#INPUT_LENGTH INPUT_LENGTH} of 8,192 code points, which is of the text before its form, is refused as
     * an {@link IdentifierLimitException}, and moves with no option. A text whose value is past the ceiling is refused
     * for {@code MAX_LENGTH} like any other. A {@code MAX_LENGTH} refusal whose {@code bound()} is the format's
     * {@code maxLengthCeiling()} cannot be moved by raising the option.
     */
    public long maxLengthCeiling() {
        return GREATEST_MAX_LENGTH;
    }

    /** As {@link #readIdentifier(CharSequence, int, int)}, of the whole of {@code text}. */
    public String readIdentifier(CharSequence text) {
        return readIdentifier(text, 0, length(text));
    }

    /**
     * The identifier {@code text[from, to)} is, in the profile's form: {@code text} itself where it is a whole
     * {@code String} in the form already. Nothing outside the range is read.
     *
     * @throws RuntimeException          what the format's {@link ReadRefusal} answers, by default an
     *                                   {@link IdentifierSyntaxException} where it is no identifier of the profile, an
     *                                   {@link IdentifierConstraintException} where the format declines its value's
     *                                   length, or an {@link IdentifierLimitException} where it is longer than a format
     *                                   reads
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public String readIdentifier(CharSequence text, int from, int to) {
        return (String) judged(checked(text, from, to), from, to, IDENTIFIER, READ);
    }

    /** As {@link #readString(CharSequence, int, int)}, of the whole of {@code text}. */
    public String readString(CharSequence text) {
        return readString(text, 0, length(text));
    }

    /**
     * The text {@code text[from, to)} holds, as it was given and not in the profile's form, where
     * {@link #readIdentifier(CharSequence, int, int)} reads it: judged by every option, the lengths of its value among
     * them, and refused as that read refuses it. It is {@code text} itself where that is a whole {@code String}.
     *
     * @throws RuntimeException          what the format's {@link ReadRefusal} answers, where the text is refused
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public String readString(CharSequence text, int from, int to) {
        return (String) judged(checked(text, from, to), from, to, GIVEN, READ);
    }

    /** As {@link #readValue(CharSequence, int, int, IdentifierValue)}, of the whole of {@code text}. */
    public <T> T readValue(CharSequence text, IdentifierValue<T> value) {
        return readValue(text, 0, length(text), value);
    }

    /**
     * What {@code value} makes of {@code text[from, to)} and the identifier it is, where
     * {@link #readIdentifier(CharSequence, int, int)} reads it. Everything is judged before {@code value} is called, so
     * it is never called for a text refused; what it returns or throws is the read's. A value function may not answer
     * null: every read through it, {@code readValue} and {@code tryReadValue} alike, throws a
     * {@link NullPointerException} whose message is {@code the value function answered null}.
     *
     * @throws RuntimeException          what the format's {@link ReadRefusal} answers, where the text is refused
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} or {@code value} is null, or {@code value} answers null, with
     *                                   the message {@code "the value function answered null"}
     */
    @SuppressWarnings("unchecked")
    public <T> T readValue(CharSequence text, int from, int to, IdentifierValue<T> value) {
        Objects.requireNonNull(value, "value");
        return (T) judged(checked(text, from, to), from, to, value, READ);
    }

    /** As {@link #tryReadIdentifier(CharSequence, int, int)}, of the whole of {@code text}. */
    public Optional<String> tryReadIdentifier(CharSequence text) {
        return tryReadIdentifier(text, 0, length(text));
    }

    /**
     * The identifier {@link #readIdentifier(CharSequence, int, int)} would answer, or empty where it would refuse the
     * text. The refusal is not called.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public Optional<String> tryReadIdentifier(CharSequence text, int from, int to) {
        return optional(judged(checked(text, from, to), from, to, IDENTIFIER, QUIET));
    }

    /** As {@link #tryReadString(CharSequence, int, int)}, of the whole of {@code text}. */
    public Optional<String> tryReadString(CharSequence text) {
        return tryReadString(text, 0, length(text));
    }

    /**
     * The text {@link #readString(CharSequence, int, int)} would answer, or empty where it would refuse it. The refusal
     * is not called.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public Optional<String> tryReadString(CharSequence text, int from, int to) {
        return optional(judged(checked(text, from, to), from, to, GIVEN, QUIET));
    }

    /** As {@link #tryReadValue(CharSequence, int, int, IdentifierValue)}, of the whole of {@code text}. */
    public <T> Optional<T> tryReadValue(CharSequence text, IdentifierValue<T> value) {
        return tryReadValue(text, 0, length(text), value);
    }

    /**
     * What {@link #readValue(CharSequence, int, int, IdentifierValue)} would answer, or empty where it would refuse the
     * text. The refusal is not called. A value function may not answer null: every read through it, {@code readValue}
     * and {@code tryReadValue} alike, throws a {@link NullPointerException} whose message is {@code the value function
     * answered null}.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} or {@code value} is null, or {@code value} answers null, with
     *                                   the message {@code "the value function answered null"}
     */
    public <T> Optional<T> tryReadValue(CharSequence text, int from, int to, IdentifierValue<T> value) {
        Objects.requireNonNull(value, "value");
        return optional(judged(checked(text, from, to), from, to, value, QUIET));
    }

    /**
     * Whether a read of {@code text} would answer; no refusal is called, no value function, and no exception made. That
     * one does is not that the text is an identifier as it stands: a format of a profile in NFC reads {@code e} and
     * U+0301, which {@link IdentifierProfile#violation} refuses.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public boolean isValid(CharSequence text) {
        return isValid(text, 0, length(text));
    }

    /**
     * Whether a read of {@code text[from, to)} would answer. A range in the profile's form already is judged in place,
     * and copied only where {@link Normalization#isNormalized(CharSequence, int, int)} copies it.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public boolean isValid(CharSequence text, int from, int to) {
        checked(text, from, to);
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

    /**
     * Whether {@link #write} of {@code text} would append it: no refusal is called, no exception made, and nothing is
     * allocated where {@link #isValid(CharSequence)} allocates nothing. For this format it answers as {@code isValid}
     * does, since a write judges a text exactly as {@link #readString(CharSequence)} reads it. It is here so that every
     * format of the family has the check of its write under one name, which a caller over several formats asks of each.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public boolean isWritable(CharSequence text) {
        return isValid(text);
    }

    /**
     * Whether {@link #write} of the text {@code text[from, to)} holds would append it: as
     * {@link #isValid(CharSequence, int, int)} answers.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public boolean isWritable(CharSequence text, int from, int to) {
        return isValid(text, from, to);
    }

    /**
     * Appends {@code text} to {@code sink} as it is given, where {@link #readString(CharSequence)} reads it, so that a
     * read of what is appended gives back the same text, and the same identifier.
     *
     * @throws RuntimeException     what the format's {@link WriteRefusal} answers where the read would refuse the text,
     *                              with the reason and the index, the constraint, the length and its bound, or the
     *                              limit, its bound and its index, that the read gives, each index into {@code text}
     * @throws NullPointerException if an argument is null
     */
    public void write(StringBuilder sink, String text) {
        Objects.requireNonNull(sink, "sink");
        judged(Objects.requireNonNull(text, "text"), 0, text.length(), GIVEN, WRITE);
        sink.append(text);
    }

    private static int length(CharSequence text) {
        return Objects.requireNonNull(text, "text").length();
    }

    private static CharSequence checked(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, length(text));
        return text;
    }

    @SuppressWarnings("unchecked")
    private static <T> Optional<T> optional(Object answer) {
        return answer == REFUSED ? Optional.empty() : Optional.of((T) answer);
    }

    /** What a value function answered, which may not be null: no read answers null. */
    private static Object answered(Object answer) {
        return Objects.requireNonNull(answer, "the value function answered null");
    }

    /**
     * The one read behind every way in but {@code isValid}, which makes no value: a read throws what the read refusal
     * answers, a write what the write refusal answers, and a quiet read answers {@link #REFUSED}, so that it makes no
     * exception and finds no index.
     */
    private Object judged(CharSequence text, int from, int to, IdentifierValue<?> made, int mode) {
        if (TextRange.isLongerThan(text, from, to, TEXT_LIMIT)) {
            return mode == QUIET ? REFUSED
                    : limit(text, from, to, Limit.INPUT_LENGTH, TEXT_LIMIT, pastTheLimit(text, from, to), mode);
        }
        int run = MarksInARow.longRun(text, from, to);
        if (run >= 0) {
            if (mode == QUIET) {
                return REFUSED;
            }
            int lone = Utf16.loneSurrogateIndex(text, from, to);
            return lone >= 0 ? loneSurrogate(text, from, to, lone, mode)
                    : limit(text, from, to, Limit.MARKS_IN_A_ROW, MarksInARow.MOST, run, mode);
        }
        String given = TextRange.string(text, from, to);
        String value = profile.normalization().apply(given);
        Constraint broken = broken(value);
        Misplaced found = broken == null ? profile.misplaced(value, 0, value.length()) : null;
        // A lone surrogate is refused before the value is judged, its length included, and is looked for only where there
        // can be one: the profile refuses it in a text that the form did not change.
        if (value == given && broken == null && found == null && !surrogateAdded) {
            return made == GIVEN ? given : answered(made.of(text, from, to, value));
        }
        return judged(text, from, to, given, value, broken, found, made, mode);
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
     * What {@code judged} answers for a range that the form changed to {@code value}, or whose value {@code broken} or
     * {@code found} refuses. It is apart from the read of an ordinary name, which is faster without it.
     */
    private Object judged(CharSequence text, int from, int to, String given, String value, Constraint broken,
                          Misplaced found, IdentifierValue<?> made, int mode) {
        int lone = Utf16.loneSurrogateIndex(text, from, to);
        if (lone >= 0) {
            return loneSurrogate(text, from, to, lone, mode);
        }
        if (broken != null) {
            if (mode == QUIET) {
                return REFUSED;
            }
            long count = value.codePointCount(0, value.length());
            long bound = broken == Constraint.MIN_LENGTH ? minLength : maxLength;
            throw mode == READ ? readRefusal.length(text, from, to, this, broken, count, bound)
                    : writeRefusal.length(this, broken, count, bound);
        }
        if (found == null) {
            return made == GIVEN ? given : answered(made.of(text, from, to, value));
        }
        if (mode == QUIET) {
            return REFUSED;
        }
        if (value.equals(given)) {
            return syntax(text, from, to, found.rule(), from + found.index(), Optional.empty(), -1, mode);
        }
        int index = found.rule() == Violation.Rule.EMPTY ? from
                : WrittenIndex.of(text, from, to, profile.normalization(), value, found.index());
        return syntax(text, from, to, found.rule(), index, Optional.of(value), found.index(), mode);
    }

    private Object loneSurrogate(CharSequence text, int from, int to, int lone, int mode) {
        return mode == QUIET ? REFUSED : syntax(text, from, to, lone == from ? Violation.Rule.NOT_START_CHARACTER
                : Violation.Rule.NOT_IDENTIFIER_CHARACTER, lone, Optional.empty(), -1, mode);
    }

    private Object syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value,
                          int valueIndex, int mode) {
        throw mode == READ ? readRefusal.syntax(text, from, to, this, rule, index, value, valueIndex)
                : writeRefusal.syntax(text, this, rule, index, value, valueIndex);
    }

    private Object limit(CharSequence text, int from, int to, Limit limit, long bound, int index, int mode) {
        throw mode == READ ? readRefusal.limit(text, from, to, this, limit, bound, index)
                : writeRefusal.limit(text, this, limit, bound, index);
    }
}
