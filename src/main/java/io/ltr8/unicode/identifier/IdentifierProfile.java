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

import io.ltr8.unicode.units.CodePoints;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * A UAX #31 identifier profile: which strings are identifiers under one choice of sets and normalization form.
 * A format names with one profile and may let its users declare others -- an API's operation names, a database's
 * column names.
 *
 * <p><b>The shape is UAX #31's R1 default identifier syntax</b>, each set drawn from a Unicode property and
 * adjusted:
 *
 * <pre>
 *   identifier := Start Continue* (Medial Continue+)*
 *   Start      := (start base    ∪ start_add)    − exclude
 *   Continue   := (continue base ∪ continue_add) − exclude
 *   Medial     := medial
 * </pre>
 *
 * with a base of {@code XID_Start}/{@code XID_Continue} ({@link Base#XID}), {@code ID_Start}/{@code ID_Continue}
 * ({@link Base#ID}), their ASCII members ({@link Base#ASCII}) or the empty set ({@link Base#NONE}), and the whole
 * text in the {@link Normalization} form the profile requires. A medial character stands only between two others,
 * and never beside another medial; the set is disjoint from Start and Continue, or the rule could not tell which
 * one a character is using. {@link Unicode#identifierProfile} builds one, each set named, and builds no profile
 * that admits nothing or admits ambiguously ({@link Builder#incoherence}).
 *
 * <p>Everything else follows from the base rather than from a clause of its own -- whitespace, C0/C1 controls,
 * {@code Cf} format characters, emoji and unassigned code points are none of them {@code XID_Continue}.
 *
 * <p><b>Both bases admit ZWNJ and ZWJ</b>, both being {@code XID_Continue} and {@code ID_Continue}.
 * {@code Identifier_Status} refuses both, and every profile carves the exception back through UTS #39
 * §3.1.1.1's contexts ({@link Unicode#joinerPermitted}), which admit a joiner where it has a shaping effect and refuse it
 * where it is invisible: an invisible joiner is as much a spoofing surface in one system's names as in another's.
 *
 * <p><b>The profile judges text already in its {@link Normalization} form.</b> {@link #violation} refuses text
 * not in the form rather than normalising it, so a caller that holds a value puts it into the form first, the stored
 * name equals the compared name, and duplicate detection is string equality. An {@link IdentifierFormat} puts it there
 * and answers it.
 *
 * <p><b>Every check reports a violation rather than throwing one</b>, and returns {@link Optional#empty()}
 * when there is none. That matters twice over. It lets the same check serve a caller that owes a parse error
 * and one that owes a diagnostic, where a signature that threw would force one answer on every caller. And it
 * keeps the check off the allocation budget: {@code Optional.empty()} is a singleton, the sets are built once
 * with the profile, and only the failure path -- which is already building a message -- allocates at all, the JDK's
 * normalizer aside ({@link Normalization#isNormalized(CharSequence, int, int)}).
 *
 * <p>Text is any {@link CharSequence}, whole or as a range {@code [from, to)}, read in place as {@link Unicode} reads
 * it. It must not change during a call.
 */
public final class IdentifierProfile {

    /** The Unicode property a Start or Continue set is drawn from, before its additions and exclusions. */
    public enum Base {
        /** {@code XID_Start} / {@code XID_Continue}: closed under NFKC, UAX #31's recommendation. */
        XID,
        /** {@code ID_Start} / {@code ID_Continue}: XID plus the few characters whose NFKC form is not one. */
        ID,
        /**
         * XID's ASCII members: Start is {@code A-Z a-z}, Continue adds {@code 0-9 _}. The base of a name compared
         * the way ASCII protocols compare theirs -- an HTTP field name, a URI scheme -- which would otherwise list
         * the alphabet in its additions.
         */
        ASCII,
        /** The empty set: the additions are the whole set. */
        NONE
    }

    private final Base startBase;
    private final Base continueBase;
    private final int[] startAdd;
    private final int[] continueAdd;
    private final int[] medial;
    private final int[] exclude;
    private final Normalization normalization;

    private IdentifierProfile(Builder builder) {
        this.startBase = builder.startBase;
        this.continueBase = builder.continueBase;
        this.startAdd = builder.startAdd;
        this.continueAdd = builder.continueAdd;
        this.medial = builder.medial;
        this.exclude = builder.exclude;
        this.normalization = builder.normalization;
    }

    /**
     * A profile's sets and form, each named. It starts as UAX #31's default identifier in NFC -- {@code XID_Start},
     * {@code XID_Continue}, nothing added, excluded or medial -- and a caller states what differs. A set is given
     * as text and read as the code points the text holds: order and repetition mean nothing, and each call adds its
     * characters to the set, so {@code startAdd("_").startAdd("$")} is {@code startAdd("_$")}.
     */
    public static final class Builder {

        private static final int[] EMPTY = {};

        private Base startBase = Base.XID;
        private Base continueBase = Base.XID;
        private int[] startAdd = EMPTY;
        private int[] continueAdd = EMPTY;
        private int[] medial = EMPTY;
        private int[] exclude = EMPTY;
        private Normalization normalization = Normalization.NFC;

        Builder() {
        }

        /** The property both Start and Continue are drawn from. */
        public Builder base(Base base) {
            return startBase(base).continueBase(base);
        }

        public Builder startBase(Base base) {
            this.startBase = Objects.requireNonNull(base, "base");
            return this;
        }

        public Builder continueBase(Base base) {
            this.continueBase = Objects.requireNonNull(base, "base");
            return this;
        }

        /** Adds {@code characters} to those Start holds beside its base. */
        public Builder startAdd(String characters) {
            this.startAdd = union(startAdd, characters);
            return this;
        }

        /** Adds {@code characters} to those Continue holds beside its base. */
        public Builder continueAdd(String characters) {
            this.continueAdd = union(continueAdd, characters);
            return this;
        }

        /** Adds {@code characters} to those that stand only between two others. */
        public Builder medial(String characters) {
            this.medial = union(medial, characters);
            return this;
        }

        /** Adds {@code characters} to those taken out of Start and Continue, whichever base or addition holds them. */
        public Builder exclude(String characters) {
            this.exclude = union(exclude, characters);
            return this;
        }

        /** The form the whole text must be in. */
        public Builder normalization(Normalization normalization) {
            this.normalization = Objects.requireNonNull(normalization, "normalization");
            return this;
        }

        /**
         * The profile, which is coherent.
         *
         * @throws IllegalArgumentException if the profile is incoherent ({@link #incoherence}), its message
         *                                  carrying each violation's
         */
        public IdentifierProfile build() {
            IdentifierProfile profile = new IdentifierProfile(this);
            List<Violation> problems = profile.problems();
            if (!problems.isEmpty()) {
                throw new IllegalArgumentException("an incoherent identifier profile: "
                        + String.join("; ", problems.stream().map(Violation::message).toList()));
            }
            return profile;
        }

        /**
         * What makes the profile admit no identifier, or admit one ambiguously: empty when there is nothing, and
         * {@link #build} refuses a profile with any. The rule of each is one of three, and no other. A Start set
         * left empty admits nothing at all ({@link Violation.Rule#EMPTY_START_SET EMPTY_START_SET}); a medial
         * character that is also Start or Continue could be read as either, which the grammar's placement rule
         * cannot decide ({@link Violation.Rule#MEDIAL_ALSO_START_OR_CONTINUE MEDIAL_ALSO_START_OR_CONTINUE}); an
         * addition that renders as nothing, or as a character it is not, would let two names that read the same
         * both be names ({@link Violation.Rule#INVISIBLE_ADDITION INVISIBLE_ADDITION}). None has an index, there
         * being no text, and the two about a character name its code point. For a caller that reports the
         * problems to an author of its own.
         */
        public List<Violation> incoherence() {
            return new IdentifierProfile(this).problems();
        }
    }

    public Base startBase() {
        return startBase;
    }

    public Base continueBase() {
        return continueBase;
    }

    /** The characters Start holds beside its base, in code point order; so with each set below. */
    public String startAdd() {
        return text(startAdd);
    }

    public String continueAdd() {
        return text(continueAdd);
    }

    public String medial() {
        return text(medial);
    }

    public String exclude() {
        return text(exclude);
    }

    public Normalization normalization() {
        return normalization;
    }

    /**
     * This profile over {@code text}: the violation, or empty if {@code text} is an identifier under it. The rule
     * is one of seven, and no other. The text is judged whole before any character of it is, and those two
     * refusals have no place: {@link Violation.Rule#EMPTY EMPTY}, then
     * {@link Violation.Rule#NOT_NORMALIZED NOT_NORMALIZED}. The rest is the first character out of place, from the
     * left: {@link Violation.Rule#NOT_START_CHARACTER NOT_START_CHARACTER} at the first character, then
     * {@link Violation.Rule#JOINER_OUT_OF_CONTEXT JOINER_OUT_OF_CONTEXT},
     * {@link Violation.Rule#MEDIAL_AFTER_MEDIAL MEDIAL_AFTER_MEDIAL} or
     * {@link Violation.Rule#NOT_IDENTIFIER_CHARACTER NOT_IDENTIFIER_CHARACTER} at a later one, and
     * {@link Violation.Rule#MEDIAL_AT_END MEDIAL_AT_END} at the last.
     */
    public Optional<Violation> violation(CharSequence text) {
        return violation(text, 0, text.length());
    }

    /**
     * This profile over {@code text[from, to)}, judged as {@link #violation(CharSequence)} judges the text the range
     * holds: nothing outside it is read, a joiner's context included. A violation's index is into {@code text}. The range
     * is copied only where the profile's form can be told only by the JDK
     * ({@link Normalization#isNormalized(CharSequence, int, int)}).
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public Optional<Violation> violation(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        if (from == to) {
            return Optional.of(new Violation(Violation.Rule.EMPTY, -1, -1,
                    "the text " + explain(Violation.Rule.EMPTY, -1)));
        }
        // Before anything else: UTS #39 §3.1.1.1's global conditions include NFC, and Unicode.joinerPermitted is
        // written to that assumption rather than re-checking it per joiner.
        if (!normalization.isNormalized(text, from, to)) {
            return Optional.of(new Violation(Violation.Rule.NOT_NORMALIZED, -1, -1,
                    "the text " + explain(Violation.Rule.NOT_NORMALIZED, -1)));
        }
        Misplaced found = misplaced(text, from, to);
        if (found == null) {
            return Optional.empty();
        }
        return at(found.rule, found.codePoint, found.index);
    }

    /** The rule a text in the profile's form breaks, with the character that breaks it, or -1 where the text is empty. */
    record Misplaced(Violation.Rule rule, int index, int codePoint) {
    }

    /**
     * What {@code text[from, to)} breaks, or null where it is an identifier. The text is in this profile's form, which is
     * not checked: {@link IdentifierFormat} puts it there. No message is worded, so that a caller who needs none copies
     * nothing. An empty text is refused at {@code from}.
     */
    Misplaced misplaced(CharSequence text, int from, int to) {
        if (from == to) {
            return new Misplaced(Violation.Rule.EMPTY, from, -1);
        }
        int first = TextRange.codePointAt(text, from, to);
        if (!isStart(first)) {
            return new Misplaced(Violation.Rule.NOT_START_CHARACTER, from, first);
        }
        boolean afterMedial = false;
        for (int i = from + Character.charCount(first); i < to; ) {
            int cp = TextRange.codePointAt(text, i, to);
            if (isContinue(cp)) {
                if ((cp == Unicode.ZWNJ || cp == Unicode.ZWJ) && !JoiningControls.permitted(text, from, to, i)) {
                    return new Misplaced(Violation.Rule.JOINER_OUT_OF_CONTEXT, i, cp);
                }
                afterMedial = false;
            } else if (contains(medial, cp)) {
                if (afterMedial) {
                    return new Misplaced(Violation.Rule.MEDIAL_AFTER_MEDIAL, i, cp);
                }
                afterMedial = true;
            } else {
                return new Misplaced(Violation.Rule.NOT_IDENTIFIER_CHARACTER, i, cp);
            }
            i += Character.charCount(cp);
        }
        if (afterMedial) {
            int last = TextRange.codePointBefore(text, from, to);
            return new Misplaced(Violation.Rule.MEDIAL_AT_END, to - Character.charCount(last), last);
        }
        return null;
    }

    /**
     * Why this profile refuses under {@code rule}, in English for a person: a predicate on the character refused, such as
     * {@code "cannot start an identifier -- an identifier never begins with a digit or a sign"}, or for
     * {@link Violation.Rule#EMPTY EMPTY} and {@link Violation.Rule#NOT_NORMALIZED NOT_NORMALIZED}, which refuse a text
     * and no character of it, a predicate on the text. It is what this library's own messages say after their subject,
     * for a caller that words a refusal with a subject of its own, the text quoted, say. It names this profile's own
     * characters, and never one of a text.
     *
     * <p>{@code codePoint} is the character refused, or -1 where there is none. It chooses the reason that
     * {@link Violation.Rule#NOT_START_CHARACTER NOT_START_CHARACTER} gives, which is that this profile excludes it, that
     * no identifier begins with a digit or a sign, or which characters the profile starts a name with; no other rule
     * reads it. Its words may change, and it is not a format to parse.
     *
     * @throws NullPointerException if {@code rule} is null
     */
    public String explain(Violation.Rule rule, int codePoint) {
        return switch (Objects.requireNonNull(rule, "rule")) {
            case EMPTY -> "is empty, and an identifier may not be";
            case NOT_NORMALIZED -> "is not in " + normalization + " form";
            case NOT_START_CHARACTER -> predicate(rule) + whyNotStart(codePoint);
            default -> predicate(rule);
        };
    }

    /**
     * What a refusal says of the character refused under {@code rule}, which is the same in every profile: so
     * {@link IdentifierFormat.ReadRefusal#detail}, which has no profile, words a refusal as {@link #explain} does, but
     * for its reason.
     */
    static String predicate(Violation.Rule rule) {
        return switch (rule) {
            case NOT_START_CHARACTER -> "cannot start an identifier";
            case JOINER_OUT_OF_CONTEXT -> "is a join control outside the contexts UTS #39 §3.1.1.1 permits -- it has no "
                    + "shaping effect here, so it is invisible";
            case MEDIAL_AFTER_MEDIAL -> "follows another medial character";
            case NOT_IDENTIFIER_CHARACTER -> "cannot appear in an identifier";
            case MEDIAL_AT_END -> "is a medial character and cannot end an identifier";
            case RESTRICTED_CHARACTER -> "is Identifier_Status=Restricted (UTS #39)";
            default -> "is refused as " + rule;
        };
    }

    /**
     * Where the longest run of {@code text} that starts at {@code from} and has an identifier's shape ends,
     * {@code Start Continue* (Medial Continue+)*}, or {@code from} where no Start character stands: for a tokenizer,
     * which reads a name from {@code from} to the index returned. A medial character is part of the run only where
     * a Continue character follows it. The shape is all this judges; {@link #violation} judges the form and the
     * joiner contexts of the text it found. Allocates nothing.
     *
     * @throws IndexOutOfBoundsException if {@code from} is negative or beyond the text's length
     */
    public int identifierEnd(CharSequence text, int from) {
        return identifierEnd(text, from, text.length());
    }

    /**
     * Where the run that starts at {@code from} ends, as {@link #identifierEnd(CharSequence, int)} finds it in text that
     * ends at {@code to}: nothing from {@code to} on is read, and the answer is never beyond it.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public int identifierEnd(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        if (from == to) {
            return from;
        }
        int cp = TextRange.codePointAt(text, from, to);
        if (!isStart(cp)) {
            return from;
        }
        int end = from + Character.charCount(cp);
        for (int i = end; i < to; ) {
            cp = TextRange.codePointAt(text, i, to);
            int next = i + Character.charCount(cp);
            if (isContinue(cp)) {
                end = next;
            } else if (!contains(medial, cp) || next == to || !isContinue(TextRange.codePointAt(text, next, to))) {
                break;
            }
            i = next;
        }
        return end;
    }

    private List<Violation> problems() {
        List<Violation> problems = new ArrayList<>();
        if (startIsEmpty()) {
            problems.add(new Violation(Violation.Rule.EMPTY_START_SET, -1, -1,
                    "the Start set is empty, so no text is an identifier"));
        }
        for (int cp : medial) {
            if (isStart(cp) || isContinue(cp)) {
                problems.add(new Violation(Violation.Rule.MEDIAL_ALSO_START_OR_CONTINUE, -1, cp,
                        CodePoints.name(cp) + " is medial and also Start or Continue"));
            }
        }
        for (int[] added : new int[][] {startAdd, continueAdd, medial}) {
            for (int cp : added) {
                invisible(cp).ifPresent(why -> problems.add(new Violation(Violation.Rule.INVISIBLE_ADDITION, -1, cp,
                        CodePoints.name(cp) + " is " + why + ", which a profile may not add: a name holding it reads "
                                + "as one without it, so no name rule could tell the two apart")));
            }
        }
        return List.copyOf(problems);
    }

    /**
     * Whether no code point is Start, the exclusions having taken every addition and every member of the base. A
     * base that keeps a member answers at the first one, which for a property is among the ASCII letters, so only
     * a profile that excludes them looks further.
     */
    private boolean startIsEmpty() {
        for (int cp : startAdd) {
            if (!contains(exclude, cp)) {
                return false;
            }
        }
        int end = switch (startBase) {
            case NONE -> 0;
            case ASCII -> 0x80;
            case XID, ID -> Character.MAX_CODE_POINT + 1;
        };
        for (int cp = 0; cp < end; cp++) {
            if (isStart(cp)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The floor a profile's additions cannot lift: a character that renders as nothing, or as a character it is
     * not. {@link #restrictedCharacter} counts an added character as the profile's own, so without this an
     * addition would carry a soft hyphen or a bidi override into names past every UTS #39 rule -- {@code
     * pass\u00ADword} beside {@code password}, under the strictest policy. Default_Ignorable_Code_Point covers
     * Bidi_Control and the format characters that matter; a control and a space other than U+0020 are the rest
     * (U+0020 itself stays: a profile may make it medial, for names of several words).
     */
    private static Optional<String> invisible(int cp) {
        if (NfkcCasefold.isDefaultIgnorable(cp)) {
            return Optional.of("Default_Ignorable_Code_Point");
        }
        if (Character.getType(cp) == Character.CONTROL) {
            return Optional.of("a control character");
        }
        if (cp != ' ' && Unicode.isWhitespace(cp)) {
            return Optional.of("a space other than U+0020");
        }
        return Optional.empty();
    }

    /**
     * Why {@code cp} is not Start, in this profile's own terms: a profile with additions or no base names its
     * Start set, since a reason given for the property alone would describe some other profile's names.
     */
    private String whyNotStart(int cp) {
        if (contains(exclude, cp)) {
            return " -- this profile excludes it";
        }
        if ((startBase == Base.XID || startBase == Base.ID) && startAdd.length == 0) {
            return Character.isDigit(cp) || cp == '-' || cp == '+' || cp == '.'
                    ? " -- an identifier never begins with a digit or a sign" : "";
        }
        String added = text(Arrays.stream(startAdd).filter(add -> !contains(exclude, add)).toArray());
        String base = switch (startBase) {
            case XID -> "XID_Start";
            case ID -> "ID_Start";
            case ASCII -> "the ASCII letters";
            case NONE -> "";
        };
        if (added.isEmpty() && base.isEmpty()) {
            return " -- its Start set is empty";
        }
        return " -- its Start characters are " + (added.isEmpty() ? base
                : base.isEmpty() ? "'" + added + "'" : base + " and '" + added + "'");
    }

    /**
     * Whether {@code codePoint} may stand somewhere in a name under this profile: it is {@link #isStart Start},
     * {@link #isContinue Continue} or {@link #isMedial medial}. False for an {@code int} that is no code point.
     */
    public boolean isIdentifierCharacter(int codePoint) {
        return isStart(codePoint) || isContinue(codePoint) || isMedial(codePoint);
    }

    /**
     * Whether {@code codePoint} is in this profile's Start set: its base's or added, and not excluded. False for an
     * {@code int} that is no code point.
     *
     * <p>This and {@link #isContinue} and {@link #isMedial} are the profile's character classes, for a caller that
     * scans longer text for where an identifier ends. They are not the whole judgement: {@link #violation} also
     * requires the text in the profile's form, a joiner in one of its contexts, and a medial character between two
     * others and never beside another medial, so a text whose every character is in a class may still be refused.
     */
    public boolean isStart(int codePoint) {
        return (inBase(startBase, codePoint, true) || contains(startAdd, codePoint)) && !contains(exclude, codePoint);
    }

    /**
     * Whether {@code codePoint} is in this profile's Continue set: its base's or added, and not excluded. False for
     * an {@code int} that is no code point.
     */
    public boolean isContinue(int codePoint) {
        return (inBase(continueBase, codePoint, false) || contains(continueAdd, codePoint))
                && !contains(exclude, codePoint);
    }

    /**
     * Whether {@code codePoint} is one of this profile's medial characters, which are neither Start nor Continue.
     * False for an {@code int} that is no code point.
     */
    public boolean isMedial(int codePoint) {
        return contains(medial, codePoint);
    }

    private static boolean inBase(Base base, int cp, boolean start) {
        return switch (base) {
            case XID -> start ? Unicode.isXidStart(cp) : Unicode.isXidContinue(cp);
            case ID -> start ? Unicode.isIdStart(cp) : Unicode.isIdContinue(cp);
            case ASCII -> cp < 0x80 && (start ? Unicode.isXidStart(cp) : Unicode.isXidContinue(cp));
            case NONE -> false;
        };
    }

    private static boolean contains(int[] set, int cp) {
        return set.length != 0 && Arrays.binarySearch(set, cp) >= 0;
    }

    /** A new array each time: a profile built earlier holds the builder's arrays and must not see a later call. */
    private static int[] union(int[] set, String text) {
        return IntStream.concat(Arrays.stream(set), text.codePoints()).sorted().distinct().toArray();
    }

    private static String text(int[] codePoints) {
        return new String(codePoints, 0, codePoints.length);
    }

    /** Two profiles are equal when they admit by the same sets and form, however the sets were spelled. */
    @Override
    public boolean equals(Object other) {
        return other instanceof IdentifierProfile that && startBase == that.startBase
                && continueBase == that.continueBase
                && Arrays.equals(startAdd, that.startAdd) && Arrays.equals(continueAdd, that.continueAdd)
                && Arrays.equals(medial, that.medial) && Arrays.equals(exclude, that.exclude)
                && normalization == that.normalization;
    }

    @Override
    public int hashCode() {
        int hash = 31 * startBase.hashCode() + continueBase.hashCode();
        hash = 31 * hash + Arrays.hashCode(startAdd);
        hash = 31 * hash + Arrays.hashCode(continueAdd);
        hash = 31 * hash + Arrays.hashCode(medial);
        hash = 31 * hash + Arrays.hashCode(exclude);
        return 31 * hash + normalization.hashCode();
    }

    /** Each set as its characters, one outside printable ASCII as {@code U+XXXX}: most a profile adds are not. */
    @Override
    public String toString() {
        return "IdentifierProfile[startBase=" + startBase + ", startAdd=" + shown(startAdd) + ", continueBase="
                + continueBase + ", continueAdd=" + shown(continueAdd) + ", medial=" + shown(medial) + ", exclude="
                + shown(exclude) + ", normalization=" + normalization + "]";
    }

    private static String shown(int[] set) {
        StringBuilder out = new StringBuilder("{");
        for (int cp : set) {
            if (out.length() > 1) {
                out.append(' ');
            }
            if (cp > 0x20 && cp < 0x7F) {
                out.appendCodePoint(cp);
            } else {
                out.append(CodePoints.name(cp));
            }
        }
        return out.append('}').toString();
    }

    /**
     * {@link Unicode#restrictedCharacter}, which reads this profile's additions.
     *
     * <p>Every character of the name must be {@code Identifier_Status=Allowed} (UTS #39 §3.1), but some are the
     * grammar's rather than this rule's, though the table may restrict them. A character this profile adds --
     * {@code start_add}, {@code continue_add} or {@code medial} -- is the profile's own extension: a profile that
     * admits {@code $} has decided {@code $} belongs in its names. ZWNJ and ZWJ are
     * {@code Identifier_Status=Restricted}, and UTS #39 §3.1.1.1's contexts make their admission a question of
     * <em>form</em> and so {@link #violation}'s: a joiner outside those contexts is not an identifier at all,
     * where a restricted character makes an identifier a caller may decline.
     */
    Optional<Violation> restrictedCharacter(CharSequence text, int from, int to, Unicode unicode) {
        int i = restrictedIndex(text, from, to, unicode);
        return i < 0
                ? Optional.empty()
                : at(Violation.Rule.RESTRICTED_CHARACTER, TextRange.codePointAt(text, i, to), i);
    }

    /** The index of the first restricted character of {@code text[from, to)}, or -1. */
    int restrictedIndex(CharSequence text, int from, int to, Unicode unicode) {
        for (int i = from; i < to; ) {
            int cp = TextRange.codePointAt(text, i, to);
            if (cp != Unicode.ZWNJ && cp != Unicode.ZWJ && !unicode.isIdentifierAllowed(cp) && !adds(cp)) {
                return i;
            }
            i += Character.charCount(cp);
        }
        return -1;
    }

    /** Whether {@code codePoint} is one this profile adds: in {@link #startAdd}, {@link #continueAdd} or {@link #medial}. */
    public boolean adds(int codePoint) {
        return contains(startAdd, codePoint) || contains(continueAdd, codePoint) || contains(medial, codePoint);
    }

    /** The code point is the violation's to carry, and its message's only by index: a message is safe to log. */
    private Optional<Violation> at(Violation.Rule rule, int cp, int index) {
        return Optional.of(new Violation(rule, index, cp, "the character at index " + index + " " + explain(rule, cp)));
    }
}
