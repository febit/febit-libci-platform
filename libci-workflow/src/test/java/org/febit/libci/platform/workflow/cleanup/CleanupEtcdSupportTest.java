/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.options.GetOption;
import io.etcd.jetcd.test.EtcdClusterExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.config.EtcdProps;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.store.HoldoutStore;
import org.febit.libci.platform.workflow.store.StoreCodecs;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CleanupEtcdSupportTest {

    @RegisterExtension
    static final EtcdClusterExtension cluster = EtcdClusterExtension.builder()
            .withClusterName("cleanup-etcd")
            .withNodes(1)
            .withImage("quay.io/coreos/etcd:v3.5.14")
            .build();

    static final AtomicLong pidGen = new AtomicLong(2000);

    static Client client;
    static EtcdFactory factory;
    static CleanupEtcdSupport support;

    @BeforeAll
    static void wire() {
        client = Client.builder().endpoints(cluster.clientEndpoints()).build();
        factory = new EtcdFactory(client, new SimpleMeterRegistry(), new EtcdProps(
                List.of(URI.create("http://localhost:2379")), null, null, "libci",
                3000L, 10_000L, 5_000L, 10_000L));
        support = new CleanupEtcdSupport(client, factory);
    }

    private static PipelineStub pipe() {
        return PipelineStub.of(pidGen.getAndIncrement());
    }

    private static String pipelineKey(long pid) {
        return "/running/pipelines/" + pid;
    }

    private static String cleanupKey(long pid) {
        return pipelineKey(pid) + "/cleanup";
    }

    private static String jobKey(long pid, int jobIid) {
        return "/running/jobs/" + pid + "/stage/1/job/" + jobIid;
    }

    private static String stageKey(long pid, int stageIid) {
        return "/running/stages/" + pid + "/stage/" + stageIid;
    }

    private static String relationKey(long pid, int jobIid, int depJobIid) {
        return "/running/relations/" + pid + "/" + jobIid + "/" + depJobIid;
    }

    private static String holdoutRelationKey(long pid, int jobIid, int depJobIid) {
        return "/holdouts/relations/" + pid + "/" + jobIid + "/" + depJobIid;
    }

    private static String holdoutJobKey(long pid, int jobIid) {
        return "/holdouts/jobs/" + pid + "/stage/1/job/" + jobIid;
    }

    private static String holdoutStageKey(long pid, int stageIid) {
        return "/holdouts/stages/" + pid + "/stage/" + stageIid;
    }

    private static void put(String key) {
        client.getKVClient().put(
                ByteSequence.from(key, StandardCharsets.UTF_8),
                ByteSequence.from("v", StandardCharsets.UTF_8)
        ).join();
    }

    private static boolean exists(String key) {
        return client.getKVClient().get(
                ByteSequence.from(key, StandardCharsets.UTF_8)
        ).join().getCount() > 0;
    }

    private static long count(String prefix) {
        var opt = GetOption.builder().isPrefix(true).build();
        return client.getKVClient().get(
                ByteSequence.from(prefix, StandardCharsets.UTF_8), opt
        ).join().getCount();
    }

    private static long pipelineRevision(PipelineStub stub) {
        var key = StoreCodecs.PIPELINE.key().encode(stub);
        return client.getKVClient().get(key).join().getKvs().getFirst().getModRevision();
    }

    @Test
    void migratesSmallExecutionAndDeletesRunning() {
        var stub = pipe();
        var pid = stub.pipelineId();
        put(pipelineKey(pid));
        put(cleanupKey(pid));
        put(jobKey(pid, 1));
        put(jobKey(pid, 2));
        put(stageKey(pid, 1));
        put(relationKey(pid, 1, 2));
        var rev = pipelineRevision(stub);

        assertTrue(support.copyToHoldout(stub, rev));

        assertFalse(exists(pipelineKey(pid)));
        assertFalse(exists(cleanupKey(pid)));
        assertFalse(exists(relationKey(pid, 1, 2)));
        assertTrue(exists(Keys.Schemas.HOLDOUT_PIPELINE.format(stub)));
        assertTrue(exists(Keys.Schemas.HOLDOUT_PIPELINE.format(stub) + "/cleanup"));
        assertTrue(exists(holdoutJobKey(pid, 1)));
        assertTrue(exists(holdoutJobKey(pid, 2)));
        assertTrue(exists(holdoutStageKey(pid, 1)));
        assertTrue(exists(holdoutRelationKey(pid, 1, 2)));
    }

    @Test
    void migratesLargeExecutionInBatches() {
        var stub = pipe();
        var pid = stub.pipelineId();
        put(pipelineKey(pid));
        for (int i = 1; i <= 200; i++) {
            put(jobKey(pid, i));
        }
        var rev = pipelineRevision(stub);

        assertTrue(support.copyToHoldout(stub, rev));

        assertFalse(exists(pipelineKey(pid)));
        assertTrue(exists(Keys.Schemas.HOLDOUT_PIPELINE.format(stub)));
        assertEquals(200, count("/holdouts/jobs/" + pid + "/"));
    }

    @Test
    void casConflict_leavesHalfCopyInvisibleToSync_thenRetryConverges() {
        var stub = pipe();
        var pid = stub.pipelineId();
        var holdoutStore = new HoldoutStore(client, factory);
        var before = holdoutStore.countPipelines();
        put(pipelineKey(pid));
        for (int i = 1; i <= 100; i++) {
            put(jobKey(pid, i));
        }
        var rev = pipelineRevision(stub);

        assertFalse(support.copyToHoldout(stub, rev + 1));

        assertTrue(exists(pipelineKey(pid)));
        assertEquals(100, count("/holdouts/jobs/" + pid + "/"));
        assertFalse(exists(Keys.Schemas.HOLDOUT_PIPELINE.format(stub)));
        assertNull(holdoutStore.find(stub));
        assertEquals(before, holdoutStore.countPipelines());

        assertTrue(support.copyToHoldout(stub, rev));

        assertFalse(exists(pipelineKey(pid)));
        assertTrue(exists(Keys.Schemas.HOLDOUT_PIPELINE.format(stub)));
        assertEquals(100, count("/holdouts/jobs/" + pid + "/"));
    }

    @Test
    void returnsFalseWithoutRunningData() {
        var stub = pipe();

        assertFalse(support.copyToHoldout(stub, 0L));
    }

    @Test
    void detectsChildrenAddedAfterSnapshot() {
        var stub = pipe();
        var pid = stub.pipelineId();
        put(pipelineKey(pid));
        put(jobKey(pid, 1));

        var snapshot = support.readChildren(stub);

        assertNotNull(snapshot);
        assertTrue(support.sameChildren(stub, snapshot));

        put(jobKey(pid, 2));

        assertFalse(support.sameChildren(stub, snapshot));
    }

    @Test
    void detectsChildrenModifiedAfterSnapshot() {
        var stub = pipe();
        var pid = stub.pipelineId();
        put(pipelineKey(pid));
        put(jobKey(pid, 1));

        var snapshot = support.readChildren(stub);

        assertNotNull(snapshot);
        put(jobKey(pid, 1));

        assertFalse(support.sameChildren(stub, snapshot));
    }

    @Test
    void keepsChildrenAppearingAfterTheSnapshot() throws Exception {
        var stub = pipe();
        var pid = stub.pipelineId();
        put(pipelineKey(pid));
        for (int i = 1; i <= 200; i++) {
            put(jobKey(pid, i));
        }
        var rev = pipelineRevision(stub);
        var lateKey = jobKey(pid, 999);

        var writer = Thread.ofPlatform().start(() -> {
            for (int i = 0; i < 200; i++) {
                if (exists(holdoutJobKey(pid, 1))) {
                    break;
                }
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            put(lateKey);
        });

        support.copyToHoldout(stub, rev);
        writer.join();

        assertTrue(exists(lateKey));
    }
}
