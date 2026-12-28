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

import java.text.Normalizer;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * A text form a string is put into before it is judged or compared: the four normalization forms of UAX #15, the
 * {@code NFKC_Casefold} mapping, ASCII case folding, or none. {@link #apply} puts text into the form and
 * {@link #isNormalized} tests whether it already is. Every form's {@code apply} returns the input itself when it
 * is, so a caller that normalises before each comparison keeps the one string, and can tell by identity that
 * nothing changed. A form is a function over text and stands wherever one is wanted, as in
 * {@code names.map(Normalization.NFKC_CASEFOLD)}. That function is over a {@code String}; text in another sequence,
 * or a range of a larger one, is put into a form by {@link #apply(CharSequence, int, int)}.
 */
public enum Normalization implements UnaryOperator<String> {
    /** No form: text is left as written, and every text is in it. */
    NONE,
    /** NFC: canonical composition, so a precomposed and a decomposed spelling are one text. */
    NFC,
    /** NFD: canonical decomposition, each precomposed character as its base and combining marks. */
    NFD,
    /** NFKC: compatibility variants fold to their ordinary forms -- {@code ﬁ} to {@code fi}, full-width to ASCII. */
    NFKC,
    /** NFKD: compatibility decomposition, NFKC's folds with every character left decomposed. */
    NFKD,
    /**
     * {@code toNFKC_Casefold} of the text in NFD, UAX #31 §5's form for names compared without case: NFKC, a full
     * case fold, and the default ignorables removed. Two spellings of one text fold to one string, whatever form
     * each is in. Over ASCII it is lowercasing.
     */
    NFKC_CASEFOLD,
    /**
     * The text as written with U+0041..005A mapped to U+0061..007A and nothing else: the comparison the
     * case-insensitive ASCII naming systems state -- RFC 9110 field names, RFC 3986 §3.1 schemes, RFC 4343 DNS
     * names. A compatibility character is left as it is, so a profile of ASCII letters still refuses a full-width
     * or Kelvin-sign spelling that {@link #NFKC_CASEFOLD} would fold into it. No Unicode normalization runs: text
     * in this form need not be in NFC.
     */
    ASCII_CASEFOLD;

    /** {@code text} in this form: {@code text} itself, the same instance, when it already is. */
    @Override
    public String apply(String text) {
        Objects.requireNonNull(text, "text");
        return switch (this) {
            case NONE -> text;
            case NFC -> Unicode.nfc(text);
            case NFD -> jdk(text, Normalizer.Form.NFD);
            case NFKC -> jdk(text, Normalizer.Form.NFKC);
            case NFKD -> jdk(text, Normalizer.Form.NFKD);
            case NFKC_CASEFOLD -> Unicode.nfkcCasefold(text);
            case ASCII_CASEFOLD -> asciiLowercase(text, 0, text.length());
        };
    }

    /**
     * {@code text[from, to)} in this form: what {@link #apply(String)} answers of the range's own text, without the
     * caller making a {@code String} of the range first. Where the range is the whole of a {@code String}, that is
     * {@code text} itself, the same instance, when it already is in the form, as {@code apply(String)} answers. A lone
     * surrogate, a pair the range cuts among them, is as {@code apply(String)} has it of the range's text: nothing
     * outside the range is read. The text must not change during the call.
     *
     * <p>The range is copied once where the form is told without the JDK's normalizer, as
     * {@link #isNormalized(CharSequence, int, int)} tells it, and that copy is the answer: always for {@link #NONE}; for
     * {@link #ASCII_CASEFOLD}, lowered as it is copied; for {@link #NFC} where no character is at or above U+0300; for
     * {@link #NFKC_CASEFOLD} where every character is ASCII, lowered as it is copied; and for {@link #NFD},
     * {@link #NFKC} and {@link #NFKD} where every character is ASCII. Otherwise the range is copied into a
     * {@code String} and put in the form as {@code apply(String)} puts it: the JDK's normalizer takes the
     * {@code toString()} of what it is given, so no view of the range would spare that copy.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     * @throws NullPointerException      if {@code text} is null
     */
    public String apply(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        return switch (this) {
            case NONE -> TextRange.string(text, from, to);
            case NFC -> below(text, from, to, '\u0300') ? TextRange.string(text, from, to)
                    : Nfc.of(TextRange.string(text, from, to));
            case NFD -> below(text, from, to, '\u0080') ? TextRange.string(text, from, to)
                    : jdk(TextRange.string(text, from, to), Normalizer.Form.NFD);
            case NFKC -> below(text, from, to, '\u0080') ? TextRange.string(text, from, to)
                    : jdk(TextRange.string(text, from, to), Normalizer.Form.NFKC);
            case NFKD -> below(text, from, to, '\u0080') ? TextRange.string(text, from, to)
                    : jdk(TextRange.string(text, from, to), Normalizer.Form.NFKD);
            case NFKC_CASEFOLD -> below(text, from, to, '\u0080') ? asciiLowercase(text, from, to)
                    : NfkcCasefold.apply(TextRange.string(text, from, to));
            case ASCII_CASEFOLD -> asciiLowercase(text, from, to);
        };
    }

    /** Whether every character of {@code text[from, to)} is below {@code bound}. */
    private static boolean below(CharSequence text, int from, int to, char bound) {
        for (int i = from; i < to; i++) {
            if (TextRange.charAt(text, i) >= bound) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether the whole of {@code text} is already in this form, as {@link #isNormalized(CharSequence, int, int)} judges
     * a range. A {@code String} is never copied.
     */
    public boolean isNormalized(CharSequence text) {
        return isNormalized(text, 0, text.length());
    }

    /**
     * Whether {@code text[from, to)} is already in this form. The text must not change during the call. It is read in
     * place and nothing is allocated where the form is told without the JDK's normalizer: always for {@link #NONE} and
     * {@link #ASCII_CASEFOLD}; for {@link #NFC} where no character is at or above U+0300, where the combining marks
     * begin; and for the other forms where every character is ASCII. The normalizer takes a whole {@code String}, so
     * for any other text a range, or a sequence that is not a {@code String}, is copied into one.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public boolean isNormalized(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        return switch (this) {
            case NONE -> true;
            case NFC -> Nfc.isNormalized(text, from, to);
            case NFD -> jdkIsNormalized(text, from, to, Normalizer.Form.NFD);
            case NFKC -> jdkIsNormalized(text, from, to, Normalizer.Form.NFKC);
            case NFKD -> jdkIsNormalized(text, from, to, Normalizer.Form.NFKD);
            case NFKC_CASEFOLD -> NfkcCasefold.isFolded(text, from, to);
            case ASCII_CASEFOLD -> firstAsciiUppercase(text, from, to) == to;
        };
    }

    /** ASCII is in every form of UAX #15, so only other text is worth a copy. */
    private static boolean jdkIsNormalized(CharSequence text, int from, int to, Normalizer.Form form) {
        for (int i = from; i < to; i++) {
            if (TextRange.charAt(text, i) >= 0x80) {
                return Normalizer.isNormalized(TextRange.string(text, from, to), form);
            }
        }
        return true;
    }

    private static String jdk(String text, Normalizer.Form form) {
        return Normalizer.isNormalized(text, form) ? text : Normalizer.normalize(text, form);
    }

    /**
     * {@code text[from, to)} with A..Z lowercased: {@code text} itself where it is a whole {@code String} that has none,
     * and otherwise the range copied once, lowered as it is.
     */
    private static String asciiLowercase(CharSequence text, int from, int to) {
        int i = firstAsciiUppercase(text, from, to);
        if (i == to) {
            return TextRange.string(text, from, to);
        }
        char[] chars = new char[to - from];
        for (int j = from; j < to; j++) {
            char c = TextRange.charAt(text, j);
            chars[j - from] = c >= 'A' && c <= 'Z' ? (char) (c + ('a' - 'A')) : c;
        }
        return new String(chars);
    }

    /** The index of the first A..Z of {@code text[from, to)}, or {@code to}. */
    private static int firstAsciiUppercase(CharSequence text, int from, int to) {
        int i = from;
        while (i < to && (TextRange.charAt(text, i) < 'A' || TextRange.charAt(text, i) > 'Z')) {
            i++;
        }
        return i;
    }
}
