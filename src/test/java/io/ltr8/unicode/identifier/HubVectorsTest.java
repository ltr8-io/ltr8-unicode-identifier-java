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
import io.ltr8.unicode.identifier.IdentifierFormat.ReadRefusal;
import io.ltr8.unicode.identifier.IdentifierFormat.WriteRefusal;
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import io.ltr8.unicode.identifier.IdentifierProfile.Base;
import io.ltr8.unicode.identifier.Violation.Rule;
import io.ltr8.vectors.HubSuite;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Format;
import io.ltr8.vectors.HubSuite.Refusal;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The hub's stated cases ({@code ltr8-unicode-identifier/conformance/cases/}), every case judged through each way in to
 * an {@link IdentifierFormat} of its options: {@code readIdentifier}; {@code readString}, which answers the text as given
 * where a case reads; {@code readValue} with the caller's refusal; the try reads and {@code isValid}, each of a whole
 * text and of a range of a larger one, of a {@code String} and of a {@code StringBuilder}; and the write of the text,
 * which appends it where a case reads and refuses it as the read does.
 *
 * <p>The answers hold on a JDK of every Unicode version carried. The cases the hub marks {@code joiners} are asked on
 * each, 15.0 included, where this library has the two joiners in {@code XID_Continue} as from 15.1.
 */
class HubVectorsTest {

    private static final String HUB = "ltr8-unicode-identifier";

    private static final Set<String> LENGTHS = Set.of("min_length", "max_length");

    private static final Map<String, Format> FORMATS = Map.of("identifier", new Format(
            Set.of("start_base", "continue_base", "start_add", "continue_add", "medial", "exclude", "normalization",
                    "min_length", "max_length"),
            Stream.concat(Stream.of(Rule.EMPTY, Rule.NOT_START_CHARACTER, Rule.JOINER_OUT_OF_CONTEXT,
                    Rule.MEDIAL_AFTER_MEDIAL, Rule.NOT_IDENTIFIER_CHARACTER, Rule.MEDIAL_AT_END).map(Rule::name),
                    Stream.of(Limit.values()).map(Limit::name)).collect(Collectors.toMap(name -> name, name -> true)),
            LENGTHS, LENGTHS, false));

    /** The capability this port lacks, as the hub's {@code docs/differences.md} declares it: it reads characters. */
    private static final Set<String> LACKS = Set.of("octets");

    /** What the suite at the pin comes to. It changes with the pin. */
    private static final Counts COUNTS = new Counts(1915, Map.of("octets", 296));

    /**
     * The accepted pairs of a form and a text whose identifier the same format refuses to write, by the suite's file and
     * by the form: each one a text of no run past 30 marks that its form lengthens past 30. It changes with the pin.
     */
    private static final Map<String, Integer> LENGTHENED_BY_FILE = Map.of("long-runs", 64, "choice-marks-in-a-row", 2);
    private static final Map<Normalization, Integer> LENGTHENED_BY_FORM = Map.of(Normalization.NFC, 16,
            Normalization.NFD, 13, Normalization.NFKC, 11, Normalization.NFKD, 13, Normalization.NFKC_CASEFOLD, 13);

    // About a range, each a half that would pair with a lone surrogate at the range's edge: what is outside is not read.
    private static final String BEFORE = "a\uD83D";
    private static final String AFTER = "\uDE00a";

    /**
     * What a way in answers, in a case's terms: the identifier; or a reason and its index in code points from the start
     * of the text; or a constraint. No case carries a value: the index is always into the caller's own text.
     */
    private record Answer(String accepted, String reason, Integer index, String constraint) {

        static Answer of(Case c) {
            Refusal refused = c.refused();
            return refused == null ? accepted((String) c.accepted())
                    : new Answer(null, refused.reason(), refused.index(), refused.constraint());
        }

        static Answer accepted(String identifier) {
            return new Answer(identifier, null, null, null);
        }

        static Answer refused(String text, int from, Rule rule, int index) {
            return new Answer(null, rule.name(), Case.codePoints(text, index - from), null);
        }

        static Answer refused(Constraint constraint) {
            return new Answer(null, null, null, constraint.name().toLowerCase(Locale.ROOT));
        }

