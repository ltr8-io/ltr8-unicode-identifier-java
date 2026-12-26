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

/**
 * Makes the value of a text a read admits, so that the caller decides what is built: given at the read, to
 * {@link IdentifierFormat#readValue(CharSequence, IdentifierValue)}. A rule of the caller's own, a pattern or a list of
 * names, is judged here,
 * over the normalized value, and broken by throwing or by answering what the caller takes for a refusal.
 *
 * <p>A read calls it once for a text it admits, after everything else is judged, and never for a text it refuses;
 * {@link IdentifierFormat#isValid(CharSequence)} never calls it. Whatever it returns or throws is the read's. A
 * function that captures nothing and builds nothing adds nothing to what a read allocates.
 *
 * @param <T> the value the read returns
 */
@FunctionalInterface
public interface IdentifierValue<T> {

    /**
     * The value of the identifier that {@code text[from, to)} is. What it returns is the read's result, and may not
     * be null: a read whose value function answers null throws a {@code NullPointerException}, a try read too.
     *
     * @param text  the sequence the read was given, which must not be retained past the call
     * @param value the identifier in the profile's form, as {@link IdentifierFormat#readIdentifier(CharSequence)} answers it
     */
    T of(CharSequence text, int from, int to, String value);
}
