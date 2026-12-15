/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import org.tabletest.junit.TableTest;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.workflow.StageFate;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RunWhenTest {

    @TableTest("""
            Scenario          | when       | fate   | expectSkip
            on success/fine   | ON_SUCCESS | FINE   | false
            on success/fail   | ON_SUCCESS | FAIL   | true
            on success/cancel | ON_SUCCESS | CANCEL | true
            manual/fine       | MANUAL     | FINE   | false
            manual/fail       | MANUAL     | FAIL   | true
            manual/cancel     | MANUAL     | CANCEL | true
            always/fine       | ALWAYS     | FINE   | false
            always/fail       | ALWAYS     | FAIL   | false
            always/cancel     | ALWAYS     | CANCEL | true
            on failure/fine   | ON_FAILURE | FINE   | true
            on failure/fail   | ON_FAILURE | FAIL   | false
            on failure/cancel | ON_FAILURE | CANCEL | true
            delayed/fine      | DELAYED    | FINE   | false
            delayed/fail      | DELAYED    | FAIL   | true
            delayed/cancel    | DELAYED    | CANCEL | true
            never/fine        | NEVER      | FINE   | true
            never/fail        | NEVER      | FAIL   | true
            never/cancel      | NEVER      | CANCEL | true
            """)
    void skipsByFate(RunWhen when, StageFate fate, boolean expectSkip) {
        assertThat(when.shouldSkipByFate(fate))
                .as("when=%s fate=%s", when, fate)
                .isEqualTo(expectSkip);
    }

    @TableTest("""
            Scenario   | spec       | expectWhen
            on success | ON_SUCCESS | ON_SUCCESS
            manual     | MANUAL     | MANUAL
            always     | ALWAYS     | ALWAYS
            on failure | ON_FAILURE | ON_FAILURE
            delayed    | DELAYED    | DELAYED
            never      | NEVER      | NEVER
            """)
    void mapsFromSpec(JobSpec.When spec, RunWhen expectWhen) {
        assertThat(RunWhen.of(spec)).as("of(%s)", spec).isEqualTo(expectWhen);
    }

    @TableTest("""
            Scenario   | when       | expectFlags
            on success | ON_SUCCESS | onSuccess
            manual     | MANUAL     | manual
            always     | ALWAYS     | always
            on failure | ON_FAILURE | onFailure
            delayed    | DELAYED    | delayed
            never      | NEVER      | never
            """)
    void reportsFlags(RunWhen when, String expectFlags) {
        var flags = new ArrayList<String>();
        if (when.isOnSuccess()) {
            flags.add("onSuccess");
        }
        if (when.isManual()) {
            flags.add("manual");
        }
        if (when.isAlways()) {
            flags.add("always");
        }
        if (when.isOnFailure()) {
            flags.add("onFailure");
        }
        if (when.isDelayed()) {
            flags.add("delayed");
        }
        if (when.isNever()) {
            flags.add("never");
        }
        assertThat(flags).as("flags of %s", when).isEqualTo(List.of(expectFlags.split(",")));
    }

    @TableTest("""
            Scenario   | when       | expectValue
            on success | ON_SUCCESS | on_success
            manual     | MANUAL     | manual
            always     | ALWAYS     | always
            on failure | ON_FAILURE | on_failure
            delayed    | DELAYED    | delayed
            never      | NEVER      | never
            """)
    void reportsWireValue(RunWhen when, String expectValue) {
        assertThat(when.getValue()).as("value of %s", when).isEqualTo(expectValue);
    }
}
