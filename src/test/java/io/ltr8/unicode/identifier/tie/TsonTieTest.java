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
package io.ltr8.unicode.identifier.tie;

import io.ltr8.unicode.identifier.IdentifierConstraintException;
import io.ltr8.unicode.identifier.IdentifierFormat;
import io.ltr8.unicode.identifier.IdentifierLimitException;
import io.ltr8.unicode.identifier.IdentifierProfile;
import io.ltr8.unicode.identifier.IdentifierProfile.Base;
import io.ltr8.unicode.identifier.IdentifierSyntaxException;
import io.ltr8.unicode.identifier.IdentifierValue;
import io.ltr8.unicode.identifier.Normalization;
import io.ltr8.unicode.identifier.Unicode;
import io.ltr8.unicode.identifier.Violation;
import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Optional;

import static java.lang.invoke.MethodType.methodType;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A caller shaped as TSON's tie: an identifier type's facets, as TSON's {@code IdentifierType} holds them, made into one
 * configured format, and a field's Java type bound to method handles on it, {@code (CharSequence)T} and
 * {@code (StringBuilder,T)void}, by rule and with no table: the read is {@code read} and the type's simple name, and
 * the write is {@code write} of the type. The one type a format writes is a {@code String}, and the rule binds it to
 * {@code readString}, the text as given. A type of the caller's own is read through {@code readValue} with its value
 * function inserted when the tie is made, and written through the write of its one part, the identifier. No part of it
 * is the library's; the record copies the shape of TSON's {@code IdentifierType}, but for its type chain, and nothing of
 * TSON is used.
 */
class TsonTieTest {

    /** The facets, as TSON's record holds them; {@code continue} is a keyword, so its component is renamed. */
    record IdentifierType(String spec, Optional<Long> minLength, Optional<Long> maxLength, Optional<Long> length,
                          Optional<String> pattern, Optional<List<String>> members, Base start, Base continueBase,
                          Optional<String> startAdd, Optional<String> continueAdd, Optional<String> medial,
                          Optional<String> exclude, Normalization normalization) {
    }

    /** TSON's own identifier: UAX #31's default with {@code -} continuing a name, in NFC. */
    private static final IdentifierType IDENTIFIER = new IdentifierType("https://www.unicode.org/reports/tr31/",
            Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Base.XID, Base.XID,
            Optional.empty(), Optional.of("-"), Optional.empty(), Optional.empty(), Normalization.NFC);

    /**
     * The facets made into one configured format. The lengths count the identifier, as the format's do. A pattern and a
     * list of members are the caller's rule over the identifier, which no option of a format holds: refused here, at
     * configuration.
     */
    static IdentifierFormat configure(IdentifierType facets) {
        if (facets.pattern().isPresent() || facets.members().isPresent()) {
            throw new UnsupportedOperationException("a pattern or members is the caller's rule, not the format's");
        }
        IdentifierProfile profile = Unicode.identifierProfile().startBase(facets.start())
                .continueBase(facets.continueBase()).startAdd(facets.startAdd().orElse(""))
                .continueAdd(facets.continueAdd().orElse("")).medial(facets.medial().orElse(""))
                .exclude(facets.exclude().orElse("")).normalization(facets.normalization()).build();
        IdentifierFormat.Builder builder = IdentifierFormat.builder().profile(profile);
        facets.length().or(facets::minLength).ifPresent(min -> builder.minLength(Math.toIntExact(min)));
        facets.length().or(facets::maxLength).ifPresent(max -> builder.maxLength(Math.toIntExact(max)));
        return builder.build();
    }

    // The tie: a Java type to its read and its write, each a method handle bound to the format.

    record Tie(MethodHandle read, MethodHandle write) {
    }

    private static final MethodHandles.Lookup PUBLIC = MethodHandles.publicLookup();

    /** The name of the read of {@code type}, by the one rule: {@code read} and the type's simple name. */
    private static String readOf(Class<?> type) {
        String name = type.getSimpleName();
        return "read" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /** The read and the write of {@code type} on {@code format}, found by name and type alone. */
    static Tie tie(Object format, Class<?> type) throws ReflectiveOperationException {
        Class<?> of = format.getClass();
        MethodHandle read = PUBLIC.findVirtual(of, readOf(type), methodType(type, CharSequence.class)).bindTo(format);
        MethodHandle write = PUBLIC.findVirtual(of, "write", methodType(void.class, StringBuilder.class, type))
                .bindTo(format);
        return new Tie(read, write);
    }

    /**
     * The read and the write of a record of the caller's own: {@code readValue} of the format's value function that
     * {@code value} is, inserted here, and the write of the record's components, in order, as the value function is
     * handed the identifier.
     */
    static Tie tieRecord(Object format, Class<? extends Record> type, Object value, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        Class<?> of = format.getClass();
        Method readValue = null;
        for (Method method : of.getMethods()) {
            if (method.getName().equals("readValue") && method.getParameterCount() == 2
                    && method.getParameterTypes()[0] == CharSequence.class
                    && method.getParameterTypes()[1].isInstance(value)) {
                readValue = method;
            }
        }
        if (readValue == null) {
            throw new NoSuchMethodException("no readValue of " + of.getSimpleName() + " takes " + value);
        }
        MethodHandle read = MethodHandles.insertArguments(PUBLIC.unreflect(readValue).bindTo(format), 1, value)
                .asType(methodType(type, CharSequence.class));
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] parts = new Class<?>[components.length + 1];
        parts[0] = StringBuilder.class;
        MethodHandle[] accessors = new MethodHandle[components.length];
        int[] reorder = new int[components.length + 1];
        for (int i = 0; i < components.length; i++) {
            parts[i + 1] = components[i].getType();
            accessors[i] = lookup.unreflect(components[i].getAccessor());
            reorder[i + 1] = 1;
        }
        MethodHandle byParts = PUBLIC.findVirtual(of, "write", methodType(void.class, parts)).bindTo(format);
        MethodHandle write = MethodHandles.permuteArguments(MethodHandles.filterArguments(byParts, 1, accessors),
                methodType(void.class, StringBuilder.class, type), reorder);
        return new Tie(read, write);
    }

