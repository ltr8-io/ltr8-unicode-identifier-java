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
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The hub's stated cases ({@code ltr8-unicode-identifier/conformance/cases/}), every case judged through each way in to
 * an {@link IdentifierParser} of its options: {@code parse}, {@code tryParse}, {@code isValid}, the caller's functions
 * and a reader, each of a whole text and of a range of a larger one, of a {@code String} and of a {@code StringBuilder}.
 * A case of marks in a row is judged by {@link Unicode#longRunOfMarks} in the same four ways.
 *
 * <p>The answers hold on a JDK of every Unicode version carried. The cases the hub marks {@code joiners} are asked on
 * each, 15.0 included, where this library has the two joiners in {@code XID_Continue} as from 15.1.
 */
class HubVectorsTest {

    private static final String HUB = "ltr8-unicode-identifier";

    private static final Set<String> LENGTHS = Set.of("min_length", "max_length");

    private static final String MARKS = "marks-in-a-row";
    private static final String MARKS_IN_A_ROW = "MARKS_IN_A_ROW";

    private static final Map<String, Format> FORMATS = Map.of("identifier", new Format(
            Set.of("start_base", "continue_base", "start_add", "continue_add", "medial", "exclude", "normalization",
                    "min_length", "max_length"),
            Stream.of(Rule.EMPTY, Rule.NOT_START_CHARACTER, Rule.JOINER_OUT_OF_CONTEXT, Rule.MEDIAL_AFTER_MEDIAL,
                    Rule.NOT_IDENTIFIER_CHARACTER, Rule.MEDIAL_AT_END).collect(Collectors.toMap(Rule::name, r -> true)),
            LENGTHS, LENGTHS, false).carryingValues(),
            MARKS, new Format(Set.of(), Map.of(MARKS_IN_A_ROW, true), Set.of(), Set.of(), false));

    /** The capability this port lacks, as the hub's {@code docs/differences.md} declares it: it reads characters. */
    private static final Set<String> LACKS = Set.of("octets");

    /** What the suite at the pin comes to. It changes with the pin. */
    private static final Counts COUNTS = new Counts(1694, Map.of("octets", 279));

    // About a range, each a half that would pair with a lone surrogate at the range's edge: what is outside is not read.
    private static final String BEFORE = "a\uD83D";
    private static final String AFTER = "\uDE00a";

    // About a range of marks in a row, marks that would join a run at the range's edge into one of more than 30.
    private static final String MARKS_BEFORE = "q" + "\u0301".repeat(30);
    private static final String MARKS_AFTER = "\u0316".repeat(31);

    /**
     * What a way in answers, in a case's terms: the identifier; or a reason, its index in code points, from the start of
     * the text or of the value, and the value there is; or a constraint.
     */
    private record Answer(String accepted, String reason, Integer index, String value, String constraint) {

        static Answer of(Case c) {
            Refusal refused = c.refused();
            return refused == null ? accepted((String) c.accepted())
                    : new Answer(null, refused.reason(), refused.index(), refused.value(), refused.constraint());
        }

        static Answer accepted(String identifier) {
            return new Answer(identifier, null, null, null, null);
        }

        static Answer refused(String text, int from, Rule rule, int index, Optional<String> value) {
            int at = value.map(v -> Case.codePoints(v, index)).orElseGet(() -> Case.codePoints(text, index - from));
            return new Answer(null, rule.name(), at, value.orElse(null), null);
        }

        static Answer refused(Constraint constraint) {
            return new Answer(null, null, null, null, constraint.name().toLowerCase(Locale.ROOT));
        }

        @Override
        public String toString() {
            return accepted != null ? "read " + HubSuite.show(accepted)
                    : "refused " + HubSuite.expected(new Refusal(reason, index, value, constraint, false));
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

    private static List<String> judge(Case c) {
        if (c.format().equals(MARKS)) {
            return judgeMarks(c);
        }
        boolean refusesOptions = c.refused() != null && c.refused().options();
        IdentifierParser parser;
        try {
            parser = parser(c);
        } catch (IllegalArgumentException e) {
            return refusesOptions ? List.of() : List.of("no parser was made: " + e.getMessage());
        }
        if (refusesOptions) {
            return List.of("a parser was made, and the case refuses its options");
        }
        String text = c.input();
        if (text == null) {
            return List.of("the case holds no input, and a parser reads a text");
        }
        String larger = BEFORE + text + AFTER;
        int from = BEFORE.length();
        int to = from + text.length();
        Answer expected = Answer.of(c);
        List<String> differences = new ArrayList<>();
        for (boolean builder : new boolean[] {false, true}) {
            String of = builder ? "(StringBuilder" : "(String";
            CharSequence whole = builder ? new StringBuilder(text) : text;
            CharSequence around = builder ? new StringBuilder(larger) : larger;
            Functions functions = new Functions(text, 0, text.length());
            Functions ranged = new Functions(text, from, to);

            answers("parse" + of + ")", expected, caught(text, 0, () -> parser.parse(whole)), differences);
            answers("parse" + of + ", from, to)", expected, caught(text, from, () -> parser.parse(around, from, to)),
                    differences);
            answers("parse" + of + ", value, refusal)", expected, parser.parse(whole, functions, functions), differences);
            answers("parse" + of + ", from, to, value, refusal)", expected,
                    parser.parse(around, from, to, ranged, ranged), differences);
            answers("reader.read" + of + ")", expected, parser.reader(functions, functions).read(whole), differences);
            answers("reader.read" + of + ", from, to)", expected, parser.reader(ranged, ranged).read(around, from, to),
                    differences);

            Optional<String> identifier = Optional.ofNullable(expected.accepted());
            same("tryParse" + of + ")", identifier, parser.tryParse(whole), differences);
            same("tryParse" + of + ", from, to)", identifier, parser.tryParse(around, from, to), differences);
            same("isValid" + of + ")", identifier.isPresent(), parser.isValid(whole), differences);
            same("isValid" + of + ", from, to)", identifier.isPresent(), parser.isValid(around, from, to), differences);
        }
        return differences;
    }

    /** A case of marks in a row, of a whole text and of a range of a larger one, a {@code String} and a builder. */
    private static List<String> judgeMarks(Case c) {
        String text = c.input();
        if (text == null) {
            return List.of("the case holds no input, and marks in a row are of a text");
        }
        if (c.refused() == null && !Boolean.TRUE.equals(c.accepted())) {
            return List.of("a text with no long run is accepted as true, and the case holds " + c.accepted());
        }
        Integer expected = c.refused() == null ? null : c.refused().index();
        String larger = MARKS_BEFORE + text + MARKS_AFTER;
        int from = MARKS_BEFORE.length();
        int to = from + text.length();
        List<String> differences = new ArrayList<>();
        for (boolean builder : new boolean[] {false, true}) {
            String of = builder ? "(StringBuilder" : "(String";
            same("longRunOfMarks" + of + ")", expected,
                    run(text, 0, Unicode.longRunOfMarks(builder ? new StringBuilder(text) : text)), differences);
            same("longRunOfMarks" + of + ", from, to)", expected,
                    run(text, from, Unicode.longRunOfMarks(builder ? new StringBuilder(larger) : larger, from, to)),
                    differences);
        }
        return differences;
    }

    /** An answer of {@code longRunOfMarks}, in UTF-16 units from {@code from}, as a case's index, or null for none. */
    private static Integer run(String text, int from, int index) {
        return index < 0 ? null : Case.codePoints(text, index - from);
    }

    /** The parser of a case's options, or the refusal of them, which is the profile's or the parser's own. */
    private static IdentifierParser parser(Case c) {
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
        IdentifierParser.Builder parser = IdentifierParser.builder(profile.build());
        if (minLength != null) {
            parser.minLength(minLength);
        }
        if (maxLength != null) {
            parser.maxLength(maxLength);
        }
        return parser.build();
    }

    /** Not {@code valueOf}, whose exception for a name that is none would pass for a refusal of the options. */
    private static <E extends Enum<E>> E named(E[] values, Object name) {
        return Stream.of(values).filter(v -> v.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalStateException("no option is named " + name));
    }

    /** What a raising read answers, its exception read as a refusal. Any other exception fails the case. */
    private static Answer caught(String text, int from, Supplier<String> read) {
        try {
            return Answer.accepted(read.get());
        } catch (IdentifierSyntaxException e) {
            return Answer.refused(text, from, e.rule(), e.index(), e.value());
        } catch (IdentifierConstraintException e) {
            return Answer.refused(e.constraint());
        }
    }

    /** The caller's functions, which are given the range the read was given, and throw nothing. */
    private record Functions(String text, int from, int to) implements IdentifierValue<Answer>, IdentifierRefusal<Answer> {

        @Override
        public Answer of(CharSequence sequence, int start, int end, String value) {
            range(start, end);
            return Answer.accepted(value);
        }

        @Override
        public Answer syntax(CharSequence sequence, int start, int end, Rule rule, int index, Optional<String> value) {
            range(start, end);
            return Answer.refused(text, from, rule, index, value);
        }

        @Override
        public Answer constraint(CharSequence sequence, int start, int end, Constraint constraint) {
            range(start, end);
            return Answer.refused(constraint);
        }

        private void range(int start, int end) {
            if (start != from || end != to) {
                throw new IllegalStateException("a function was given [" + start + ", " + end + ") of [" + from + ", " + to
                        + ")");
            }
        }
    }

    private static void answers(String way, Answer expected, Answer answer, List<String> differences) {
        if (!expected.equals(answer)) {
            differences.add(way + " " + answer + ", expected " + expected);
        }
    }

    private static void same(String way, Object expected, Object answer, List<String> differences) {
        if (!Objects.equals(expected, answer)) {
            differences.add(HubSuite.differs(way, expected, answer));
        }
    }

    /** {@code c} with each other answer near its own: every one is wrong, since a case has one answer. */
    private static Stream<Case> altered(Case c) {
        Refusal refused = c.refused();
        if (c.format().equals(MARKS)) {
            Refusal first = new Refusal(MARKS_IN_A_ROW, 0, null, null, false);
            return refused == null ? Stream.of(refusing(c, first))
                    : Stream.of(accepting(c, true), refusing(c, new Refusal(MARKS_IN_A_ROW, refused.index() + 1, null,
                            null, false)));
        }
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
        Rule rule = Rule.valueOf(refused.reason());
        Rule other = rule == Rule.NOT_IDENTIFIER_CHARACTER ? Rule.MEDIAL_AT_END : Rule.NOT_IDENTIFIER_CHARACTER;
        String value = refused.value();
        // Another value: the text itself, where the refusal carries none, and none or a longer one where it carries one.
        String none = value == null ? c.input() : null;
        String longer = value == null ? c.input() + "a" : value + "a";
        return Stream.of(refusing(c, new Refusal(other.name(), refused.index(), value, null, false)),
                refusing(c, new Refusal(rule.name(), refused.index() + 1, value, null, false)),
                refusing(c, new Refusal(rule.name(), refused.index(), none, null, false)),
                refusing(c, new Refusal(rule.name(), refused.index(), longer, null, false)),
                refusing(c, new Refusal(null, null, null, "max_length", false)), accepting(c, c.input()));
    }

    private static Case accepting(Case c, Object identifier) {
        return new Case(c.id(), c.format(), c.options(), c.input(), null, null, null, identifier, null);
    }

    private static Case refusing(Case c, Refusal refused) {
        return new Case(c.id(), c.format(), c.options(), c.input(), null, null, refused, null, null);
    }
}
