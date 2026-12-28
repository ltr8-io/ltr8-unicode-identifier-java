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

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every read, write and check of an {@link IdentifierFormat}, and every form of a {@link Normalization}, one method of
 * this class for each, of the same parameters after the format or the form: the one place the reader calls either.
 * Each call goes through the handle of the method whose signature names it, looked up by that signature, so a call
 * cannot part from the name it counts. The name counted is the signature, the class of the text where the method takes
 * a {@code CharSequence} first, and the site, which is told by the object called and not by the caller: the
 * {@link IdentifierFormat#STANDARD} constant, or a format the reader made and registered by {@link #at}. A call swapped
 * for a sibling, of another host or another format, counts another name, so a case's count of each name parts from
 * what its shape asks, and the suite's from its figure at the pin.
 *
 * <p>A test may plant one entry point wrong ({@link #plant}), by its signature and the class of its text: its value,
 * by a character more, a copy of it in place of the same instance, or a check turned over; its refusal, by an index or
 * a count one more, or a quiet read's refusal turned into an answer; a quiet read that calls the format's refusal and
 * catches what it throws; a refused write that appends to its sink, or a write that clears its sink first; the handle
 * of another method of the same parameters called in its place; or the range it reads, from 0, to the end of its text,
 * or, of a {@link HubVectorsTest.Recording}, one character past each end as well. The reader must see each.
 */
final class Entries {

    /** The signatures of every read, write and check of a format: each of its public methods that takes something. */
    static final List<String> NAMES = List.of(
            "readIdentifier(CharSequence)", "readIdentifier(CharSequence, int, int)",
            "readString(CharSequence)", "readString(CharSequence, int, int)",
            "readValue(CharSequence, IdentifierValue)", "readValue(CharSequence, int, int, IdentifierValue)",
            "tryReadIdentifier(CharSequence)", "tryReadIdentifier(CharSequence, int, int)",
            "tryReadString(CharSequence)", "tryReadString(CharSequence, int, int)",
            "tryReadValue(CharSequence, IdentifierValue)", "tryReadValue(CharSequence, int, int, IdentifierValue)",
            "isValid(CharSequence)", "isValid(CharSequence, int, int)",
            "isWritable(CharSequence)", "isWritable(CharSequence, int, int)",
            "write(StringBuilder, String)");

    /** The signatures of every form's method that takes a text, each after {@code Normalization.}. */
    static final List<String> FORMS = List.of("Normalization.apply(String)",
            "Normalization.apply(CharSequence, int, int)", "Normalization.isNormalized(CharSequence)",
            "Normalization.isNormalized(CharSequence, int, int)");

    /** What a plant makes wrong. */
    enum Kind {
        VALUE, COPY, REFUSAL, CALLS, SINK, CLEAR, SWAP, FROM_ZERO, TO_END, PEEK
    }

    /** Which entry point a test plants wrong, by its signature and the class of its text, and what of it. */
    record Plant(String name, Kind kind) {
    }

    /** What a value function of the reader's is handed: the sequence, the range and the identifier. */
    record Handed(CharSequence text, int from, int to, String value) {
    }

    /** What a planted value adds. */
    static final String WRONG = "A";

    private static volatile Plant plant;
    private static final ThreadLocal<Map<String, Integer>> CASE = new ThreadLocal<>();
    private static final ThreadLocal<Map<Object, String>> SITES = ThreadLocal.withInitial(IdentityHashMap::new);
    private static final Map<String, Integer> COUNTED = new TreeMap<>();

    private Entries() {
    }

    /** Plants {@code plant}, or none where it is null, for the entry points asked from now on. */
    static void plant(Plant plant) {
        Entries.plant = plant;
    }

    /** Begins a case, whose entry points asked are counted until {@link #end}, and whose formats are its own. */
    static void begin() {
        CASE.set(new TreeMap<>());
        SITES.get().clear();
    }

    /** Ends the case {@link #begin} began, answering how often each entry point was asked in it. */
    static Map<String, Integer> end() {
        Map<String, Integer> asked = CASE.get();
        CASE.remove();
        SITES.get().clear();
        return asked == null ? Map.of() : asked;
    }

    /** {@code format}, registered as made for {@code site}: what each call of it is counted under. */
    static IdentifierFormat at(String site, IdentifierFormat format) {
        if (format == IdentifierFormat.STANDARD) {
            throw new IllegalStateException("fault of the reader: the constant registered as " + site);
        }
        SITES.get().put(format, site);
        return format;
    }

    /** How often each entry point was asked since {@link #reset}, by the name counted. */
    static synchronized Map<String, Integer> counted() {
        return Map.copyOf(COUNTED);
    }

    static synchronized void reset() {
        COUNTED.clear();
    }

    /** The site of a call: the constant, a form, or a format the reader registered; or none, a fault of the reader. */
    private static String site(Object called) {
        if (called == IdentifierFormat.STANDARD) {
            return "standard";
        }
        if (called instanceof Normalization) {
            return "form";
        }
        return SITES.get().getOrDefault(called, "unregistered");
    }

    private static synchronized void told(String name) {
        COUNTED.merge(name, 1, Integer::sum);
        Map<String, Integer> asked = CASE.get();
        if (asked != null) {
            asked.merge(name, 1, Integer::sum);
        }
    }

    private static boolean planted(String name, Kind kind) {
        Plant p = plant;
        return p != null && p.name().equals(name) && p.kind() == kind;
    }

    /**
     * The method of the signature {@code name}, called of {@code called} with {@code args} through its handle; its range
     * moved, or its refusal made wrong, where that is planted. Answers what it answers, and throws what it throws.
     */
    @SuppressWarnings("unchecked")
    private static <T> T call(String name, Object called, Object... args) {
        String host = host(name, args);
        Plant p = plant;
        boolean swap = p != null && p.kind() == Kind.SWAP && p.name().equals(name + host);
        MethodHandle handle = HANDLES.get(swap ? sibling(name) : name);
        if (handle == null) {
            throw new IllegalStateException("fault of the reader: no method " + name);
        }
        // The name counted is that of the method the handle calls, as reflection gives it, and not the name asked:
        // a handle taken under another name counts that other name.
        String made = MADE.get(handle);
        Object[] all = new Object[args.length + 1];
        all[0] = called;
        System.arraycopy(args, 0, all, 1, args.length);
        if (RANGED.contains(name) && p != null && p.name().equals(name + host)) {
            CharSequence text = (CharSequence) args[0];
            int from = (int) args[1];
            int to = (int) args[2];
            switch (p.kind()) {
                case PEEK -> {
                    // A read that looks one past each end of its range, which only a recording's judgement sees.
                    if (text instanceof HubVectorsTest.Recording) {
                        if (from > 0) {
                            text.charAt(from - 1);
                        }
                        if (to < text.length()) {
                            text.charAt(to);
                        }
                    }
                }
                case FROM_ZERO -> all[2] = 0;
                case TO_END -> all[3] = text.length();
                default -> {
                }
            }
        }
        told(made + host + "@" + site(called));
        if (p != null && p.kind() == Kind.CALLS && p.name().equals(name + host) && SIBLINGS.containsKey(name)) {
            return (T) refusing(name, all);
        }
        try {
            return (T) handle.invokeWithArguments(all);
        } catch (RuntimeException e) {
            throw planted(name + host, Kind.REFUSAL) ? wrong(e) : e;
        } catch (Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Another method of the same type as the one of {@code name}, its class, parameters and answer, whose handle a planted
     * swap calls in its place: the first such in the order of signatures, or the method itself where it has none.
     */
    static String sibling(String name) {
        MethodType type = HANDLES.get(name).type();
        return HANDLES.entrySet().stream().filter(e -> !e.getKey().equals(name) && e.getValue().type().equals(type))
                .map(Map.Entry::getKey).findFirst().orElse(name);
    }

    /** The raising read each quiet read and check answers as, by its signature. */
    private static final Map<String, String> SIBLINGS = Map.of(
            "tryReadIdentifier(CharSequence)", "readIdentifier(CharSequence)",
            "tryReadIdentifier(CharSequence, int, int)", "readIdentifier(CharSequence, int, int)",
            "tryReadString(CharSequence)", "readString(CharSequence)",
            "tryReadString(CharSequence, int, int)", "readString(CharSequence, int, int)",
            "tryReadValue(CharSequence, IdentifierValue)", "readValue(CharSequence, IdentifierValue)",
            "tryReadValue(CharSequence, int, int, IdentifierValue)", "readValue(CharSequence, int, int, IdentifierValue)",
            "isValid(CharSequence)", "readString(CharSequence)",
            "isValid(CharSequence, int, int)", "readString(CharSequence, int, int)",
            "isWritable(CharSequence)", "readString(CharSequence)",
            "isWritable(CharSequence, int, int)", "readString(CharSequence, int, int)");

    /**
     * A quiet read planted to refuse as a library would that called its refusal and caught the library's exception:
     * the raising read of the same arguments, uncounted, its refusal caught as the quiet answer. A refusal that fails
     * where called is not the library's exception, and passes through.
     */
    private static Object refusing(String name, Object[] all) {
        boolean check = name.startsWith("is");
        try {
            Object read = HANDLES.get(SIBLINGS.get(name)).invokeWithArguments(all);
            return check ? Boolean.TRUE : Optional.of(read);
        } catch (IdentifierParserException e) {
            return check ? Boolean.FALSE : Optional.empty();
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** The class of the text, where the method of {@code name} takes a {@code CharSequence} first; or nothing. */
    private static String host(String name, Object[] args) {
        return TEXTS.contains(name) ? "[" + args[0].getClass().getSimpleName() + "]" : "";
    }

    /** The handle of each public method of a format and of a form that takes something, by its signature. */
    private static final Map<String, MethodHandle> HANDLES = new TreeMap<>();

    /** The signature of the method each handle calls, by reflection of the handle itself. */
    private static final Map<MethodHandle, String> MADE = new IdentityHashMap<>();

    /** The signatures of the methods that take a {@code CharSequence} first, and of those that read a range. */
    private static final Set<String> TEXTS = new TreeSet<>();
    private static final Set<String> RANGED = new TreeSet<>();

    static {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        for (Class<?> type : List.of(IdentifierFormat.class, Normalization.class)) {
            for (Method m : methods(type)) {
                String signature = (type == Normalization.class ? "Normalization." : "") + signature(m);
                try {
                    MethodHandle handle = lookup.unreflect(m);
                    HANDLES.put(signature, handle);
                    Method of = MethodHandles.reflectAs(Method.class, handle);
                    MADE.put(handle, (of.getDeclaringClass() == Normalization.class ? "Normalization." : "")
                            + signature(of));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
                Class<?>[] types = m.getParameterTypes();
                if (types[0] == CharSequence.class) {
                    TEXTS.add(signature);
                }
                if (types.length >= 3 && types[1] == int.class && types[2] == int.class) {
                    RANGED.add(signature);
                }
            }
        }
    }

    /** The public methods {@code type} declares itself, of an instance, that take something, but bridges. */
    static List<Method> methods(Class<?> type) {
        return Stream.of(type.getMethods()).filter(m -> m.getDeclaringClass() == type
                && !Modifier.isStatic(m.getModifiers()) && m.getParameterCount() > 0 && !m.isBridge()
                && !m.isSynthetic()).toList();
    }

    /** The signature of {@code m}: its name and the simple names of its parameters' types. */
    static String signature(Method m) {
        return m.getName() + Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName)
                .collect(Collectors.joining(", ", "(", ")"));
    }

    /** The signatures of the handles found by reflection, which {@link #NAMES} and {@link #FORMS} must be. */
    static Set<String> reflected() {
        return Set.copyOf(HANDLES.keySet());
    }

    /** The signature of the method each handle calls, by the name it is looked up under. */
    static Map<String, String> handled() {
        Map<String, String> handled = new TreeMap<>();
        HANDLES.forEach((name, handle) -> {
            Method m = MethodHandles.reflectAs(Method.class, handle);
            handled.put(name, (m.getDeclaringClass() == Normalization.class ? "Normalization." : "") + signature(m));
        });
        return handled;
    }

    /** The signatures of {@code counted}, names counted with the class of their text and their site. */
    static Set<String> bases(Set<String> counted) {
        Set<String> bases = new TreeSet<>();
        counted.forEach(name -> bases.add(name.replaceFirst("(\\[\\w+])?@\\w+$", "")));
        return bases;
    }

    /** The entry points that read a range, which a plant may read from 0 or to the end of the text. */
    static Set<String> ranged() {
        return Set.copyOf(RANGED);
    }

    /** A refusal other than {@code e} in one part: an index or a count one more. */
    private static RuntimeException wrong(RuntimeException e) {
        return switch (e) {
            case IdentifierSyntaxException s -> new IdentifierSyntaxException(s.rule(), s.index() + 1);
            case IdentifierConstraintException c -> new IdentifierConstraintException(c.constraint(), c.bound(),
                    c.count() + 1);
            case IdentifierLimitException l -> new IdentifierLimitException(l.limit(), l.bound(), l.index() + 1);
            case HubVectorsTest.Told t -> t.wrong();
            default -> e;
        };
    }

    private static String text(String name, String read) {
        return planted(name, Kind.VALUE) ? read + WRONG : planted(name, Kind.COPY) ? new String(read.toCharArray()) : read;
    }

    private static Handed handed(String name, Handed read) {
        return planted(name, Kind.VALUE) ? new Handed(read.text(), read.from(), read.to(), read.value() + WRONG) : read;
    }

    private static boolean check(String name, boolean answer) {
        return planted(name, answer ? Kind.VALUE : Kind.REFUSAL) != answer;
    }

    private static Optional<String> quiet(String name, Optional<String> read) {
        return read.isPresent() ? read.map(t -> text(name, t))
                : planted(name, Kind.REFUSAL) ? Optional.of(WRONG) : read;
    }

    private static Optional<Handed> quietHanded(String name, Optional<Handed> read) {
        return read.isPresent() ? read.map(h -> handed(name, h))
                : planted(name, Kind.REFUSAL) ? Optional.of(new Handed("", 0, 0, WRONG)) : read;
    }

    private static String hosted(String name, CharSequence text) {
        return name + "[" + text.getClass().getSimpleName() + "]";
    }

    // ---- The entry points of a format, one for each of its methods ----

    static String readIdentifier(IdentifierFormat f, CharSequence text) {
        String n = "readIdentifier(CharSequence)";
        return text(hosted(n, text), call(n, f, text));
    }

    static String readIdentifier(IdentifierFormat f, CharSequence text, int from, int to) {
        String n = "readIdentifier(CharSequence, int, int)";
        return text(hosted(n, text), call(n, f, text, from, to));
    }

    static String readString(IdentifierFormat f, CharSequence text) {
        String n = "readString(CharSequence)";
        return text(hosted(n, text), call(n, f, text));
    }

    static String readString(IdentifierFormat f, CharSequence text, int from, int to) {
        String n = "readString(CharSequence, int, int)";
        return text(hosted(n, text), call(n, f, text, from, to));
    }

    static Handed readValue(IdentifierFormat f, CharSequence text, IdentifierValue<Handed> value) {
        String n = "readValue(CharSequence, IdentifierValue)";
        return handed(hosted(n, text), call(n, f, text, value));
    }

    static Handed readValue(IdentifierFormat f, CharSequence text, int from, int to, IdentifierValue<Handed> value) {
        String n = "readValue(CharSequence, int, int, IdentifierValue)";
        return handed(hosted(n, text), call(n, f, text, from, to, value));
    }

    static Optional<String> tryReadIdentifier(IdentifierFormat f, CharSequence text) {
        String n = "tryReadIdentifier(CharSequence)";
        return quiet(hosted(n, text), call(n, f, text));
    }

    static Optional<String> tryReadIdentifier(IdentifierFormat f, CharSequence text, int from, int to) {
        String n = "tryReadIdentifier(CharSequence, int, int)";
        return quiet(hosted(n, text), call(n, f, text, from, to));
    }

    static Optional<String> tryReadString(IdentifierFormat f, CharSequence text) {
        String n = "tryReadString(CharSequence)";
        return quiet(hosted(n, text), call(n, f, text));
    }

    static Optional<String> tryReadString(IdentifierFormat f, CharSequence text, int from, int to) {
        String n = "tryReadString(CharSequence, int, int)";
        return quiet(hosted(n, text), call(n, f, text, from, to));
    }

    static Optional<Handed> tryReadValue(IdentifierFormat f, CharSequence text, IdentifierValue<Handed> value) {
        String n = "tryReadValue(CharSequence, IdentifierValue)";
        return quietHanded(hosted(n, text), call(n, f, text, value));
    }

    static Optional<Handed> tryReadValue(IdentifierFormat f, CharSequence text, int from, int to,
                                         IdentifierValue<Handed> value) {
        String n = "tryReadValue(CharSequence, int, int, IdentifierValue)";
        return quietHanded(hosted(n, text), call(n, f, text, from, to, value));
    }

    static boolean isValid(IdentifierFormat f, CharSequence text) {
        String n = "isValid(CharSequence)";
        return check(hosted(n, text), call(n, f, text));
    }

    static boolean isValid(IdentifierFormat f, CharSequence text, int from, int to) {
        String n = "isValid(CharSequence, int, int)";
        return check(hosted(n, text), call(n, f, text, from, to));
    }

    static boolean isWritable(IdentifierFormat f, CharSequence text) {
        String n = "isWritable(CharSequence)";
        return check(hosted(n, text), call(n, f, text));
    }

    static boolean isWritable(IdentifierFormat f, CharSequence text, int from, int to) {
        String n = "isWritable(CharSequence, int, int)";
        return check(hosted(n, text), call(n, f, text, from, to));
    }

    static void write(IdentifierFormat f, StringBuilder sink, String text) {
        String n = "write(StringBuilder, String)";
        if (planted(n, Kind.CLEAR)) {
            sink.setLength(0);
        }
        try {
            call(n, f, sink, text);
        } catch (RuntimeException e) {
            if (planted(n, Kind.SINK)) {
                sink.append(WRONG);
            }
            throw e;
        }
        if (planted(n, Kind.VALUE)) {
            sink.append(WRONG);
        }
    }

    // ---- The entry points of a form ----

    static String apply(Normalization form, String text) {
        String n = "Normalization.apply(String)";
        return text(n, call(n, form, text));
    }

    static String apply(Normalization form, CharSequence text, int from, int to) {
        String n = "Normalization.apply(CharSequence, int, int)";
        return text(hosted(n, text), call(n, form, text, from, to));
    }

    static boolean isNormalized(Normalization form, CharSequence text) {
        String n = "Normalization.isNormalized(CharSequence)";
        return check(hosted(n, text), call(n, form, text));
    }

    static boolean isNormalized(Normalization form, CharSequence text, int from, int to) {
        String n = "Normalization.isNormalized(CharSequence, int, int)";
        return check(hosted(n, text), call(n, form, text, from, to));
    }
}
