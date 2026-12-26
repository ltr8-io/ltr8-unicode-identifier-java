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

import io.ltr8.unicode.identifier.ConfusableScope.Collision;
import io.ltr8.unicode.identifier.IdentifierProfile.Base;
import io.ltr8.unicode.identifier.Violation.Rule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.Character.UnicodeScript;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The one rule for invalid input, over every public method of the package: input that is data never throws, but for a
 * {@code parse}, whose exception is its refusal, and where a rule cannot hold, the answer is the refusing one; a
 * caller's error throws at once. Characters beyond ASCII are escapes.
 */
class InvalidInputTest {

    private static final Unicode UNICODE = Unicode.ofVersion(UnicodeVersion.V16_0);

    private static final IdentifierProfile PROFILE = Unicode.identifierProfile().build();

    private static final IdentifierParser<String> PARSER = IdentifierParser.builder(PROFILE).build();

    private static final IdentifierValue<String> AS_IT_IS = (text, from, to, value) -> value;

    private static final IdentifierParser<String> READER = IdentifierParser.builder(PROFILE)
            .reading(AS_IT_IS, IdentifierRefusal.throwing()).build();

    private static final IdentifierFormat FORMAT = IdentifierFormat.builder().profile(PROFILE).build();

    /** One profile on each base, so that every branch of membership meets an {@code int} that is no code point. */
    private static final List<IdentifierProfile> PROFILES = List.of(PROFILE,
            Unicode.identifierProfile().base(Base.ID).exclude("_").build(),
            Unicode.identifierProfile().base(Base.ASCII).medial("-").build(),
            Unicode.identifierProfile().base(Base.NONE).startAdd("$").continueAdd("$0").medial(".").build());

    private static final int[] NO_CODE_POINTS = {Integer.MIN_VALUE, -1, Character.MAX_CODE_POINT + 1,
            Integer.MAX_VALUE};

    /** {@code ketab-ha}, Persian for "books": ZWNJ at index 4 breaks the cursive connection, as UTS #39 permits. */
    private static final String PERSIAN = "\u06A9\u062A\u0627\u0628\u200C\u0647\u0627";

    private static Arguments call(String method, Executable call) {
        return Arguments.of(method, call);
    }

