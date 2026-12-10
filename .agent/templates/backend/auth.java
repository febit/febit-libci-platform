/*
  Paradigm sample · Resource authorization
  Related design: domain/permissions + spec-libci-arch
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}, {{resourceType}}; Xxx names the aggregate.
  Constraints:
  - ResourceType must match XxxAccess.resource(); child resources need a resolver in AuthingCache.
  - PROJECT treats instanceId as the project id; child resources resolve their project id before role lookup.
  - accountId() requires an account subject; machine subjects must not become account ids.
*/
package {{basePackage}}.{{appModule}}.auth;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import {{basePackage}}.common.auth.Auths;
import {{basePackage}}.common.auth.PermissionAuthService;
import {{basePackage}}.common.domain.access.Access;
import {{basePackage}}.common.domain.access.ProjectRole;
import {{basePackage}}.common.domain.access.XxxAccess;
import {{basePackage}}.common.domain.auth.AppAuth;
import {{basePackage}}.{{appModule}}.util.XxxErrors;

@Service
@RequiredArgsConstructor
@Accessors(fluent = true)
public class XxxAuthing {

    @Getter
    public final ProjectResource<{{idType}}, XxxAccess> xxx =
            new ProjectResource<>({{resourceType}});

    private final AppAuth auth;
    private final AuthingCache cache;
    private final PermissionAuthService permissionAuthService;

    public boolean isAdmin() {
        return permissionAuthService.isAdmin(auth);
    }

    public long accountId() {
        var accountId = Auths.accountIdOf(auth);
        if (accountId == null) {
            throw XxxErrors.XXX_ACCESS_DENIED.exception(
                    "No account behind subject: {0}", auth.identifier()
            );
        }
        return accountId;
    }

    private boolean has(XxxAccess access, @Nullable Long projectId) {
        if (projectId == null) {
            return false;
        }
        if (isAdmin()) {
            return true;
        }
        var accountId = Auths.accountIdOf(auth);
        if (accountId == null) {
            return false;
        }
        var roles = cache.projectRoleOf(projectId, accountId);
        return roles.stream().anyMatch(role -> role.has(access));
    }

    public final class ProjectResource<I, A extends Access> {

        private final ResourceType resourceType;

        ProjectResource(ResourceType resourceType) {
            this.resourceType = resourceType;
        }

        public void ensure(A access, I instanceId) {
            var projectId = cache.resolveProjectId(resourceType, instanceId);
            XxxErrors.XXX_ACCESS_DENIED.whenFalse(
                    has(access, projectId),
                    "No access {0} on domain {1} instance {2}",
                    access.getValue(), resourceType.getValue(), instanceId
            );
        }

        public boolean has(A access, I instanceId) {
            var projectId = cache.resolveProjectId(resourceType, instanceId);
            return XxxAuthing.this.has(access, projectId);
        }
    }
}
