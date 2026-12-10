/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.tabletest.junit.TableTest;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CleanupEtcdSupportPartitionTest {

    @TableTest("""
            size   | batch  | expect
            0      | 3      | ""
            1      | 3      | 1
            3      | 3      | 3
            4      | 3      | 3,1
            7      | 3      | 3,3,1
            9      | 3      | 3,3,3
            """)
    void partition_splitsIntoSafeBatches(int size, int batch, String expect) {
        var items = IntStream.range(0, size).boxed().toList();

        var batches = CleanupEtcdSupport.partition(items, batch);

        assertEquals(parseSizes(expect), batches.stream().map(List::size).toList());
        assertEquals(items, batches.stream().flatMap(List::stream).toList());
    }

    private static List<Integer> parseSizes(String expect) {
        return expect.isBlank()
                ? List.of()
                : Arrays.stream(expect.split(",")).map(Integer::parseInt).toList();
    }
}