    static Stream<Arguments> nullArguments() {
        List<String> large = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            large.add("name" + i);
        }
        large.set(0, "payment");
        large.set(1, "payrnent");
        large.set(19, null);
        Stream<Arguments> calls = Stream.of(
                call("Unicode.ofVersion", () -> Unicode.ofVersion(null)),
                call("Unicode.nfc", () -> Unicode.nfc(null)),
                call("Unicode.nfkc", () -> Unicode.nfkc(null)),
                call("Unicode.nfkcCasefold", () -> Unicode.nfkcCasefold(null)),
                call("Unicode.joinerPermitted", () -> Unicode.joinerPermitted(null, 0)),
                call("Unicode.joinerPermitted over a range", () -> Unicode.joinerPermitted(null, 0, 0, 0)),
                call("Unicode.skeleton", () -> UNICODE.skeleton(null)),
                call("Unicode.firstCollision", () -> UNICODE.firstCollision(null)),
                call("Unicode.firstCollision, a null name", () -> UNICODE.firstCollision(Arrays.asList("a", null))),
                call("Unicode.firstCollision, one null name in a list",
                        () -> UNICODE.firstCollision(Collections.singletonList(null))),
                call("Unicode.firstCollision, one null name in a set",
                        () -> UNICODE.firstCollision(Collections.singleton(null))),
                call("Unicode.firstCollision, a null name after a collision",
                        () -> UNICODE.firstCollision(Arrays.asList("payment", "payrnent", null))),
                call("Unicode.firstCollision, a null name after a collision in a large set",
                        () -> UNICODE.firstCollision(large)),
                call("Unicode.restrictedCharacter, text", () -> UNICODE.restrictedCharacter(null, PROFILE)),
                call("Unicode.restrictedCharacter, profile", () -> UNICODE.restrictedCharacter("a", null)),
                call("Unicode.restrictedCharacter over a range, text",
                        () -> UNICODE.restrictedCharacter(null, 0, 0, PROFILE)),
                call("Unicode.restrictedCharacter over a range, profile",
                        () -> UNICODE.restrictedCharacter("a", 0, 0, null)),
                call("UnicodeVersion.of", () -> UnicodeVersion.of(null)),
                call("IdentifierProfile.violation", () -> PROFILE.violation(null)),
                call("IdentifierProfile.violation over a range", () -> PROFILE.violation(null, 0, 0)),
                call("IdentifierProfile.identifierEnd", () -> PROFILE.identifierEnd(null, 0)),
                call("IdentifierProfile.identifierEnd over a range", () -> PROFILE.identifierEnd(null, 0, 0)),
                call("IdentifierParser.builder", () -> IdentifierParser.builder(null)),
                call("IdentifierParser.parse", () -> PARSER.parse(null)),
                call("IdentifierParser.parse over a range", () -> PARSER.parse(null, 0, 0)),
                call("IdentifierParser.Builder.reading, value",
                        () -> IdentifierParser.builder(PROFILE).reading(null, IdentifierRefusal.throwing())),
                call("IdentifierParser.Builder.reading, refusal",
                        () -> IdentifierParser.builder(PROFILE).reading(AS_IT_IS, null)),
                call("IdentifierParser.parse with functions", () -> READER.parse(null)),
                call("IdentifierParser.parse with functions over a range", () -> READER.parse(null, 0, 0)),
                call("IdentifierParser.tryParse", () -> PARSER.tryParse(null)),
                call("IdentifierParser.tryParse over a range", () -> PARSER.tryParse(null, 0, 0)),
                call("IdentifierParser.isValid", () -> PARSER.isValid(null)),
                call("IdentifierParser.isValid over a range", () -> PARSER.isValid(null, 0, 0)),
                call("IdentifierFormat.Builder.profile", () -> IdentifierFormat.builder().profile(null)),
                call("IdentifierFormat.Builder.readRefusal", () -> IdentifierFormat.builder().readRefusal(null)),
                call("IdentifierFormat.Builder.writeRefusal", () -> IdentifierFormat.builder().writeRefusal(null)),
                call("IdentifierFormat.readIdentifier", () -> FORMAT.readIdentifier(null)),
                call("IdentifierFormat.readIdentifier over a range", () -> FORMAT.readIdentifier(null, 0, 0)),
                call("IdentifierFormat.readString", () -> FORMAT.readString(null)),
                call("IdentifierFormat.readString over a range", () -> FORMAT.readString(null, 0, 0)),
                call("IdentifierFormat.readValue, text", () -> FORMAT.readValue(null, AS_IT_IS)),
                call("IdentifierFormat.readValue, value", () -> FORMAT.readValue("a", null)),
                call("IdentifierFormat.readValue over a range, text", () -> FORMAT.readValue(null, 0, 0, AS_IT_IS)),
                call("IdentifierFormat.readValue over a range, value", () -> FORMAT.readValue("a", 0, 1, null)),
                call("IdentifierFormat.tryReadIdentifier", () -> FORMAT.tryReadIdentifier(null)),
                call("IdentifierFormat.tryReadIdentifier over a range", () -> FORMAT.tryReadIdentifier(null, 0, 0)),
                call("IdentifierFormat.tryReadString", () -> FORMAT.tryReadString(null)),
                call("IdentifierFormat.tryReadString over a range", () -> FORMAT.tryReadString(null, 0, 0)),
                call("IdentifierFormat.tryReadValue, text", () -> FORMAT.tryReadValue(null, AS_IT_IS)),
                call("IdentifierFormat.tryReadValue, value", () -> FORMAT.tryReadValue("a", null)),
                call("IdentifierFormat.tryReadValue over a range, text", () -> FORMAT.tryReadValue(null, 0, 0, AS_IT_IS)),
                call("IdentifierFormat.tryReadValue over a range, value", () -> FORMAT.tryReadValue("a", 0, 1, null)),
                call("IdentifierFormat.isValid", () -> FORMAT.isValid(null)),
                call("IdentifierFormat.isValid over a range", () -> FORMAT.isValid(null, 0, 0)),
                call("IdentifierFormat.write, sink", () -> FORMAT.write(null, "a")),
                call("IdentifierFormat.write, text", () -> FORMAT.write(new StringBuilder(), null)),
                call("IdentifierProfile.Builder.base", () -> Unicode.identifierProfile().base(null)),
                call("IdentifierProfile.Builder.startBase", () -> Unicode.identifierProfile().startBase(null)),
                call("IdentifierProfile.Builder.continueBase", () -> Unicode.identifierProfile().continueBase(null)),
                call("IdentifierProfile.Builder.startAdd", () -> Unicode.identifierProfile().startAdd(null)),
                call("IdentifierProfile.Builder.continueAdd", () -> Unicode.identifierProfile().continueAdd(null)),
                call("IdentifierProfile.Builder.medial", () -> Unicode.identifierProfile().medial(null)),
                call("IdentifierProfile.Builder.exclude", () -> Unicode.identifierProfile().exclude(null)),
                call("IdentifierProfile.Builder.normalization",
                        () -> Unicode.identifierProfile().normalization(null)),
                call("ConfusableScope.add", () -> UNICODE.confusableScope().add(null)),
                call("ConfusableScope.lookAlike", () -> UNICODE.confusableScope().lookAlike(null)),
                call("ConfusableScope.Collision, first", () -> new Collision(null, "a")),
                call("ConfusableScope.Collision, second", () -> new Collision("a", null)),
                call("Unicode.scripts", () -> UNICODE.scripts(null, 0, 0)),
                call("Unicode.scripts, whole text", () -> UNICODE.scripts(null)),
                call("Unicode.admits, level", () -> UNICODE.admits(null, "a")),
                call("Unicode.admits over a range, level", () -> UNICODE.admits(null, "a", 0, 1, List.of())),
                call("Unicode.admits with alsoAdmitted, level", () -> UNICODE.admits(null, "a", List.of())),
                call("Unicode.restrictionLevel", () -> UNICODE.restrictionLevel(null)),
                call("Unicode.restrictionLevel over a range", () -> UNICODE.restrictionLevel(null, 0, 0)),
                call("Unicode.restrictionLevel with a profile, text", () -> UNICODE.restrictionLevel(null, PROFILE)),
                call("Unicode.restrictionLevel with a profile, profile", () -> UNICODE.restrictionLevel("a", null)),
                call("Unicode.restrictionLevel over a range with a profile, text",
                        () -> UNICODE.restrictionLevel(null, 0, 0, PROFILE)),
                call("Unicode.restrictionLevel over a range with a profile, profile",
                        () -> UNICODE.restrictionLevel("a", 0, 0, null)),
                call("Unicode.admits with a profile, level", () -> UNICODE.admits(null, "a", PROFILE)),
                call("Unicode.admits over a range with a profile, level",
                        () -> UNICODE.admits(null, "a", 0, 1, PROFILE)),
                call("Unicode.confusable, first", () -> UNICODE.confusable(null, "a")),
                call("Unicode.confusable, second", () -> UNICODE.confusable("a", null)),
                call("Unicode.confusable, both", () -> UNICODE.confusable(null, null)),
                call("Violation, rule", () -> new Violation(null, -1, -1, "refused")),
                call("Violation, message", () -> new Violation(Rule.EMPTY, -1, -1, null)));
        Stream<Arguments> normalizations = Arrays.stream(Normalization.values()).flatMap(form -> Stream.of(
                call("Normalization." + form + ".apply", () -> form.apply(null)),
                call("Normalization." + form + ".isNormalized", () -> form.isNormalized(null)),
                call("Normalization." + form + ".isNormalized over a range", () -> form.isNormalized(null, 0, 0))));
        List<Set<UnicodeScript>> holdingNull = Arrays.asList(Set.of(UnicodeScript.LATIN), null);
        Stream<Arguments> levels = Arrays.stream(RestrictionLevel.values()).flatMap(level -> Stream.of(
                call("Unicode.admits at " + level + ", text", () -> UNICODE.admits(level, null)),
                call("Unicode.admits over a range at " + level + ", text",
                        () -> UNICODE.admits(level, null, 0, 0, List.of())),
                call("Unicode.admits over a range at " + level + ", alsoAdmitted",
                        () -> UNICODE.admits(level, "a", 0, 1, (List<Set<UnicodeScript>>) null)),
                call("Unicode.admits at " + level + ", a null combination",
                        () -> UNICODE.admits(level, "a", 0, 1, holdingNull)),
                call("Unicode.admits with alsoAdmitted at " + level + ", text",
                        () -> UNICODE.admits(level, null, List.of())),
                call("Unicode.admits with alsoAdmitted at " + level + ", alsoAdmitted",
                        () -> UNICODE.admits(level, "a", (List<Set<UnicodeScript>>) null)),
                call("Unicode.admits with a profile at " + level + ", text",
                        () -> UNICODE.admits(level, null, PROFILE)),
                call("Unicode.admits over a range with a profile at " + level + ", text",
                        () -> UNICODE.admits(level, null, 0, 0, PROFILE)),
                call("Unicode.admits over a range with a profile at " + level + ", profile",
                        () -> UNICODE.admits(level, "a", 0, 1, (IdentifierProfile) null)),
                call("Unicode.admits with a profile at " + level + ", profile",
                        () -> UNICODE.admits(level, "a", (IdentifierProfile) null)),
                call("Unicode.admits with alsoAdmitted at " + level + ", a null combination",
                        () -> UNICODE.admits(level, "a", holdingNull))));
        return Stream.of(calls, normalizations, levels).flatMap(s -> s);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nullArguments")
    void nullIsANullPointerException(String method, Executable call) {
        assertThrows(NullPointerException.class, call);
    }