        /** A limit is stated as a reason is, by its name and its index in code points from the start of the text. */
        static Answer refused(String text, int from, Limit limit, int index) {
            return new Answer(null, limit.name(), Case.codePoints(text, index - from), null);
        }

        @Override
        public String toString() {
            return accepted != null ? "read " + HubSuite.show(accepted)
                    : "refused " + HubSuite.expected(new Refusal(reason, index, null, constraint, false));
        }
    }

    @TestFactory
    List<DynamicTest> everyCaseOfTheHubsSuiteHolds() {
        return HubSuite.tests(HUB, FORMATS, LACKS, COUNTS, HubVectorsTest::judge);
    }

    /** A judge that passed a wrong answer would pass a wrong library, so each case is judged with its answer altered too. */
    @TestFactory
    List<DynamicTest> everyCaseWithAnotherAnswerFails() {
        return HubSuite.tests(HUB, FORMATS, LACKS, COUNTS, c -> altered(c).filter(a -> judge(a).isEmpty())
                .map(a -> "holds altered to " + (a.refused() == null ? a.accepted() : HubSuite.expected(a.refused())))
                .toList());
    }

    /**
     * The identifiers read that the same format refuses to write, counted over the suite: {@link #LENGTHENED_BY_FILE}
     * and {@link #LENGTHENED_BY_FORM} of them, and each for the one cause, a run of marks the form lengthened past the
     * 30 a format reads. The suite's own tests judge each case; this one counts, and its last test holds the count.
     */
    @TestFactory
    List<DynamicTest> theIdentifiersReadThatAWriteRefusesAreTheRunsAFormLengthens() {
        List<Case> lengthened = new ArrayList<>();
        List<String> causes = new ArrayList<>();
        List<DynamicTest> tests = new ArrayList<>(HubSuite.tests(HUB, FORMATS, LACKS, COUNTS, c -> {
            lengthened(c, lengthened, causes);
            return List.of();
        }));
        tests.add(DynamicTest.dynamicTest("the identifiers read that a write refuses", () -> {
            assertEquals(List.of(), causes);
            assertEquals(LENGTHENED_BY_FILE, lengthened.stream().collect(Collectors.groupingBy(
                    c -> c.id().substring(0, c.id().indexOf('.')), Collectors.summingInt(c -> 1))));
            assertEquals(LENGTHENED_BY_FORM, lengthened.stream().collect(Collectors.groupingBy(
                    c -> Formats.profile(format(c)).normalization(), Collectors.summingInt(c -> 1))));
        }));
        return tests;
    }

    /** Adds {@code c} to {@code lengthened} where its identifier is one its format refuses to write, and why not. */
    private static void lengthened(Case c, List<Case> lengthened, List<String> causes) {
        if (c.accepted() == null || c.input() == null) {
            return;
        }
        IdentifierFormat format = format(c);
        String text = c.input();
        String identifier = format.readIdentifier(text);
        try {
            format.write(new StringBuilder(), identifier);
            return;
        } catch (IdentifierLimitException e) {
            if (e.limit() != Limit.MARKS_IN_A_ROW || e.bound() != MarksInARow.MOST) {
                causes.add(c.id() + ": the identifier read is refused as " + e.limit() + " of " + e.bound());
            }
        } catch (IdentifierParserException e) {
            causes.add(c.id() + ": the identifier read is refused: " + e.getMessage());
        }
        if (MarksInARow.longRun(text, 0, text.length()) >= 0
                || MarksInARow.longRun(identifier, 0, identifier.length()) < 0) {
            causes.add(c.id() + ": the identifier read is refused, and no form lengthened a run past 30 marks");
        }
        lengthened.add(c);
    }

    private static List<String> judge(Case c) {
        boolean refusesOptions = c.refused() != null && c.refused().options();
        IdentifierFormat format;
        try {
            format = format(c);
        } catch (IllegalArgumentException e) {
            return refusesOptions ? List.of() : List.of("no format was made: " + e.getMessage());
        }
        if (refusesOptions) {
            return List.of("a format was made, and the case refuses its options");
        }
        String text = c.input();
        if (text == null) {
            return List.of("the case holds no input, and a format reads a text");
        }
        List<String> differences = new ArrayList<>();
        formatted(text, format, Answer.of(c), differences);
        return differences;
    }