    // The tie in use.

    /** A name of the caller's own, which holds the identifier: the value TSON keeps and compares. */
    record Name(String identifier) {
    }

    private static final IdentifierValue<Name> NAME = (text, from, to, identifier) -> new Name(identifier);

    @Test
    void eachHandleIsOfTheExactType() throws ReflectiveOperationException {
        IdentifierFormat format = configure(IDENTIFIER);
        Tie text = tie(format, String.class);
        assertEquals(methodType(String.class, CharSequence.class), text.read().type());
        assertEquals(methodType(void.class, StringBuilder.class, String.class), text.write().type());
        Tie name = tieRecord(format, Name.class, NAME, MethodHandles.lookup());
        assertEquals(methodType(Name.class, CharSequence.class), name.read().type());
        assertEquals(methodType(void.class, StringBuilder.class, Name.class), name.write().type());
        assertThrows(NoSuchMethodException.class, () -> tie(format, CharSequence.class),
                "a type the format does not read is refused at configuration");
        assertThrows(NoSuchMethodException.class, () -> tieRecord(format, Name.class,
                (java.util.function.Function<String, Name>) Name::new, MethodHandles.lookup()),
                "a value function the format does not take is refused at configuration");
        assertThrows(UnsupportedOperationException.class, () -> configure(new IdentifierType(IDENTIFIER.spec(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.of("[a-z]+"), Optional.empty(), Base.XID,
                Base.XID, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Normalization.NFC)));
    }

    /**
     * A {@code String} field, bound by the rule, keeps the text as given: every option judges it, its lengths the
     * identifier's, and its write appends it. The identifier, the text in the profile's form, is not what the rule binds
     * a {@code String} to: it is {@code readIdentifier}, which a tie names, or a type that holds it (below).
     */
    @Test
    void aStringFieldIsTheTextAsGivenAndTheIdentifierIsAnotherRead() throws Throwable {
        IdentifierType folding = new IdentifierType(IDENTIFIER.spec(), Optional.empty(), Optional.of(7L), Optional.empty(),
                Optional.empty(), Optional.empty(), Base.XID, Base.XID, Optional.empty(), Optional.of("-"),
                Optional.empty(), Optional.empty(), Normalization.NFKC_CASEFOLD);
        IdentifierFormat format = configure(folding);
        Tie text = tie(format, String.class);
        String read = (String) text.read().invokeExact((CharSequence) "Stra\u00DFe");
        assertEquals("Stra\u00DFe", read);
        StringBuilder sink = new StringBuilder();
        text.write().invokeExact(sink, read);
        assertEquals("Stra\u00DFe", sink.toString());
        MethodHandle identifier = PUBLIC.findVirtual(IdentifierFormat.class, "readIdentifier",
                methodType(String.class, CharSequence.class)).bindTo(format);
        assertEquals("strasse", (String) identifier.invokeExact((CharSequence) "Stra\u00DFe"));
        assertThrows(IdentifierConstraintException.class, () -> {
            String unused = (String) text.read().invokeExact((CharSequence) "Gro\u00DFstadt");
        }, "eight letters once folded, past a max_length of 7");
        IdentifierSyntaxException refused = assertThrows(IdentifierSyntaxException.class, () -> {
            text.write().invokeExact(sink, "2nd");
        });
        assertEquals(Violation.Rule.NOT_START_CHARACTER, refused.rule());
        assertEquals("Stra\u00DFe", sink.toString(), "a refused write appends nothing");
    }

    /**
     * A type of the caller's own holds the identifier, made by its value function, and is written by it: the text a
     * read of it gives back as an equal value.
     */
    @Test
    void aTypeOfTheCallersOwnIsReadThroughItsValueFunctionAndWrittenByItsPart() throws Throwable {
        IdentifierFormat format = configure(IDENTIFIER);
        Tie name = tieRecord(format, Name.class, NAME, MethodHandles.lookup());
        Name read = (Name) name.read().invokeExact((CharSequence) "cafe\u0301-total");
        assertEquals(new Name("caf\u00E9-total"), read);
        StringBuilder sink = new StringBuilder();
        name.write().invokeExact(sink, read);
        assertEquals("caf\u00E9-total", sink.toString());
        assertEquals(read, (Name) name.read().invokeExact((CharSequence) sink.toString()));
        assertThrows(IdentifierSyntaxException.class, () -> {
            name.write().invokeExact(new StringBuilder(), new Name("not a name"));
        });
        // The form made 59 marks in a row of 30 written, more than a format reads: the identifier is read, and is no text
        // that the format writes.
        IdentifierFormat longer = IdentifierFormat.builder().profile(format.profile()).maxLength(2_048).build();
        Tie marks = tieRecord(longer, Name.class, NAME, MethodHandles.lookup());
        Name made = (Name) marks.read().invokeExact((CharSequence) ("a" + "\u0344".repeat(30)));
        assertThrows(IdentifierLimitException.class, () -> {
            marks.write().invokeExact(new StringBuilder(), made);
        });
    }
}
