/*
  Paradigm sample · Form / VO / Aware / LiteVO
  Related design: coding-java + validation + spec-libci-arch
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Copy each public type to its own file. Split files:
  - XxxAware  -> model/aware/XxxAware.java, package {{basePackage}}.{{appModule}}.model.aware;
  - XxxLiteVO -> model/lite/XxxLiteVO.java, package {{basePackage}}.{{appModule}}.model.lite;
  Constraints:
  - Form wrapper types distinguish omitted values; no @Data.
  - Length comes from FieldLimits, never a second literal authority.
  - Aware/LiteVO are separate types; the split snippets below are not part of this file's package.
*/
package {{basePackage}}.{{appModule}}.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import {{basePackage}}.common.validation.FieldLimits;
import {{basePackage}}.common.validation.Name;
import {{basePackage}}.common.validation.Slug;
import {{basePackage}}.jmodel.po.XxxPO;
import {{basePackage}}.{{appModule}}.model.aware.ProjectMembershipAware;
import {{basePackage}}.{{appModule}}.model.aware.XxxAware;
import {{basePackage}}.{{appModule}}.model.lite.XxxLiteVO;
import {{basePackage}}.{{appModule}}.model.project.ProjectMembershipVO;

@Getter
@Setter
public class XxxCreateForm {

    @NotNull
    private Long projectId;
    @NotNull
    private {{idType}} ownerId;
    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Name(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;
    @NotBlank
    @Slug
    private String path;
    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;
}

@Getter
@Setter
public class XxxUpdateForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Name(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;
    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;
}

@Getter
@Setter
public class XxxVO implements XxxAware, ProjectMembershipAware {

    private {{idType}} id;
    private Long projectId;
    private {{idType}} ownerId;
    private String name;
    private String path;
    @Nullable
    private XxxLiteVO owner;
    @Nullable
    private ProjectMembershipVO membership;

    public static XxxVO of(XxxPO po) {
        var vo = new XxxVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setOwnerId(po.getOwnerId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        return vo;
    }

    @JsonIgnore
    @Override
    public @Nullable {{idType}} getOwnerId() {
        return ownerId;
    }

    @JsonIgnore
    @Override
    public @Nullable Long getProjectId() {
        return projectId;
    }

    @Override
    public void setMembership(@Nullable ProjectMembershipVO membership) {
        this.membership = membership;
    }
}

/*
  Copy to model/aware/XxxAware.java:

  package {{basePackage}}.{{appModule}}.model.aware;

  import org.jspecify.annotations.Nullable;
  import {{basePackage}}.{{appModule}}.model.lite.XxxLiteVO;

  public interface XxxAware {
      @Nullable
      {{idType}} getOwnerId();

      void setOwner(@Nullable XxxLiteVO owner);
  }
*/

/*
  Copy to model/lite/XxxLiteVO.java:

  package {{basePackage}}.{{appModule}}.model.lite;

  import lombok.Getter;
  import lombok.Setter;
  import org.jspecify.annotations.Nullable;
  import {{basePackage}}.jmodel.po.XxxPO;
  import {{basePackage}}.{{appModule}}.model.aware.ProjectMembershipAware;
  import {{basePackage}}.{{appModule}}.model.project.ProjectMembershipVO;

  @Getter
  @Setter
  public class XxxLiteVO implements ProjectMembershipAware {
      private {{idType}} id;
      private Long projectId;
      private String name;
      private String path;
      @Nullable
      private ProjectMembershipVO membership;

      public static XxxLiteVO of(XxxPO po) {
          var vo = new XxxLiteVO();
          vo.setId(po.getId());
          vo.setProjectId(po.getProjectId());
          vo.setName(po.getName());
          vo.setPath(po.getPath());
          return vo;
      }

      @Override
      public @Nullable Long getProjectId() {
          return projectId;
      }

      @Override
      public void setMembership(@Nullable ProjectMembershipVO membership) {
          this.membership = membership;
      }
  }
*/
