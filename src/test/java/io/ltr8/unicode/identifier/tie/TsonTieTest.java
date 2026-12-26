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
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static java.lang.invoke.MethodType.methodType;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A caller shaped as TSON's tie: an identifier type's facets, as TSON's {@code IdentifierType} holds them, made into one
 * configured format, and a field's Java type bound to method handles on it, {@code (CharSequence)T},
 * {@code (CharSequence,int,int)T} and {@code (StringBuilder,T)void}, by rule and with no table: each is found by its
 * signature, as TSON's tie finds them, and two of one shape for one type are a fault. A {@code String} is the one
 * exception: {@code readIdentifier} and {@code readString} both have the shape {@code (CharSequence)String}, and the
 * tie names {@code readIdentifier}, the identifier, which is the value a caller keeps and compares; {@code readString}
 * is the text as given, which a caller asks for by name. A type of the caller's own is read through {@code readValue}
 * with its value function inserted when the tie is made, and written through the write of its one part, the
 * identifier. No part of it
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
        facets.length().or(facets::minLength).ifPresent(builder::minLength);
        facets.length().or(facets::maxLength).ifPresent(builder::maxLength);
        return builder.build();
    }

    // The tie: a Java type to its read and its write, each a method handle bound to the format.

    record Tie(MethodHandle read, MethodHandle write) {
    }

    /** The reads and the write of a type: of a whole text, of a range of one, and into a sink. */
    record Ties(MethodHandle read, MethodHandle readRange, MethodHandle write) {
    }

    private static final MethodHandles.Lookup PUBLIC = MethodHandles.publicLookup();

    /**
     * The one public method of {@code format} of the signature {@code (params)type}, found by its shape alone. Two of one
     * shape are a fault, but for the reads of a {@code String}, of which the tie names {@code readIdentifier}: the value,
     * and not the text as given that {@code readString} answers by the same shape.
     */
    private static Method bySignature(Object format, Class<?> type, Class<?>... params) throws NoSuchMethodException {
        List<Method> found = new ArrayList<>();
        for (Method method : format.getClass().getMethods()) {
            if (method.getReturnType() == type && Arrays.equals(method.getParameterTypes(), params)
                    && !Modifier.isStatic(method.getModifiers())) {
                found.add(method);
            }
        }
        if (found.size() > 1 && type == String.class && params[0] == CharSequence.class) {
            found.removeIf(method -> !method.getName().equals("readIdentifier"));
        }
        if (found.size() != 1) {
            throw new NoSuchMethodException(found.size() + " methods of " + format.getClass().getSimpleName()
                    + " are (" + Arrays.toString(params) + ")" + type.getSimpleName());
        }
        return found.get(0);
    }

    /** The reads and the write of {@code type} on {@code format}, found by their signatures alone. */
    static Ties ties(Object format, Class<?> type) throws ReflectiveOperationException {
        return new Ties(PUBLIC.unreflect(bySignature(format, type, CharSequence.class)).bindTo(format),
                PUBLIC.unreflect(bySignature(format, type, CharSequence.class, int.class, int.class)).bindTo(format),
                PUBLIC.unreflect(bySignature(format, void.class, StringBuilder.class, type)).bindTo(format));
    }

    /** The read and the write of {@code type} on {@code format}, found by their signatures alone. */
    static Tie tie(Object format, Class<?> type) throws ReflectiveOperationException {
        Ties ties = ties(format, type);
        return new Tie(ties.read(), ties.write());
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
        MethodHandle byParts = PUBLIC.unreflect(bySignature(format, void.class, parts)).bindTo(format);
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
        Ties text = ties(format, String.class);
        assertEquals(methodType(String.class, CharSequence.class), text.read().type());
        assertEquals(methodType(String.class, CharSequence.class, int.class, int.class), text.readRange().type());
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
     * A {@code String} field, bound by the rule, is the identifier: every option judges it, its lengths the
     * identifier's, and its write appends it as given, which a read gives back as the same identifier. The text as
     * given is {@code readString}, which a tie names; a write of it gives it back unchanged.
     */
    @Test
    void aStringFieldIsTheIdentifierAndTheTextAsGivenIsAnotherRead() throws Throwable {
        IdentifierType folding = new IdentifierType(IDENTIFIER.spec(), Optional.empty(), Optional.of(7L), Optional.empty(),
                Optional.empty(), Optional.empty(), Base.XID, Base.XID, Optional.empty(), Optional.of("-"),
                Optional.empty(), Optional.empty(), Normalization.NFKC_CASEFOLD);
        IdentifierFormat format = configure(folding);
        Ties text = ties(format, String.class);
        String read = (String) text.read().invokeExact((CharSequence) "Stra\u00DFe");
        assertEquals("strasse", read);
        assertEquals("strasse", (String) text.readRange().invokeExact((CharSequence) "{Stra\u00DFe}", 1, 7));
        StringBuilder sink = new StringBuilder();
        text.write().invokeExact(sink, read);
        assertEquals("strasse", sink.toString());
        assertEquals(read, (String) text.read().invokeExact((CharSequence) sink.toString()));
        MethodHandle given = PUBLIC.findVirtual(IdentifierFormat.class, "readString",
                methodType(String.class, CharSequence.class)).bindTo(format);
        assertEquals("Stra\u00DFe", (String) given.invokeExact((CharSequence) "Stra\u00DFe"));
        sink.setLength(0);
        text.write().invokeExact(sink, "Stra\u00DFe");
        assertEquals("Stra\u00DFe", (String) given.invokeExact((CharSequence) sink.toString()));
        assertThrows(IdentifierConstraintException.class, () -> {
            String unused = (String) text.read().invokeExact((CharSequence) "Gro\u00DFstadt");
        }, "ten letters once folded, past a max_length of 7");
        sink.setLength(0);
        IdentifierSyntaxException refused = assertThrows(IdentifierSyntaxException.class, () -> {
            text.write().invokeExact(sink, "2nd");
        });
        assertEquals(Violation.Rule.NOT_START_CHARACTER, refused.rule());
        assertEquals("", sink.toString(), "a refused write appends nothing");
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
