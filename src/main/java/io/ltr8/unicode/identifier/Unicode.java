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

import io.ltr8.unicode.identifier.data.ConfusableTable;
import io.ltr8.unicode.identifier.data.RangeTable;
import io.ltr8.unicode.identifier.data.ScriptExtensionTable;
import io.ltr8.unicode.identifier.data.ScriptExtensionTables;
import io.ltr8.unicode.identifier.data.Uts39Tables;

import java.lang.Character.UnicodeScript;
import java.text.Normalizer;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * The way into this library, which is this class's methods, the values they return and the enums those take. A
 * static method needs no Unicode version; an instance is one, for what reads a version's tables.
 *
 * <p>An instance is the Unicode version three data files answer from: UTS #39's {@code IdentifierStatus.txt}
 * ({@link #isIdentifierAllowed}) and {@code confusables.txt} ({@link #skeleton}), and {@code ScriptExtensions.txt}
 * ({@link #scriptExtensions}). All three change between versions for characters that already existed, so this
 * library carries them for every {@link UnicodeVersion}, and a caller configures the version once, in this object,
 * and asks it whatever reads the three tables ({@link #confusable}, {@link #confusableScope}, {@link #firstCollision},
 * {@link #restrictedCharacter}, {@link #admits}, {@link #restrictionLevel}, {@link #scripts}).
 *
 * <p>{@link #runtime()} is the version of the running JDK's character data, and the one to use unless a caller has a
 * reason to pin one. {@link #ofVersion} forces a version, and <b>a forced version changes these three tables and the
 * rules a skeleton and a restriction level apply, and nothing else</b>: a rule is its version's, as the tables are
 * -- whether a skeleton removes the default ignorable code points, the writing systems UTS #39 §5.1 augments a
 * script set with, and the Recommended scripts of UAX #31 Table 5 that Moderately Restrictive reads. Every property
 * this library reads from the JDK -- General_Category, Script, the identifier properties and normalization -- stays
 * the JDK's whatever the version here, so a forced version answers as that version does only for text whose every
 * character both it and the JDK assign.
 *
 * <p>The static methods are the properties and mappings of the running JDK's character data: the JDK's own, exact
 * where its own are not, and the properties it lacks, carried here; no version here changes them.
 *
 * <p><b>Text is any {@link CharSequence}.</b> A method that judges text takes it whole or as a range
 * {@code [from, to)}, reads it in place, by index and nowhere outside the range, and copies it only to word a
 * {@link Violation}; an index passed or answered is into the sequence passed. A range that cuts a surrogate pair holds
 * the half within it, as the substring would. A method that answers a text takes a whole sequence, and copies one that
 * is not a {@code String} into one. The sequence must not change during a call, and nothing retains it after the call
 * returns.
 *
 * <p>There is one instance per version, immutable and safe to share between threads.
 */
public final class Unicode {

    /** U+200C ZERO WIDTH NON-JOINER. */
    public static final int ZWNJ = 0x200C;

    /** U+200D ZERO WIDTH JOINER. */
    public static final int ZWJ = 0x200D;

    private static final AtomicReferenceArray<Unicode> INSTANCES =
            new AtomicReferenceArray<>(UnicodeVersion.values().length);

    private static final UnicodeVersion NEWEST = UnicodeVersion.values()[UnicodeVersion.values().length - 1];

    private final UnicodeVersion version;
    private final RangeTable allowed;
    private final ConfusableTable confusables;
    private final boolean skeletonRemovesIgnorables;
    private final ScriptExtensionTable scriptExtensions;
    private final ScriptResolution resolution;

    private Unicode(UnicodeVersion version) {
        this.version = version;
        this.allowed = Uts39Tables.allowed(version);
        this.confusables = Uts39Tables.confusables(version);
        this.skeletonRemovesIgnorables = skeletonRemovesIgnorables(version);
        this.scriptExtensions = ScriptExtensionTables.of(version);
        this.resolution = new ScriptResolution(version, scriptExtensions);
    }

    /**
     * The version of the running JDK's character data. The JDK states no Unicode version, and no one code point
     * proves it, since an update release may carry a character of a later version; so the first call compares the
     * JDK's General_Category at every code point with each carried version's, which costs a few milliseconds once.
     *
     * <p>A JDK that matches no carried version exactly -- one newer than every table, or one with a character
     * backported -- gets the newest version all of whose newly assigned code points it assigns, or the oldest if
     * there is none, and one warning through {@link System.Logger} naming the version used and saying how to force
     * another.
     */
    public static Unicode runtime() {
        return Detected.INSTANCE;
    }

    /** {@code version}'s tables, whatever the JDK's character data; always the same instance for a version. */
    public static Unicode ofVersion(UnicodeVersion version) {
        int index = version.ordinal();
        Unicode instance = INSTANCES.get(index);
        if (instance == null) {
            // A race builds a second instance over the same holder classes, which the JVM initialises once; the
            // first one stored is the one every caller gets.
            INSTANCES.compareAndSet(index, null, new Unicode(version));
            instance = INSTANCES.get(index);
        }
        return instance;
    }

    /**
     * The newest version this library carries, forced as {@link #ofVersion} forces one: the same tables and rules
     * on every Java, which change with a release of this library and not with the JDK. It is newer than most JDKs'
     * own, and a character the JDK does not assign is judged as {@link #ofVersion} says.
     */
    public static Unicode latest() {
        return ofVersion(NEWEST);
    }

    /**
     * {@code text} in Normalization Form C (UAX #15): {@code text} itself when it already is, which costs no
     * allocation for a {@code String} with no character at or above U+0300.
     */
    public static String nfc(CharSequence text) {
        return Nfc.of(text.toString());
    }

    /**
     * {@code text} in Normalization Form KC (UAX #15), its compatibility variants folded to their ordinary forms:
     * {@code text} itself when it already is.
     */
    public static String nfkc(CharSequence text) {
        return Normalization.NFKC.apply(text.toString());
    }

    /**
     * {@code toNFKC_Casefold(NFD(text))} (The Unicode Standard §3.13), the form UAX #31 §5 gives identifiers
     * compared without case: {@code text} itself when it is folded already. Two texts are an identifier caseless
     * match (D147) exactly when this is equal for both, so canonically equivalent spellings fold to one string
     * whatever form they arrive in.
     */
    public static String nfkcCasefold(CharSequence text) {
        return NfkcCasefold.apply(text.toString());
    }

    /**
     * Whether {@code codePoint} is {@code XID_Start} (UAX #31). {@link Character#isUnicodeIdentifierStart} is
     * {@code ID_Start}, which admits characters whose NFKC form is no identifier.
     */
    public static boolean isXidStart(int codePoint) {
        return Xid.isStart(codePoint);
    }

    /**
     * Whether {@code codePoint} is {@code XID_Continue} (UAX #31), U+200C and U+200D included. They are members of
     * the property from Unicode 15.1 and are answered as members on a JDK of Unicode 15.0 too, the one answer here
     * that is not the JDK's version's, so that a joiner is judged alike on every Java. Whether a profile admits them
     * is that profile's decision ({@link #joinerPermitted}).
     * {@link Character#isUnicodeIdentifierPart} is not this property: it adds every format character and control.
     */
    public static boolean isXidContinue(int codePoint) {
        return Xid.isContinue(codePoint);
    }

    /**
     * Whether {@code codePoint} is {@code ID_Start} (UAX #31): {@link Character#isUnicodeIdentifierStart} less
     * U+2E2F VERTICAL TILDE, which the JDK keeps for compatibility and the property does not hold.
     */
    public static boolean isIdStart(int codePoint) {
        return Xid.isIdStart(codePoint);
    }

    /**
     * Whether {@code codePoint} is {@code ID_Continue} (UAX #31): {@link Character#isUnicodeIdentifierPart} less
     * the format characters and controls it adds and U+2E2F VERTICAL TILDE, U+200C and U+200D kept, on every JDK
     * as {@link #isXidContinue} states.
     */
    public static boolean isIdContinue(int codePoint) {
        return Xid.isIdContinue(codePoint);
    }

    /**
     * Whether {@code codePoint} is {@code Default_Ignorable_Code_Point} ({@code DerivedCoreProperties.txt}): a
     * character rendered as nothing where it is not supported -- a soft hyphen, a joiner, a bidi control, a
     * variation selector -- so that text holding one can read as the text without it. {@link java.lang.Character}
     * has no such property; {@link Character#isIdentifierIgnorable} is another set, which holds the controls and
     * every {@code Cf} and lacks the variation selectors and the Hangul fillers.
     */
    public static boolean isDefaultIgnorable(int codePoint) {
        return NfkcCasefold.isDefaultIgnorable(codePoint);
    }

    /**
     * Whether {@code codePoint} is {@code White_Space} ({@code PropList.txt}), the twenty-five characters Unicode
     * counts as space, the no-break spaces among them. {@link Character#isWhitespace} is not this property: it
     * leaves out U+0085 and the no-break spaces U+00A0, U+2007 and U+202F, and adds the four separators
     * U+001C..001F. The JDK answers the property only in a regular expression, {@code \p{IsWhite_Space}}.
     */
    public static boolean isWhitespace(int codePoint) {
        return (codePoint >= 0x0009 && codePoint <= 0x000D) || codePoint == 0x0020 || codePoint == 0x0085
                || codePoint == 0x00A0 || codePoint == 0x1680 || (codePoint >= 0x2000 && codePoint <= 0x200A)
                || codePoint == 0x2028 || codePoint == 0x2029 || codePoint == 0x202F || codePoint == 0x205F
                || codePoint == 0x3000;
    }

    /**
     * Whether {@code codePoint} is {@code Pattern_White_Space} ({@code PropList.txt}), the eleven characters a
     * syntax following UAX #31 R3 reads as space between tokens: U+0009..000D, U+0020, U+0085, U+200E LEFT-TO-RIGHT
     * MARK, U+200F RIGHT-TO-LEFT MARK, U+2028 and U+2029. Unicode's stability policy makes the set immutable, so
     * every version answers alike. The JDK has no such property.
     */
    public static boolean isPatternWhitespace(int codePoint) {
        return switch (codePoint) {
            case 0x0009, 0x000A, 0x000B, 0x000C, 0x000D, 0x0020, 0x0085, 0x200E, 0x200F, 0x2028, 0x2029 -> true;
            default -> false;
        };
    }

    /**
     * {@code codePoint}'s Joining_Type ({@code ArabicShaping.txt}): how it joins its neighbours in a cursive script,
     * which a rule about a joiner's context reads. A code point the file does not list is {@code TRANSPARENT} where
     * it is a nonspacing mark, an enclosing mark or a format character, and {@code NON_JOINING} otherwise, as is an
     * {@code int} that is no code point. The JDK has no such property.
     */
    public static JoiningType joiningType(int codePoint) {
        return JoiningControls.joiningType(codePoint);
    }

    /**
     * Whether {@code codePoint} is a virama, {@code Canonical_Combining_Class=9}: the sign that joins the consonants
     * of an Indic conjunct, after which a joiner shapes text. The JDK does not answer a combining class.
     */
    public static boolean isVirama(int codePoint) {
        return JoiningControls.isVirama(codePoint);
    }

    /**
     * Whether the ZWNJ or ZWJ at {@code index} in {@code text} stands in one of the three contexts UTS #39
     * §3.1.1.1 permits it in: where it has a shaping effect -- ZWNJ breaking a cursive connection, either joiner in
     * an Indic conjunct -- rather than being invisible. Each context must lie in one script, Common and Inherited
     * aside. {@code index} counts UTF-16 units, and a code point there other than a joiner is not permitted.
     * {@code text} must be in NFC, which this does not check: on other text the answer is unspecified, and it is
     * never an exception.
     *
     * @throws IndexOutOfBoundsException if {@code index} is not an index of {@code text}
     */
    public static boolean joinerPermitted(CharSequence text, int index) {
        return joinerPermitted(text, 0, text.length(), index);
    }

    /**
     * Whether the ZWNJ or ZWJ at {@code index} stands in a context that permits it within {@code text[from, to)}, as
     * {@link #joinerPermitted(CharSequence, int)} judges the text the range holds: a character outside the range is in
     * no context and is not read. {@code index} is into {@code text}. Allocates nothing.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}, or {@code index} is not
     *         in it
     */
    public static boolean joinerPermitted(CharSequence text, int from, int to, int index) {
        Objects.checkFromToIndex(from, to, text.length());
        if (index < from || index >= to) {
            throw new IndexOutOfBoundsException("index " + index + " is not in [" + from + ", " + to + ")");
        }
        return JoiningControls.permitted(text, from, to, index);
    }

    /**
     * Where the first run of more than 30 marks in the whole of {@code text} begins, or -1, as
     * {@link #longRunOfMarks(CharSequence, int, int)} finds it.
     */
    public static int longRunOfMarks(CharSequence text) {
        return longRunOfMarks(text, 0, text.length());
    }

    /**
     * Where the first run of more than 30 marks in {@code text[from, to)} begins, as an index into {@code text}, or -1
     * where there is none. The 30 is that of UAX #15's Stream-Safe Text Format, counted in the text as written, with no
     * form applied and nothing decomposed. A character whose General_Category is a mark, {@code Mn}, {@code Mc} or
     * {@code Me}, counts one, whatever its combining class, and so do U+FF9E and U+FF9F, letters that NFKC makes marks. A
     * {@link #isDefaultIgnorable default ignorable} code point that is no mark neither counts nor ends a run, since
     * {@link Normalization#NFKC_CASEFOLD} removes it and joins the runs on its two sides. Anything else ends the run, a
     * lone surrogate among them. The index is of the run's first mark.
     *
     * <p>Putting a run of marks in order takes a time that grows with the square of the run in the JDK's normalizer. A
     * caller that puts text of no bounded length in a form may ask this first, and refuse text that has such a run.
     * Nothing else here asks it: a form, a violation and a parser answer a long run as they answer a short one. It reads
     * each character once, in place, and allocates nothing. General_Category is the JDK's.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public static int longRunOfMarks(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        return MarksInARow.longRun(text, from, to);
    }

    /**
     * A builder of an {@link IdentifierProfile}, which starts as UAX #31's default identifier in NFC. Static, since
     * a profile reads the JDK's identifier properties and holds no version.
     */
    public static IdentifierProfile.Builder identifierProfile() {
        return new IdentifierProfile.Builder();
    }

    /** The version this answers from. */
    public UnicodeVersion version() {
        return version;
    }

    /**
     * Whether {@code codePoint} is {@code Identifier_Status=Allowed} (UTS #39 §3.1), the General Security Profile:
     * {@code XID_Continue} less the characters UTS #39 calls Obsolete, Technical, Limited_Use and Exclusion. It is
     * per character, with no cross-script judgement, so it refuses no ordinary mixed-script name. ZWNJ and ZWJ are
     * Restricted; {@link #joinerPermitted} admits them where they shape text. An {@code int} that is no code point
     * is not Allowed.
     */
    public boolean isIdentifierAllowed(int codePoint) {
        return allowed.contains(codePoint);
    }

    /**
     * The skeleton of {@code text} (UTS #39 §4): {@code text} in NFD, its default ignorable code points removed,
     * each code point left replaced by its mapping, and NFD again. The removal is the version's rule, as the mapping
     * is its table: UTS #39 has it from Unicode 15.1, so a soft hyphen or a joiner in a name makes no difference to
     * its skeleton from that version, and at 15.0 stays in it. Two strings are confusable exactly when their
     * skeletons are equal; the value itself means nothing and is not for display. It is a relation, so it says
     * nothing about one string alone: {@link ConfusableScope} applies it to a set. It folds no case, {@code PayPal}
     * and {@code paypal} having different skeletons: names compared without regard to case are folded first
     * ({@link Normalization#NFKC_CASEFOLD}).
     *
     * <p>From Unicode 16.0 UTS #39 names this operation {@code internalSkeleton}, and its {@code skeleton} first
     * reorders the text as the Bidirectional Algorithm displays it, which this does not: it reads text in the order
     * it is stored.
     */
    public String skeleton(CharSequence text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        // Scanned before it is built, because most names map nothing and the ones that do are the minority
        // this exists for. A name with no confusable or ignorable character is its own decomposition, and NFD is
        // idempotent, so returning it is the same answer without a builder, a second normalisation or the
        // stream and capturing lambda a forEach over codePoints() costs. A caller judging every name of every
        // record it reads pays this per name, which is where that adds up.
        int first = -1;
        for (int i = 0; i < decomposed.length(); ) {
            int cp = decomposed.codePointAt(i);
            if (confusables.mapping(cp) != null || removedFromSkeleton(cp)) {
                first = i;
                break;
            }
            i += Character.charCount(cp);
        }
        if (first < 0) {
            return decomposed;
        }
        StringBuilder mapped = new StringBuilder(decomposed.length() + 8);
        mapped.append(decomposed, 0, first);
        for (int i = first; i < decomposed.length(); ) {
            int cp = decomposed.codePointAt(i);
            i += Character.charCount(cp);
            // Before the mapping, as UTS #39 orders the steps: an ignorable character the table maps is removed.
            if (removedFromSkeleton(cp)) {
                continue;
            }
            String replacement = confusables.mapping(cp);
            if (replacement == null) {
                mapped.appendCodePoint(cp);
            } else {
                mapped.append(replacement);
            }
        }
        return Normalizer.normalize(mapped, Normalizer.Form.NFD);
    }

    private boolean removedFromSkeleton(int cp) {
        return skeletonRemovesIgnorables && NfkcCasefold.isDefaultIgnorable(cp);
    }

    /**
     * Whether the skeleton removes Default_Ignorable_Code_Point. UTS #39 Revision 28, for Unicode 15.1, adds the
     * step between the first NFD and the mapping; Revision 26, for 15.0, has NFD, the mapping and NFD alone.
     */
    private static boolean skeletonRemovesIgnorables(UnicodeVersion version) {
        return switch (version) {
            case V15_0 -> false;
            case V15_1, V16_0, V17_0, V18_0 -> true;
        };
    }

    /**
     * Whether {@code first} and {@code second} read alike under this version's {@code confusables.txt}: their
     * skeletons are equal and the strings differ. UTS #39 \u00A74's definition, taken literally, makes every string
     * confusable with itself; here a string is not, as {@link ConfusableScope} treats a repeat as a duplicate and
     * not a collision.
     */
    public boolean confusable(CharSequence first, CharSequence second) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        String one = first.toString();
        String other = second.toString();
        return !one.equals(other) && skeleton(one).equals(skeleton(other));
    }

    /** An empty scope of names, judged by this version's skeletons as each is added. */
    public ConfusableScope confusableScope() {
        return new ConfusableScope(this);
    }

    /**
     * A pair of names in {@code names} that share a skeleton, or empty when every name is distinguishable -- the
     * earlier name first, and a name equal to an earlier one colliding with nothing, as
     * {@link ConfusableScope#add}.
     */
    public Optional<ConfusableScope.Collision> firstCollision(Collection<String> names) {
        return ConfusableScope.firstCollision(names, this);
    }

    /**
     * The restricted-character rule over a name {@code profile} admits: the first character that is not
     * {@code Identifier_Status=Allowed} in this version and that the profile did not add itself, as a
     * {@code RESTRICTED_CHARACTER} violation, or empty. ZWNJ and ZWJ are passed over, their admission being
     * {@link IdentifierProfile#violation}'s.
     */
    public Optional<Violation> restrictedCharacter(CharSequence text, IdentifierProfile profile) {
        return restrictedCharacter(text, 0, text.length(), profile);
    }

    /**
     * The restricted-character rule over {@code text[from, to)}, as
     * {@link #restrictedCharacter(CharSequence, IdentifierProfile)} judges the text the range holds. A violation's index
     * is into {@code text}, and its message quotes the range, which is copied for nothing else.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public Optional<Violation> restrictedCharacter(CharSequence text, int from, int to, IdentifierProfile profile) {
        Objects.requireNonNull(profile, "profile");
        Objects.checkFromToIndex(from, to, text.length());
        return profile.restrictedCharacter(text, from, to, this);
    }

    /**
     * {@code codePoint}'s Script_Extensions (UAX #24), immutable: the set this version's {@code ScriptExtensions.txt}
     * lists for it, or else the one-element set of its Script value, {@link UnicodeScript#of(int)} -- {@code COMMON},
     * {@code INHERITED} and {@code UNKNOWN} included. Script is the JDK's; only the listed exceptions are this
     * version's. A script the running JDK's {@link UnicodeScript} has no constant for, as a version newer than the
     * JDK's names, is left out of a listed set, and a set it leaves empty answers as an unlisted code point. Any
     * {@code int} may be passed: one that is no code point has the empty set. Allocates nothing.
     */
    public Set<UnicodeScript> scriptExtensions(int codePoint) {
        return scriptExtensions.scriptExtensions(codePoint);
    }

    /**
     * Whether the whole of {@code text} meets {@code level}'s script conditions, as {@link #admits(RestrictionLevel,
     * CharSequence, int, int, List)} judges them with no combination admitted beside the level's own.
     */
    public boolean admits(RestrictionLevel level, CharSequence text) {
        return admits(level, text, 0, text.length(), List.of());
    }

    /**
     * Whether the whole of {@code text} meets {@code level}'s script conditions or is covered by one of
     * {@code alsoAdmitted}, as {@link #admits(RestrictionLevel, CharSequence, int, int, List)} judges them.
     */
    public boolean admits(RestrictionLevel level, CharSequence text, List<Set<UnicodeScript>> alsoAdmitted) {
        return admits(level, text, 0, text.length(), alsoAdmitted);
    }

    /**
     * Whether {@code text[from, to)} meets {@code level}'s script conditions (UTS #39 \u00A75.2), or is covered by one of
     * {@code alsoAdmitted}: a combination of scripts a caller admits beside the level's own, as §5.2 itself admits
     * Latn+Jpan. The scripts are §5.1's: each character's Script_Extensions in this version, augmented with the
     * writing systems of this version's UTS #39 (Jpan, Kore, Hanb, and Hntl from 18.0), a Common or Inherited
     * character standing for every script. Single Script asks that the sets meet; Highly Restrictive that the
     * characters without Latin share Jpan, Hanb or Kore; Moderately Restrictive, that they share one Recommended
     * script of this version's UAX #31 Table 5 other than Cyrillic and Greek. A combination covers the text when it
     * meets every character's set. A level that restricts no scripts admits everything, and {@code ASCII_ONLY}
     * admits ASCII alone, whatever is listed.
     *
     * <p><b>It judges the script conditions alone.</b> \u00A75.2 also asks, at every level below
     * {@link RestrictionLevel#UNRESTRICTED}, that each character be {@code Identifier_Status=Allowed}, which this
     * does not check: {@code admits(SINGLE_SCRIPT, "abc\u01C0")} is true though U+01C0 is not Allowed. That condition
     * is {@link #restrictedCharacter(CharSequence, IdentifierProfile)}, which counts a profile's own additions as allowed,
     * and {@link RestrictionLevel#restrictsCharacters()} says whether a level applies it.
     * {@link #admits(RestrictionLevel, CharSequence, IdentifierProfile)} judges both.
     *
     * <p>Allocates nothing when the text passes, at every level.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public boolean admits(RestrictionLevel level, CharSequence text, int from, int to,
                          List<Set<UnicodeScript>> alsoAdmitted) {
        Objects.requireNonNull(level, "level");
        Objects.checkFromToIndex(from, to, text.length());
        for (int i = 0; i < alsoAdmitted.size(); i++) {
            Objects.requireNonNull(alsoAdmitted.get(i), "alsoAdmitted holds null");
        }
        return resolution.admits(level, text, from, to, alsoAdmitted);
    }

    /**
     * Whether the whole of {@code text} meets {@code level} entire (UTS #39 \u00A75.2): its script conditions, as
     * {@link #admits(RestrictionLevel, CharSequence)} judges them, and, at every level below
     * {@link RestrictionLevel#UNRESTRICTED}, no {@link #restrictedCharacter(CharSequence, IdentifierProfile) restricted
     * character}, {@code profile}'s own additions counting as allowed. It does not ask that {@code text} be an
     * identifier of {@code profile}, which is {@link IdentifierProfile#violation}'s.
     *
     * <p>Allocates nothing.
     */
    public boolean admits(RestrictionLevel level, CharSequence text, IdentifierProfile profile) {
        return admits(level, text, 0, text.length(), profile);
    }

    /**
     * Whether {@code text[from, to)} meets {@code level} entire, as
     * {@link #admits(RestrictionLevel, CharSequence, IdentifierProfile)} judges the text the range holds.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public boolean admits(RestrictionLevel level, CharSequence text, int from, int to, IdentifierProfile profile) {
        Objects.requireNonNull(profile, "profile");
        return admits(level, text, from, to, List.of())
                && !(level.restrictsCharacters() && profile.restrictedIndex(text, from, to, this) >= 0);
    }

    /**
     * The tightest level whose script conditions the whole of {@code text} meets, as
     * {@link #restrictionLevel(CharSequence, int, int)} finds it.
     */
    public RestrictionLevel restrictionLevel(CharSequence text) {
        return restrictionLevel(text, 0, text.length());
    }

    /**
     * The tightest level whose script conditions {@code text[from, to)} meets, in one scan: the first level, in
     * {@link RestrictionLevel}'s order, at which {@link #admits(RestrictionLevel, CharSequence, int, int, List) admits}
     * with nothing also admitted is true, so a level admits the text exactly when it is this one or looser. Empty
     * text, and text all ASCII, is {@code ASCII_ONLY}.
     *
     * <p>The answer is {@code ASCII_ONLY} to {@code MINIMALLY_RESTRICTIVE}, and never {@code UNRESTRICTED}: \u00A75.2's
     * levels 5 and 6 restrict no scripts, and differ only in level 6 dropping the {@code Identifier_Status}
     * condition, which this judges no more than {@code admits} does ({@link #restrictedCharacter});
     * {@link #restrictionLevel(CharSequence, IdentifierProfile)} judges it.
     *
     * <p>Allocates nothing.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public RestrictionLevel restrictionLevel(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        return resolution.level(text, from, to);
    }

    /**
     * The tightest level the whole of {@code text} meets entire, so that
     * {@link #admits(RestrictionLevel, CharSequence, IdentifierProfile)} is true of a level exactly when it is this one or
     * looser: {@code UNRESTRICTED} for text holding a {@link #restrictedCharacter(CharSequence, IdentifierProfile)
     * restricted character}, and {@link #restrictionLevel(CharSequence)} otherwise.
     *
     * <p>Allocates nothing.
     */
    public RestrictionLevel restrictionLevel(CharSequence text, IdentifierProfile profile) {
        return restrictionLevel(text, 0, text.length(), profile);
    }

    /**
     * The tightest level {@code text[from, to)} meets entire, as
     * {@link #restrictionLevel(CharSequence, IdentifierProfile)} finds it of the text the range holds.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public RestrictionLevel restrictionLevel(CharSequence text, int from, int to, IdentifierProfile profile) {
        Objects.requireNonNull(profile, "profile");
        Objects.checkFromToIndex(from, to, text.length());
        return profile.restrictedIndex(text, from, to, this) >= 0 ? RestrictionLevel.UNRESTRICTED
                : restrictionLevel(text, from, to);
    }

    /** The scripts the whole of {@code text} is written in, as {@link #scripts(CharSequence, int, int)} names them. */
    public Set<UnicodeScript> scripts(CharSequence text) {
        return scripts(text, 0, text.length());
    }

    /**
     * The scripts {@code text[from, to)} is written in, for a refusal to name: the union of each character's
     * Script_Extensions in this version, leaving out a character that is Common or Inherited, which stands for every
     * script. Immutable.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public Set<UnicodeScript> scripts(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        return resolution.scripts(text, from, to);
    }

    /** {@code "Unicode 16.0"}. */
    @Override
    public String toString() {
        return "Unicode " + version;
    }

    /** The runtime instance, detected on first use: class initialisation runs the detection once and safely. */
    private static final class Detected {

        static final Unicode INSTANCE = ofVersion(VersionDetection.detect(Character::getType,
                message -> System.getLogger(Unicode.class.getName()).log(System.Logger.Level.WARNING, message)));
    }
}