    /** Every way in to a format of the case's options, each of a whole text and of a range. */
    private static void formatted(String text, IdentifierFormat format, Answer expected, List<String> differences) {
        String larger = BEFORE + text + AFTER;
        int from = BEFORE.length();
        int to = from + text.length();
        Optional<String> identifier = Optional.ofNullable(expected.accepted());
        for (boolean builder : new boolean[] {false, true}) {
            String of = builder ? "(StringBuilder" : "(String";
            CharSequence whole = builder ? new StringBuilder(text) : text;
            CharSequence around = builder ? new StringBuilder(larger) : larger;
            Functions functions = new Functions(text, 0, text.length(), format, differences);
            Functions ranged = new Functions(text, from, to, format, differences);
            IdentifierFormat refusing = Refusals.of(format, functions);
            IdentifierFormat refusingRanged = Refusals.of(format, ranged);

            Given given = Carried.given(() -> refusing.readValue(whole, functions));
            answers("readValue" + of + "), a refusal", expected, given.answer, differences);
            Given givenRanged = Carried.given(() -> refusingRanged.readValue(around, from, to, ranged));
            answers("readValue" + of + ", from, to), a refusal", expected, givenRanged.answer, differences);
            same("readIdentifier" + of + ")", given, caught(text, 0, () -> format.readIdentifier(whole)), differences);
            same("readIdentifier" + of + ", from, to)", givenRanged,
                    caught(text, from, () -> format.readIdentifier(around, from, to)), differences);
            // The text as given is answered where the identifier is, and refused as it is.
            Given asGiven = identifier.isPresent() ? new Given(Answer.accepted(text), null) : given;
            Given asGivenRanged = identifier.isPresent() ? asGiven : givenRanged;
            same("readString" + of + ")", asGiven, caught(text, 0, () -> format.readString(whole)), differences);
            same("readString" + of + ", from, to)", asGivenRanged,
                    caught(text, from, () -> format.readString(around, from, to)), differences);
            same("readString" + of + "), a refusal", asGiven, Carried.given(() -> new Given(
                    Answer.accepted(refusing.readString(whole)), null)), differences);

            same("tryReadIdentifier" + of + ")", identifier, format.tryReadIdentifier(whole), differences);
            same("tryReadIdentifier" + of + ", from, to)", identifier, format.tryReadIdentifier(around, from, to),
                    differences);
            Optional<String> text1 = identifier.map(read -> text);
            same("tryReadString" + of + ")", text1, format.tryReadString(whole), differences);
            same("tryReadString" + of + ", from, to)", text1, format.tryReadString(around, from, to), differences);
            same("isValid" + of + ")", identifier.isPresent(), format.isValid(whole), differences);
            same("isValid" + of + ", from, to)", identifier.isPresent(), format.isValid(around, from, to), differences);
            same("isWritable" + of + ")", identifier.isPresent(), format.isWritable(whole), differences);
            same("isWritable" + of + ", from, to)", identifier.isPresent(), format.isWritable(around, from, to),
                    differences);
            // The write rule: an identifier the format reads is one its write writes. It holds but where the form made a
            // run of marks longer than the 30 the format reads, which is the hub's to settle: at the pin, 66 pairs of a
            // form and a text, 64 in long-runs.json and 2 in choice-marks-in-a-row.json, which
            // theIdentifiersReadThatAWriteRefusesAreTheRunsAFormLengthens counts. Any other is a difference.
            Optional<String> read = format.tryReadIdentifier(text);
            if (!builder && read.isPresent() && !format.isWritable(read.get())) {
                try {
                    format.write(new StringBuilder(), read.get());
                    differences.add("isWritable refuses the identifier read, and write writes it");
                } catch (IdentifierLimitException e) {
                    if (e.limit() != Limit.MARKS_IN_A_ROW || MarksInARow.longRun(text, 0, text.length()) >= 0) {
                        differences.add("the identifier read is refused as " + e.limit());
                    }
                } catch (IdentifierParserException e) {
                    differences.add("the identifier read is a text the same format refuses: " + e.getMessage());
                }
            }
            if (!builder) {
                StringBuilder sink = new StringBuilder();
                Given written = Carried.given(() -> {
                    refusing.write(sink, text);
                    return new Given(Answer.accepted(sink.toString()), null);
                });
                same("write(String), a refusal", asGiven, written, differences);
                same("write(String)", asGiven, caught(text, 0, () -> {
                    StringBuilder appended = new StringBuilder();
                    format.write(appended, text);
                    return appended.toString();
                }), differences);
                same("what a refused write appends", identifier.isPresent() ? text : "", sink.toString(), differences);
                // isWritable agrees with the write itself, on every case.
                boolean wrote;
                try {
                    format.write(new StringBuilder(), text);
                    wrote = true;
                } catch (IdentifierParserException e) {
                    wrote = false;
                }
                same("isWritable(String) beside write(String)", wrote, format.isWritable(text), differences);
                if (read.isPresent()) {
                    boolean identifierWrote;
                    try {
                        format.write(new StringBuilder(), read.get());
                        identifierWrote = true;
                    } catch (IdentifierParserException e) {
                        identifierWrote = false;
                    }
                    same("isWritable of the identifier beside its write", identifierWrote, format.isWritable(read.get()),
                            differences);
                }
            }
        }
    }

