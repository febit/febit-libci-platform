/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import org.febit.lang.jackson.JacksonStandard;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GiteaModelDeserializationTest {

    /**
     * Must mirror {@code gitea.config.JsonMapperHolder}: standard mapper + SNAKE_CASE.
     */
    private static final ObjectMapper MAPPER = JacksonStandard.standard(JsonMapper.builder())
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();

    private static <T> T parse(String json, Class<T> type) {
        return MAPPER.readValue(json, type);
    }

    @Test
    void permission() {
        var permission = parse("""
                {"admin": true, "pull": true, "push": false}""", GiteaPermission.class);

        assertTrue(permission.admin());
        assertTrue(permission.pull());
        assertFalse(permission.push());
    }

    @Test
    void label() {
        var label = parse("""
                        {"id": 3, "name": "bug", "color": "#ff0000", "exclusive": true, "is_archived": false}""",
                GiteaLabel.class);

        assertEquals(3L, label.id());
        assertEquals("bug", label.name());
        assertEquals("#ff0000", label.color());
        assertTrue(label.exclusive());
        assertFalse(label.isArchived());
    }

    @Test
    void externalWiki() {
        var wiki = parse("""
                {"external_wiki_url": "https://wiki.example"}""", GiteaExternalWiki.class);

        assertEquals("https://wiki.example", wiki.externalWikiUrl());
    }

    @Test
    void milestone() {
        var milestone = parse("""
                        {"id": 1, "title": "v1", "state": "open", "open_issues": 2, "closed_issues": 1}""",
                GiteaMilestone.class);

        assertEquals(1L, milestone.id());
        assertEquals("v1", milestone.title());
        assertEquals("open", milestone.state());
        assertEquals(2L, milestone.openIssues());
        assertEquals(1L, milestone.closedIssues());
    }

    @Test
    void organization() {
        var org = parse("""
                        {"id": 9, "name": "acme", "username": "acme", "full_name": "Acme Inc", "visibility": "public"}""",
                GiteaOrganization.class);

        assertEquals(9L, org.id());
        assertEquals("acme", org.name());
        assertEquals("Acme Inc", org.fullName());
        assertEquals("public", org.visibility());
    }

    @Test
    void internalTracker() {
        var tracker = parse("""
                {"enable_time_tracker": true, "enable_issue_dependencies": false,
                 "allow_only_contributors_to_track_time": true}""", GiteaInternalTracker.class);

        assertTrue(tracker.enableTimeTracker());
        assertFalse(tracker.enableIssueDependencies());
        assertTrue(tracker.allowOnlyContributorsToTrackTime());
    }

    @Test
    void externalTracker() {
        var tracker = parse("""
                {"external_tracker_url": "https://tracker.example",
                 "external_tracker_style": "numeric",
                 "external_tracker_format": "https://tracker.example/{index}",
                 "external_tracker_regexp_pattern": "#(\\\\d+)"}""", GiteaExternalTracker.class);

        assertEquals("https://tracker.example", tracker.externalTrackerUrl());
        assertEquals("numeric", tracker.externalTrackerStyle());
        assertEquals("https://tracker.example/{index}", tracker.externalTrackerFormat());
        assertEquals("#(\\d+)", tracker.externalTrackerRegexpPattern());
    }

    @Test
    void team() {
        var team = parse("""
                {"id": 5, "name": "devs", "permission": "write", "units": ["repo.code", "repo.issues"],
                 "units_map": {"repo.code": "read"}}""", GiteaTeam.class);

        assertEquals(5L, team.id());
        assertEquals("devs", team.name());
        assertEquals("write", team.permission());
        assertThat(team.units()).containsExactly("repo.code", "repo.issues");
        assertThat(team.unitsMap()).containsEntry("repo.code", "read");
        assertNull(team.organization());
    }

    @Test
    void repoTransfer() {
        var transfer = parse("""
                {"teams": [{"id": 5, "name": "devs"}]}""", GiteaRepoTransfer.class);

        assertThat(transfer.teams()).hasSize(1);
        assertEquals("devs", transfer.teams().get(0).name());
        assertNull(transfer.doer());
        assertNull(transfer.recipient());
    }

    @Test
    void verification() {
        var verification = parse("""
                        {"payload": "p", "reason": "valid", "signature": "sig", "verified": true,
                         "signer": {"email": "a@example", "name": "Alice", "username": "alice"}}""",
                GiteaVerification.class);

        assertEquals("p", verification.payload());
        assertEquals("valid", verification.reason());
        assertEquals("sig", verification.signature());
        assertTrue(verification.verified());
        assertEquals("alice", verification.signer().username());
    }

    @Test
    void commitDetailNestedRecords() {
        var detail = parse("""
                {"author": {"name": "Alice", "email": "a@example", "date": "2026-01-02T03:04:05Z"},
                 "committer": {"name": "Bob", "email": "b@example", "date": "2026-01-02T03:05:06Z"},
                 "message": "fix: bug",
                 "files": [{"filename": "a.txt", "status": "added"}],
                 "stats": {"additions": 1, "deletions": 2, "total": 3}}""", GiteaCommit.Detail.class);

        assertEquals("fix: bug", detail.message());
        assertEquals("Alice", detail.author().name());
        assertEquals(Instant.parse("2026-01-02T03:04:05Z"), detail.author().date());
        assertEquals("b@example", detail.committer().email());
        assertNull(detail.tree());
        assertNull(detail.verification());
    }

    @Test
    void commitFileAndStats() {
        var file = parse("""
                {"filename": "a.txt", "status": "added"}""", GiteaCommit.File.class);
        var stats = parse("""
                {"additions": 1, "deletions": 2, "total": 3}""", GiteaCommit.Stats.class);

        assertEquals("a.txt", file.filename());
        assertEquals("added", file.status());
        assertEquals(1L, stats.additions());
        assertEquals(2L, stats.deletions());
        assertEquals(3L, stats.total());
    }

    @Test
    void collaboratorFormOmitsNullsAndSupportsToBuilder() {
        var form = GiteaCollaboratorForm.builder()
                .permission("write")
                .build();

        assertEquals("{\"permission\":\"write\"}", MAPPER.writeValueAsString(form));
        assertEquals("admin", form.toBuilder().permission("admin").build().permission());

        var empty = GiteaCollaboratorForm.builder().build();
        assertEquals("{}", MAPPER.writeValueAsString(empty));
    }

    @Test
    void unknownFieldsAreIgnored() {
        var permission = parse("""
                {"admin": true, "unknown_field": "ignored"}""", GiteaPermission.class);

        assertTrue(permission.admin());
        assertNull(permission.pull());
    }

    @Test
    void unitsListAndMapAreIndependent() {
        var team = new GiteaTeam(null, null, 1L, null, "devs", null, null,
                List.of("repo.code"), Map.of("repo.code", "read"), null);

        assertThat(team.units()).containsExactly("repo.code");
        assertThat(team.unitsMap()).containsOnlyKeys("repo.code");
    }
}
