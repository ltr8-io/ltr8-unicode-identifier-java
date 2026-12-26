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

import java.util.Optional;

/**
 * What a read of an {@link IdentifierFormat} throws in place of a value, where it refuses a text: the format is built
 * with one, by {@link IdentifierFormat.Builder#readRefusal}, and throws what it answers, so that the caller owns the
 * refusal's type and its words. Each method is given the sequence and the range the read was given and why it refused,
 * and answers the exception to throw, which must not be null. It is called only where a read refuses, and never by a
 * {@code tryRead} or by {@link IdentifierFormat#isValid(CharSequence)}. The sequence must not be retained past the call.
 *
 * <p>Each method is required, and none has a default, since every format has a bound on a value's length and a limit
 * on what it reads, whatever its options.
 */
public interface ReadRefusal {

    /**
     * The exception for {@code text[from, to)}, which is no identifier of the format's profile. {@link #detail} words it.
     *
     * @param rule       the rule broken, one of the six {@link IdentifierSyntaxException#rule()} names
     * @param index      where the character refused starts in {@code text}, not in the range. Where the form changed the
     *                   range, it is the start of the character written whose form holds the one refused, and of a run
     *                   that the form composes or reorders as one, the run's first; an empty value has none, and is
     *                   refused at {@code from}
     * @param value      what the profile's form made of the range, where that is not the text the range holds, and
     *                   otherwise empty
     * @param valueIndex the index of the character refused in {@code value}, or -1 where {@code value} is empty
     */
    RuntimeException syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value,
                            int valueIndex);

    /**
     * The exception for {@code text[from, to)}, whose value, the text in the profile's form, has a length the format
     * declines.
     *
     * @param bound the format's {@code minLength} or {@code maxLength}, the one {@code constraint} names, in code points
     */
    RuntimeException constraint(CharSequence text, int from, int to, Constraint constraint, int bound);

    /**
     * The exception for {@code text[from, to)}, which passes {@code limit}, a limit of this library's that no option
     * moves. The text was put in no form and judged by no profile.
     *
     * @param bound the figure passed, as {@link IdentifierLimitException#bound()} says it
     * @param index where, as {@link IdentifierLimitException#index()} says it: into {@code text}, not into the range
     */
    RuntimeException limit(CharSequence text, int from, int to, Limit limit, int bound, int index);

    /**
     * The refusal a format reads with where it is given none: an {@link IdentifierSyntaxException}, an
     * {@link IdentifierConstraintException} or an {@link IdentifierLimitException}, holding nothing of the text.
     */
    static ReadRefusal throwing() {
        return ThrowingRefusals.INSTANCE;
    }

    /**
     * What is wrong with a text, which a read refused with this rule at this index into it, as
     * {@link IdentifierSyntaxException#detail()} and its message word it: a predicate on the text that holds no character
     * of it, {@code "has a character at index 0 that cannot start an identifier"}.
     */
    static String detail(Violation.Rule rule, int index) {
        if (rule == Violation.Rule.EMPTY) {
            return "is empty, or empty once normalized, and an identifier may not be";
        }
        return "has a character at index " + index + " that " + IdentifierProfile.predicate(rule);
    }
}
