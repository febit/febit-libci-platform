/*
  Paradigm sample · Backend layers · Permission-resource action enum (*Access, implements Access)
  Related design: domain/permissions + spec-libci-arch
  Nature: real reference Java skeleton (Xxx is a placeholder entity)
  Placeholders: {{basePackage}}, {{appModule}}, {{resourceType}}; Xxx names the aggregate.
  Constraints:
  - The enum and *Authing live in separate packages; the enum is stable and referenceable across modules.
  - resource() returns the owning ResourceType; a child resource needs a matching AuthingCache resolver.
  - Add every new XxxAccess constant to the appropriate ProjectRole access sets, or role.has(access) always returns false.
*/
package

{{basePackage}}.common.domain.access;

import {{basePackage}}.common.domain.access.Access;
import {{basePackage}}.common.domain.auth.ResourceType;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum XxxAccess implements Access {

    VIEW,
    MANAGE,
    DELETE,
    ;

    @Override
    public ResourceType resource() {
        // TODO: use ResourceType.PROJECT for the project aggregate, or the child resource type
        // registered in AuthingCache.resolveProjectId.
        return {{resourceType}};
    }
}
