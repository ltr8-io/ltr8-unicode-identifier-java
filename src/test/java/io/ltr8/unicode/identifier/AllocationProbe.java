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

import com.sun.management.ThreadMXBean;

import java.lang.management.ManagementFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The bytes a call allocates on the calling thread, from HotSpot's per-thread counter, as the family's other Java
 * libraries measure them.
 *
 * <p>It is run in the interpreter ({@code -Xint}, the build's {@code parseAllocation} task), which allocates exactly what
 * the bytecode does, the same on every run. Compiled code only allocates less: C2 removes an object it proves unneeded, at
 * one call site and not another, so a compiled figure moves with what was inlined. The first calls are not counted: they
 * link the call sites and initialise the classes.
 */
final class AllocationProbe {

    /** Keeps each call's result reachable to the end of the loop, so nothing measured is optimised away. */
    static volatile Object sink;

    private static final int WARM_UP = 200;
    private static final int ITERATIONS = 1_000;

    private AllocationProbe() {
    }

    static boolean supported() {
        return ManagementFactory.getThreadMXBean() instanceof ThreadMXBean bean && bean.isThreadAllocatedMemoryEnabled();
    }

    /** Holds {@code call} to the bytes {@code reference} allocates, and no more or fewer. */
    static void noneBeyond(String entry, Runnable call, Runnable reference) {
        long total = bytesPerCall(call);
        long own = bytesPerCall(reference);
        System.out.printf("%-56s %6d %6d%n", entry, total, own);
        assertEquals(own, total, entry + ", in bytes a call");
    }

    /** Holds {@code call} to no bytes at all. */
    static void none(String entry, Runnable call) {
        noneBeyond(entry, call, () -> sink = null);
    }

    /** Bytes per call of {@code work}, net of the loop's own: an empty run of the same shape is subtracted. */
    private static long bytesPerCall(Runnable work) {
        Runnable empty = () -> sink = null;
        for (int i = 0; i < WARM_UP; i++) {
            work.run();
            empty.run();
        }
        long overhead = allocatedBy(empty);
        long measured = allocatedBy(work);
        sink = null;
        return Math.round((measured - overhead) / (double) ITERATIONS);
    }

    private static long allocatedBy(Runnable work) {
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < ITERATIONS; i++) {
            work.run();
        }
        return bean.getCurrentThreadAllocatedBytes() - before;
    }
}