    /** What a refusal of a format answers: the {@link Given} its functions make, carried out by the exception. */
    private static final class Carried extends RuntimeException {

        private final Given carried;

        private Carried(Given carried) {
            super(null, null, false, false);
            this.carried = carried;
        }

        static Given given(Supplier<Given> read) {
            try {
                return read.get();
            } catch (Carried c) {
                return c.carried;
            }
        }
    }

    /** A format's read and write refusals over the caller's functions, whose read is of the whole text or of a range. */
    private record Refusals(Functions functions) implements ReadRefusal, WriteRefusal {

        static IdentifierFormat of(IdentifierFormat format, Functions functions) {
            Refusals refusals = new Refusals(functions);
            return Formats.like(format).readRefusal(refusals).writeRefusal(refusals).build();
        }

        @Override
        public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                Optional<String> value,
                                       int valueIndex) {
            return new Carried(functions.syntax(text, from, to, by, rule, index, value, valueIndex));
        }

        @Override
        public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                       long count, long bound) {
            return new Carried(functions.length(text, from, to, by, constraint, count, bound));
        }

        @Override
        public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit, long bound,
                                      int index) {
            return new Carried(functions.limit(text, from, to, by, limit, bound, index));
        }

        @Override
        public RuntimeException syntax(CharSequence text, IdentifierFormat by, Rule rule, int index,
                                       Optional<String> value, int valueIndex) {
            return syntax(text, 0, text.length(), by, rule, index, value, valueIndex);
        }

        @Override
        public RuntimeException length(IdentifierFormat by, Constraint constraint, long count, long bound) {
            return new Carried(functions.length(by, constraint, count, bound));
        }

        @Override
        public RuntimeException limit(CharSequence text, IdentifierFormat by, Limit limit, long bound, int index) {
            return limit(text, 0, text.length(), by, limit, bound, index);
        }
    }

    /** The format of a case's options, or the refusal of them, which is the profile's or the format's own. */
    private static IdentifierFormat format(Case c) {
        IdentifierProfile.Builder profile = Unicode.identifierProfile();
        Integer minLength = null;
        Integer maxLength = null;
        for (Map.Entry<String, Object> option : (c.options() == null ? Map.<String, Object>of() : c.options()).entrySet()) {
            Object value = option.getValue();
            switch (option.getKey()) {
                case "start_base" -> profile.startBase(named(Base.values(), value));
                case "continue_base" -> profile.continueBase(named(Base.values(), value));
                case "start_add" -> profile.startAdd((String) value);
                case "continue_add" -> profile.continueAdd((String) value);
                case "medial" -> profile.medial((String) value);
                case "exclude" -> profile.exclude((String) value);
                case "normalization" -> profile.normalization(named(Normalization.values(), value));
                case "min_length" -> minLength = HubSuite.integer(value);
                case "max_length" -> maxLength = HubSuite.integer(value);
                default -> throw new IllegalStateException("the option " + option.getKey() + " is not read");
            }
        }
        IdentifierFormat.Builder format = IdentifierFormat.builder().profile(profile.build());
        if (minLength != null) {
            format.minLength(minLength);
        }
        if (maxLength != null) {
            format.maxLength(maxLength);
        }
        return format.build();
    }

    /** Not {@code valueOf}, whose exception for a name that is none would pass for a refusal of the options. */
    private static <E extends Enum<E>> E named(E[] values, Object name) {
        return Stream.of(values).filter(v -> v.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalStateException("no option is named " + name));
    }

    /**
     * What a function answers, in a case's terms, and where a refusal is: the index into the text, in code points from
     * the start of the range, or null where nothing is refused at a character.
     */
    private record Given(Answer answer, Integer at) {
    }

    /** What a raising read answers, its exception read as a refusal. Any other exception fails the case. */
    private static Given caught(String text, int from, Supplier<String> read) {
        try {
            return new Given(Answer.accepted(read.get()), null);
        } catch (IdentifierSyntaxException e) {
            return new Given(Answer.refused(text, from, e.rule(), e.index()),
                    Case.codePoints(text, e.index() - from));
        } catch (IdentifierConstraintException e) {
            return new Given(Answer.refused(e.constraint()), null);
        } catch (IdentifierLimitException e) {
            return new Given(Answer.refused(text, from, e.limit(), e.index()), null);
        }
    }

    /**
     * The caller's functions, which are given the range the read was given, and throw nothing. Where the form changed the
     * text, the value is the form's and the index into it, held by property, comes back to the character in the text
     * that the answer's index is at; a length is held to the format's figure. The index a case states is the one into
     * the caller's text, whichever form the profile has.
     */
    private record Functions(String text, int from, int to, IdentifierFormat format, List<String> differences)
            implements IdentifierValue<Given> {

        @Override
        public Given of(CharSequence sequence, int start, int end, String value) {
            range(start, end, false, null);
            return new Given(Answer.accepted(value), null);
        }

        Given syntax(CharSequence sequence, int start, int end, IdentifierFormat by, Rule rule, int index,
                Optional<String> value,
                     int valueIndex) {
            range(start, end, true, by);
            Normalization form = Formats.profile(format).normalization();
            String formed = form.apply(text);
            // The value is given exactly where the form changed the text, and is then the form's.
            // A lone surrogate is refused at its own place before any form, and is given none.
            if (value.isPresent() != !(formed.equals(text) || lone(sequence, start, end, index))) {
                differences.add("given the value " + value + " where the form " + (formed.equals(text) ? "left" : "changed")
                        + " the text, or the refusal is at a lone surrogate");
            }
            if (value.isPresent()) {
                if (!value.get().equals(formed)) {
                    differences.add("given the value " + value.get() + ", not the form's");
                }
                // The index into the value is the one the profile refuses the value at, and 0 for a value that is empty.
                int expectedValueIndex = rule == Rule.EMPTY ? 0
                        : Formats.profile(format).violation(value.get()).map(Violation::index).orElse(-2);
                if (valueIndex != expectedValueIndex) {
                    differences.add("given the index " + valueIndex + " into the value, not " + expectedValueIndex);
                }
                if (rule != Rule.EMPTY) {
                    differences.addAll(WrittenIndexTest.comesBack(form, sequence, start, end, index, valueIndex));
                }
            } else if (valueIndex != -1) {
                differences.add("given the index " + valueIndex + " into no value");
            }
            return new Given(Answer.refused(text, from, rule, index), Case.codePoints(text, index - from));
        }

        Given length(CharSequence sequence, int start, int end, IdentifierFormat by, Constraint constraint, long count,
                     long bound) {
            range(start, end, true, by);
            return length(by, constraint, count, bound);
        }

        /** A write's length, which is handed no text: the format, the length and its bound. */
        Given length(IdentifierFormat by, Constraint constraint, long count, long bound) {
            handed(by);
            if (bound != (constraint == Constraint.MIN_LENGTH ? Formats.minLength(format) : Formats.maxLength(format))) {
                differences.add("given the bound " + bound + " for " + constraint);
            }
            String value = Formats.profile(format).normalization().apply(text);
            if (count != value.codePointCount(0, value.length())) {
                differences.add("given the length " + count + ", not the value's");
            }
            return new Given(Answer.refused(constraint), null);
        }

        Given limit(CharSequence sequence, int start, int end, IdentifierFormat by, Limit limit, long bound, int index) {
            range(start, end, true, by);
            if (bound != (limit == Limit.MARKS_IN_A_ROW ? MarksInARow.MOST : IdentifierFormat.TEXT_LIMIT)) {
                differences.add("given the bound " + bound);
            }
            return new Given(Answer.refused(text, from, limit, index), null);
        }

        private static boolean lone(CharSequence sequence, int start, int end, int index) {
            if (index >= end) {
                return false;
            }
            char at = sequence.charAt(index);
            return Character.isHighSurrogate(at) ? !(index + 1 < end && Character.isLowSurrogate(sequence.charAt(index + 1)))
                    : Character.isLowSurrogate(at)
                    && !(index > start && Character.isHighSurrogate(sequence.charAt(index - 1)));
        }

        /** That a refusal was given the range read, and a format of the case's options, the one that refused. */
        private void range(int start, int end, boolean handed, IdentifierFormat by) {
            if (start != from || end != to) {
                throw new IllegalStateException("a function was given [" + start + ", " + end + ") of [" + from + ", " + to
                        + ")");
            }
            if (handed) {
                handed(by);
            }
        }

        /** That a refusal was given a format of the case's options, the one that refused. */
        private void handed(IdentifierFormat by) {
            if (by == null || !(by.profile().equals(format.profile()) && by.minLength() == format.minLength()
                    && by.maxLength() == format.maxLength())) {
                differences.add("given a format of other options than the case's");
            }
        }
    }

    private static void answers(String way, Answer expected, Answer answer, List<String> differences) {
        if (!expected.equals(answer)) {
            differences.add(way + " " + answer + ", expected " + expected);
        }
    }

    private static void same(String way, Object expected, Object answer, List<String> differences) {
        if (!expected.equals(answer)) {
            differences.add(HubSuite.differs(way, expected, answer));
        }
    }

    private static boolean isLimit(String reason) {
        return Stream.of(Limit.values()).anyMatch(limit -> limit.name().equals(reason));
    }

    /** {@code c} with each other answer near its own: every one is wrong, since a case has one answer. */
    private static Stream<Case> altered(Case c) {
        Refusal refused = c.refused();
        if (refused == null) {
            String identifier = (String) c.accepted();
            return Stream.of(accepting(c, identifier + "a"),
                    refusing(c, new Refusal(Rule.EMPTY.name(), 0, null, null, false)),
                    refusing(c, new Refusal(null, null, null, "max_length", false)),
                    refusing(c, new Refusal(null, null, null, null, true)));
        }
        if (refused.options()) {
            return Stream.of(new Case(c.id(), c.format(), c.options(), "a", null, null, null, "a", null));
        }
        if (refused.constraint() != null) {
            String other = refused.constraint().equals("min_length") ? "max_length" : "min_length";
            return Stream.of(refusing(c, new Refusal(null, null, null, other, false)), accepting(c, c.input()),
                    refusing(c, new Refusal(Rule.EMPTY.name(), 0, null, null, false)));
        }
        if (isLimit(refused.reason())) {
            return Stream.of(refusing(c, new Refusal(refused.reason(), refused.index() + 1, null, null, false)),
                    refusing(c, new Refusal(Rule.NOT_IDENTIFIER_CHARACTER.name(), refused.index(), null, null, false)),
                    refusing(c, new Refusal(null, null, null, "max_length", false)), accepting(c, c.input()));
        }
        Rule rule = Rule.valueOf(refused.reason());
        Rule other = rule == Rule.NOT_IDENTIFIER_CHARACTER ? Rule.MEDIAL_AT_END : Rule.NOT_IDENTIFIER_CHARACTER;
        return Stream.of(refusing(c, new Refusal(other.name(), refused.index(), null, null, false)),
                refusing(c, new Refusal(rule.name(), refused.index() + 1, null, null, false)),
                refusing(c, new Refusal(null, null, null, "max_length", false)), accepting(c, c.input()));
    }

    private static Case accepting(Case c, String identifier) {
        return new Case(c.id(), c.format(), c.options(), c.input(), null, null, null, identifier, null);
    }

    private static Case refusing(Case c, Refusal refused) {
        return new Case(c.id(), c.format(), c.options(), c.input(), null, null, refused, null, null);
    }
}
