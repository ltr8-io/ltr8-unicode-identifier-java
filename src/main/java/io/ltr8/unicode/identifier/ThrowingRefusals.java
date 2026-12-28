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

import java.util.Optional;

/**
 * {@link ReadRefusal#throwing()} and {@link WriteRefusal#throwing()}: where the library's exceptions are built, so that
 * their constructors stay out of the public surface and a caller wanting them passes these refusals. A read and a write
 * of the same text answer the same exception, so one object is both.
 */
final class ThrowingRefusals implements ReadRefusal, WriteRefusal {

    static final ThrowingRefusals INSTANCE = new ThrowingRefusals();

    private ThrowingRefusals() {
    }

    @Override
    public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat format, Violation.Rule rule,
                                   int index, Optional<String> value, int valueIndex) {
        return new IdentifierSyntaxException(rule, index);
    }

    @Override
    public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat format, Constraint constraint,
                                   long count, long bound) {
        return new IdentifierConstraintException(constraint, bound, count);
    }

    @Override
    public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat format, Limit limit, long bound,
                                  int index) {
        return new IdentifierLimitException(limit, bound, index);
    }

    @Override
    public RuntimeException syntax(CharSequence text, IdentifierFormat format, Violation.Rule rule, int index,
                                   Optional<String> value, int valueIndex) {
        return new IdentifierSyntaxException(rule, index);
    }

    @Override
    public RuntimeException length(IdentifierFormat format, Constraint constraint, long count, long bound) {
        return new IdentifierConstraintException(constraint, bound, count);
    }

    @Override
    public RuntimeException limit(CharSequence text, IdentifierFormat format, Limit limit, long bound, int index) {
        return new IdentifierLimitException(limit, bound, index);
    }
}
