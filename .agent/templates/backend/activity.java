/*
  Paradigm sample · Activity publishing increments for repository.java
  Related design: domain/activities + spec-libci-arch
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.

  Copy the needed method into XxxRepo; this file intentionally declares no second XxxRepo.
  Required imports: Activities, AppAuth, ObjectRef, XxxPO, XxxCreateForm, XxxUpdateForm,
  XxxCreatedData, XxxUpdatedData, XxxErrors, @Transactional.

  publish joins the current transaction. Outside a transaction use publishAfterCommit instead.
  Child-resource events must use po.getProjectId(); ObjectRef identifies the child itself.
  Reuse an existing ProjectActivityType that matches the action (see activity-data.java).
*/

    @Transactional(rollbackFor = Exception.class)
    public XxxPO create(XxxCreateForm form) {
        XxxErrors.XXX_NAME_CONFLICT.whenFalse(
                !dao.existsByName(form.getProjectId(), form.getName(), null),
                "Xxx name conflict: {0}", form.getName()
        );
        var po = new XxxPO();
        po.setProjectId(form.getProjectId());
        po.setOwnerId(form.getOwnerId());
        po.setName(form.getName());
        po.setPath(form.getPath());
        po.setDescription(form.getDescription());
        po.created(auth);
        dao.insert(po);
        activities.publish(XxxCreatedData.builder()
                .name(po.getName())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), po.getName()))
        );
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update({{idType}} id, XxxUpdateForm form) {
        var po = requireActive(id);
        XxxErrors.XXX_NAME_CONFLICT.whenFalse(
                !dao.existsByName(po.getProjectId(), form.getName(), id),
                "Xxx name conflict: {0}", form.getName()
        );
        XxxErrors.XXX_NOT_FOUND.whenFalse(
                dao.updateBase(id, form.getName(), form.getDescription(), auth) > 0,
                "Xxx not found: {0}", id
        );
        activities.publish(XxxUpdatedData.builder()
                .name(form.getName())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), po.getName()))
        );
    }
