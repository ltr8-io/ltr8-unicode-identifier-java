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

import java.util.Objects;
import java.util.Optional;

/**
 * What a parse of {@link IdentifierParser} answers in place of a value, where it refuses a text: a function of the
 * caller's, bound to a parser once by {@link IdentifierParser.Builder#reading}, so that a caller with diagnostics of its
 * own words them with no exception made or caught. {@link IdentifierParser#tryParse(CharSequence)} and
 * {@link IdentifierParser#isValid(CharSequence)} never call it. Each method is
 * given the sequence and the range the read was given, answers the read's result, and may throw an exception of its own.
 *
 * <p>Each method is required, since every parser has a bound on a text's length and a limit on what it reads, whatever
 * its options: {@link #of} makes a refusal of one function for each.
 *
 * @param <T> the value the read returns
 */
public interface IdentifierRefusal<T> {

    /**
     * Answers {@code text[from, to)}, which is no identifier of the parser's profile. {@link #detail} words it.
     *
     * @param rule       the rule broken, one of the six {@link IdentifierSyntaxException#rule()} names
     * @param index      where the character refused starts in {@code text}, not in the range. Where the form changed the
     *                   range, it is the start of the character written whose form holds the one refused, and of a run
     *                   that the form composes or reorders as one, the run's first; an empty value has none, and is
     *                   refused at {@code from}
     * @param value      what the profile's form made of the range, where that is not the text the range holds, and
     *                   otherwise empty
     * @param valueIndex the index of the character refused in {@code value}, or -1 where {@code value} is empty
     * @return the read's result
     */
    T syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value, int valueIndex);

    /**
     * Answers {@code text[from, to)}, whose value, the text in the profile's form, has a length the parser declines.
     *
     * @param bound the parser's {@code minLength} or {@code maxLength}, the one {@code constraint} names, in code points
     * @return the read's result
     */
    T constraint(CharSequence text, int from, int to, Constraint constraint, int bound);

    /**
     * Answers {@code text[from, to)}, which passes {@code limit}, a limit of this library's that no option moves. The
     * text was put in no form and judged by no profile.
     *
     * @param bound the figure passed, as {@link IdentifierLimitException#bound()} says it
     * @param index where, as {@link IdentifierLimitException#index()} says it: into {@code text}, not into the range
     * @return the read's result
     */
    T limit(CharSequence text, int from, int to, Limit limit, int bound, int index);

    /** {@link IdentifierRefusal#syntax} as a function of its own, for {@link #of}. */
    @FunctionalInterface
    interface SyntaxFunction<T> {

        /** As {@link IdentifierRefusal#syntax}. */
        T syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value,
                 int valueIndex);
    }

    /** {@link IdentifierRefusal#constraint} as a function of its own, for {@link #of}. */
    @FunctionalInterface
    interface ConstraintFunction<T> {

        /** As {@link IdentifierRefusal#constraint}. */
        T constraint(CharSequence text, int from, int to, Constraint constraint, int bound);
    }

    /** {@link IdentifierRefusal#limit} as a function of its own, for {@link #of}. */
    @FunctionalInterface
    interface LimitFunction<T> {

        /** As {@link IdentifierRefusal#limit}. */
        T limit(CharSequence text, int from, int to, Limit limit, int bound, int index);
    }

    /**
     * The refusal that answers a text that is no identifier with {@code syntax}, one whose value has a length the parser
     * declines with {@code constraint}, and one past a limit with {@code limit}.
     *
     * @throws NullPointerException if an argument is null
     */
    static <T> IdentifierRefusal<T> of(SyntaxFunction<T> syntax, ConstraintFunction<T> constraint,
                                       LimitFunction<T> limit) {
        Objects.requireNonNull(syntax, "syntax");
        Objects.requireNonNull(constraint, "constraint");
        Objects.requireNonNull(limit, "limit");
        return new IdentifierRefusal<>() {

            @Override
            public T syntax(CharSequence text, int from, int to, Violation.Rule rule, int index, Optional<String> value,
                            int valueIndex) {
                return syntax.syntax(text, from, to, rule, index, value, valueIndex);
            }

            @Override
            public T constraint(CharSequence text, int from, int to, Constraint broken, int bound) {
                return constraint.constraint(text, from, to, broken, bound);
            }

            @Override
            public T limit(CharSequence text, int from, int to, Limit passed, int bound, int index) {
                return limit.limit(text, from, to, passed, bound, index);
            }
        };
    }

    /**
     * The refusal that throws, as a parser built with none does: an {@link IdentifierSyntaxException},
     * an {@link IdentifierConstraintException} or an {@link IdentifierLimitException}. It returns nothing, so it serves a
     * read of any type.
     */
    @SuppressWarnings("unchecked")
    static <T> IdentifierRefusal<T> throwing() {
        return (IdentifierRefusal<T>) (IdentifierRefusal<?>) ThrowingRefusal.INSTANCE;
    }

    /**
     * What is wrong with a text, which a parse refused with this rule at this index into it, as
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