    @Test
    void aRefusedNullLeavesTheBuilderAsItWas() {
        IdentifierProfile.Builder builder = Unicode.identifierProfile().base(Base.ID).startAdd("$").medial("-");
        assertThrows(NullPointerException.class, () -> builder.base(null));
        assertThrows(NullPointerException.class, () -> builder.startAdd(null));
        assertThrows(NullPointerException.class, () -> builder.medial(null));
        assertThrows(NullPointerException.class, () -> builder.normalization(null));
        assertEquals(Unicode.identifierProfile().base(Base.ID).startAdd("$").medial("-").build(), builder.build());
    }

    @Test
    void aRefusedNullLeavesTheScopeAsItWas() {
        ConfusableScope scope = UNICODE.confusableScope();
        scope.add("payment");
        assertThrows(NullPointerException.class, () -> scope.add(null));
        assertThrows(NullPointerException.class, () -> scope.lookAlike(null));
        assertEquals(1, scope.size());
        assertEquals(Optional.of(new Collision("payment", "payrnent")), scope.add("payrnent"));
    }

    @Test
    void anIntThatIsNoCodePointHasNoProperty() {
        for (int cp : NO_CODE_POINTS) {
            String what = Integer.toString(cp);
            assertFalse(Unicode.isXidStart(cp), what);
            assertFalse(Unicode.isXidContinue(cp), what);
            assertFalse(Unicode.isIdStart(cp), what);
            assertFalse(Unicode.isIdContinue(cp), what);
            assertFalse(Unicode.isDefaultIgnorable(cp), what);
            assertFalse(Unicode.isWhitespace(cp), what);
            assertFalse(Unicode.isPatternWhitespace(cp), what);
            assertFalse(Unicode.isVirama(cp), what);
            assertEquals(JoiningType.NON_JOINING, Unicode.joiningType(cp), what);
            for (UnicodeVersion version : UnicodeVersion.values()) {
                assertFalse(Unicode.ofVersion(version).isIdentifierAllowed(cp), what + " in " + version);
            }
            for (IdentifierProfile profile : PROFILES) {
                assertFalse(profile.isIdentifierCharacter(cp), what + " under " + profile);
                assertFalse(profile.isStart(cp), what + " under " + profile);
                assertFalse(profile.isContinue(cp), what + " under " + profile);
                assertFalse(profile.isMedial(cp), what + " under " + profile);
                assertFalse(profile.adds(cp), what + " under " + profile);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(UnicodeVersion.class)
    void anIntThatIsNoCodePointHasNoScripts(UnicodeVersion version) {
        for (int cp : NO_CODE_POINTS) {
            assertEquals(Set.of(), Unicode.ofVersion(version).scriptExtensions(cp), () -> Integer.toString(cp));
        }
    }

    @Test
    void emptyTextHasAnAnswer() {
        assertEquals("", Unicode.nfc(""));
        assertEquals("", Unicode.nfkc(""));
        assertEquals("", Unicode.nfkcCasefold(""));
        assertEquals("", UNICODE.skeleton(""));
        assertEquals(0, PROFILE.identifierEnd("", 0));
        assertEquals(Optional.empty(), UNICODE.restrictedCharacter("", PROFILE));
        assertEquals(Optional.empty(), UNICODE.firstCollision(List.of()));
        assertEquals(Optional.empty(), UNICODE.firstCollision(List.of("")));
        assertEquals(Optional.empty(), UNICODE.firstCollision(List.of("", "")));
        ConfusableScope scope = UNICODE.confusableScope();
        assertEquals(Optional.empty(), scope.lookAlike(""));
        assertEquals(Optional.empty(), scope.add(""));
        assertEquals(Optional.empty(), scope.add(""));
        assertEquals(1, scope.size());
        assertEquals(PROFILE, Unicode.identifierProfile().startAdd("").continueAdd("").medial("").exclude("").build());
        for (Normalization form : Normalization.values()) {
            assertEquals("", form.apply(""), form.toString());
            assertTrue(form.isNormalized(""), form.toString());
        }
        for (RestrictionLevel level : RestrictionLevel.values()) {
            assertTrue(UNICODE.admits(level, ""), level.toString());
            assertTrue(UNICODE.admits(level, "", List.of()), level.toString());
            assertTrue(UNICODE.admits(level, "", 0, 0, List.of()), level.toString());
            assertTrue(UNICODE.admits(level, "abc", 1, 1, List.of()), level.toString());
            assertTrue(UNICODE.admits(level, "", PROFILE), level.toString());
        }
        assertEquals(RestrictionLevel.ASCII_ONLY, UNICODE.restrictionLevel(""));
        assertEquals(RestrictionLevel.ASCII_ONLY, UNICODE.restrictionLevel("", PROFILE));
        assertEquals(RestrictionLevel.ASCII_ONLY, UNICODE.restrictionLevel("\u0430bc", 1, 1));
        assertFalse(UNICODE.confusable("", ""));
        assertEquals(Set.of(), UNICODE.scripts("", 0, 0));
        assertEquals(Set.of(), UNICODE.scripts(""));
    }

    @Test
    void anEmptyIdentifierIsRefusedWithNoPlace() {
        Violation violation = PROFILE.violation("").orElseThrow();
        assertEquals(List.of(Rule.EMPTY, -1, -1), List.of(violation.rule(), violation.index(), violation.codePoint()));
    }

    /** A parser's refusal always has a place, and this one's is where a Start character is wanted. */
    @Test
    void aParserRefusesAnEmptyTextWhereItStands() {
        assertEquals(0, assertThrows(IdentifierSyntaxException.class, () -> PARSER.parse("")).index());
        assertEquals(1, assertThrows(IdentifierSyntaxException.class, () -> PARSER.parse("abc", 1, 1)).index());
        assertEquals(Optional.empty(), PARSER.tryParse(""));
        assertFalse(PARSER.isValid("abc", 1, 1));
        assertEquals(0, assertThrows(IdentifierSyntaxException.class, () -> FORMAT.readIdentifier("")).index());
        assertEquals(1, assertThrows(IdentifierSyntaxException.class, () -> FORMAT.readString("abc", 1, 1)).index());
        assertEquals(Optional.empty(), FORMAT.tryReadIdentifier(""));
        assertFalse(FORMAT.isValid("abc", 1, 1));
    }

    static Stream<Arguments> indicesOutOfBounds() {
        String text = "a\u200Cb";
        Stream<Arguments> indices = Stream.of(-1, text.length(), Integer.MIN_VALUE, Integer.MAX_VALUE)
                .map(index -> call("Unicode.joinerPermitted at " + index, () -> Unicode.joinerPermitted(text, index)));
        Stream<Arguments> outsideTheRange = Stream.of(0, 2, Integer.MIN_VALUE, Integer.MAX_VALUE)
                .map(index -> call("Unicode.joinerPermitted in [1, 2) at " + index,
                        () -> Unicode.joinerPermitted(text, 1, 2, index)));
        Stream<Arguments> empty = Stream.of(
                call("Unicode.joinerPermitted on empty text", () -> Unicode.joinerPermitted("", 0)));
        Stream<Arguments> ends = Stream.of(-1, text.length() + 1, Integer.MIN_VALUE, Integer.MAX_VALUE)
                .map(from -> call("IdentifierProfile.identifierEnd from " + from,
                        () -> PROFILE.identifierEnd(text, from)));
        int[][] ranges = {{-1, 1}, {0, text.length() + 1}, {2, 1}, {text.length() + 1, text.length() + 1}};
        Stream<Arguments> reads = Arrays.stream(ranges).flatMap(range -> Stream.concat(
                Stream.of(call("Unicode.joinerPermitted [" + range[0] + ", " + range[1] + ")",
                                () -> Unicode.joinerPermitted(text, range[0], range[1], 1)),
                        call("Unicode.restrictedCharacter [" + range[0] + ", " + range[1] + ")",
                                () -> UNICODE.restrictedCharacter(text, range[0], range[1], PROFILE)),
                        call("Unicode.restrictionLevel with a profile [" + range[0] + ", " + range[1] + ")",
                                () -> UNICODE.restrictionLevel(text, range[0], range[1], PROFILE)),
                        call("IdentifierProfile.violation [" + range[0] + ", " + range[1] + ")",
                                () -> PROFILE.violation(text, range[0], range[1])),
                        call("IdentifierProfile.identifierEnd [" + range[0] + ", " + range[1] + ")",
                                () -> PROFILE.identifierEnd(text, range[0], range[1])),
                        call("IdentifierParser.parse [" + range[0] + ", " + range[1] + ")",
                                () -> PARSER.parse(text, range[0], range[1])),
                        call("IdentifierParser.tryParse [" + range[0] + ", " + range[1] + ")",
                                () -> PARSER.tryParse(text, range[0], range[1])),
                        call("IdentifierParser.parse with functions [" + range[0] + ", " + range[1] + ")",
                                () -> READER.parse(text, range[0], range[1])),
                        call("IdentifierParser.isValid [" + range[0] + ", " + range[1] + ")",
                                () -> PARSER.isValid(text, range[0], range[1])),
                        call("IdentifierFormat.readIdentifier [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.readIdentifier(text, range[0], range[1])),
                        call("IdentifierFormat.readString [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.readString(text, range[0], range[1])),
                        call("IdentifierFormat.readValue [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.readValue(text, range[0], range[1], AS_IT_IS)),
                        call("IdentifierFormat.tryReadIdentifier [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.tryReadIdentifier(text, range[0], range[1])),
                        call("IdentifierFormat.tryReadString [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.tryReadString(text, range[0], range[1])),
                        call("IdentifierFormat.tryReadValue [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.tryReadValue(text, range[0], range[1], AS_IT_IS)),
                        call("IdentifierFormat.isValid [" + range[0] + ", " + range[1] + ")",
                                () -> FORMAT.isValid(text, range[0], range[1]))),
                Arrays.stream(Normalization.values()).map(form -> call(
                        "Normalization." + form + ".isNormalized [" + range[0] + ", " + range[1] + ")",
                        () -> form.isNormalized(text, range[0], range[1])))));
        Stream<Arguments> levels = Arrays.stream(ranges).flatMap(range -> Stream.concat(
                Stream.of(call("Unicode.scripts [" + range[0] + ", " + range[1] + ")",
                                () -> UNICODE.scripts(text, range[0], range[1])),
                        call("Unicode.restrictionLevel [" + range[0] + ", " + range[1] + ")",
                                () -> UNICODE.restrictionLevel(text, range[0], range[1]))),
                Arrays.stream(RestrictionLevel.values()).flatMap(level -> Stream.of(
                        call("Unicode.admits at " + level + " [" + range[0] + ", " + range[1] + ")",
                                () -> UNICODE.admits(level, text, range[0], range[1], List.of())),
                        call("Unicode.admits with a profile at " + level + " [" + range[0] + ", " + range[1] + ")",
                                () -> UNICODE.admits(level, text, range[0], range[1], PROFILE))))));
        return Stream.of(indices, outsideTheRange, empty, ends, reads, levels).flatMap(s -> s);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("indicesOutOfBounds")
    void anIndexOutOfBoundsIsAnIndexOutOfBoundsException(String method, Executable call) {
        assertThrows(IndexOutOfBoundsException.class, call);
    }

    @Test
    void aJoinerRuleOffAJoinerAnswersFalse() {
        assertTrue(Unicode.joinerPermitted(PERSIAN, 4));
        for (int i = 0; i < PERSIAN.length(); i++) {
            if (i != 4) {
                assertFalse(Unicode.joinerPermitted(PERSIAN, i), "index " + i);
            }
        }
        assertFalse(Unicode.joinerPermitted("abc", 1));
        // Index 2 is the low surrogate of U+1F600.
        assertFalse(Unicode.joinerPermitted("a\uD83D\uDE00", 1));
        assertFalse(Unicode.joinerPermitted("a\uD83D\uDE00", 2));
    }

    /**
     * Each text is not in NFC -- a decomposed letter, marks out of canonical order, conjoining jamo, a lone
     * surrogate -- with a joiner or a contextual code point in it. The answer is unspecified; it is no exception.
     */
    @Test
    void textNotInNfcGetsAnAnswerAndNoException() {
        List<String> texts = List.of("e\u0301\u200Cx", "a\u0301\u0316\u200D", "\u1100\u1161\u200C\u1100\u1161",
                "\u0915\u094D\u200C\u0937\u0301\u0316", "l\u0301\u00B7l", "\u0375\u03B1\u0301", "\uDC00\u200C\uD800",
                "\u30FB\u0301\u30A2", "\u0660\u06F0\u0301", "\u200C", "\u200D\u0301");
        for (String text : texts) {
            for (int i = 0; i < text.length(); i++) {
                int index = i;
                assertDoesNotThrow(() -> Unicode.joinerPermitted(text, index));
            }
        }
    }
}
