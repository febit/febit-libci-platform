/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";
import { nextTick, ref } from "vue";
import { stubLocalStorage } from "@/test/localStorage";
import { useFormModel } from "./useFormModel";

// A regression here shows up as drafts silently vanishing, which neither type checking nor lint catches.
describe("useFormModel 草稿子系统（form.draft）", () => {
  beforeEach(() => {
    stubLocalStorage();
  });

  const key = { featureKey: "test-draft", id: "ent:1" };

  function create(extra?: { editable?: () => boolean }) {
    return useFormModel<{ username: string }>({
      defaultValues: () => ({ username: "" }),
      draft: { ...key, ...extra },
    });
  }

  /** Past the autosave debounce window (real timers, since useDebounceFn reads Date.now). */
  const tick = () => new Promise(r => setTimeout(r, 700));
  /** Past the load-phase settle (a frame plus a macrotask, re-armed by writes inside the phase). */
  const settle = async () => {
    await new Promise(r => setTimeout(r, 60));
    await new Promise(r => setTimeout(r, 60));
  };

  it("sensitiveKeys 以默认值落盘，恢复后敏感字段为空", async () => {
    const fk = { featureKey: "cred-draft", id: "ent:1" };
    const seed = useFormModel<{ name: string; password: string }>({
      defaultValues: () => ({ name: "", password: "" }),
      draft: { ...fk, sensitiveKeys: ["password"] },
    });
    seed.reset();
    await settle();
    seed.value.name = "alice";
    seed.value.password = "s3cret";
    await tick();
    expect(seed.draft!.peek()).toEqual({ name: "alice", password: "" });

    const editor = useFormModel<{ name: string; password: string }>({
      defaultValues: () => ({ name: "", password: "" }),
      draft: { ...fk, sensitiveKeys: ["password"] },
    });
    editor.reset();
    await settle();
    expect(editor.draft!.present.value).toBe(true);
    editor.draft!.apply(editor.draft!.peek()!);
    expect(editor.value.name).toBe("alice");
    expect(editor.value.password).toBe("");
  });

  it("sensitiveKeys 支持嵌套路径，深层敏感字段以默认值落盘", async () => {
    interface Nested {
      name: string;
      config: { oauth: { clientSecret: string; clientId: string } };
    }

    const fk = { featureKey: "nested-cred-draft", id: "ent:1" };
    const defaults = (): Nested => ({ name: "", config: { oauth: { clientSecret: "", clientId: "" } } });
    const seed = useFormModel<Nested>({
      defaultValues: defaults,
      draft: { ...fk, sensitiveKeys: ["config.oauth.clientSecret"] },
    });
    seed.reset();
    await settle();
    seed.value.name = "alice";
    seed.value.config.oauth.clientId = "cid";
    seed.value.config.oauth.clientSecret = "s3cret";
    await tick();
    expect(seed.draft!.peek()).toEqual({
      name: "alice",
      config: { oauth: { clientSecret: "", clientId: "cid" } },
    });

    const editor = useFormModel<Nested>({
      defaultValues: defaults,
      draft: { ...fk, sensitiveKeys: ["config.oauth.clientSecret"] },
    });
    editor.reset();
    await settle();
    editor.draft!.apply(editor.draft!.peek()!);
    expect(editor.value.config.oauth.clientId).toBe("cid");
    expect(editor.value.config.oauth.clientSecret).toBe("");
  });

  it("reset(带明文快照) 后敏感键仍以初始默认值落盘", async () => {
    const fk = { featureKey: "cred-reset-draft", id: "ent:2" };
    const form = useFormModel<{ name: string; password: string }>({
      defaultValues: () => ({ name: "", password: "" }),
      draft: { ...fk, sensitiveKeys: ["password"] },
    });
    form.reset({ name: "alice", password: "from-server" });
    await settle();
    form.value.name = "bob";
    await tick();
    expect(form.draft!.peek()).toEqual({ name: "bob", password: "" });
  });

  it("未配置 draft 时 form.draft 为 undefined，且行为零改变", async () => {
    const form = useFormModel<{ username: string }>({
      defaultValues: () => ({ username: "" }),
    });
    expect(form.draft).toBeUndefined();
    form.value.username = "x";
    await nextTick();
    expect(form.dirty).toBe(true);
    form.reset();
    expect(form.dirty).toBe(false);
  });

  it("配置后初始 PENDING；reset 无旧稿 → COMMITTED", async () => {
    const form = create();
    expect(form.draft!.status.value).toBe("PENDING");
    form.reset();
    await settle();
    expect(form.draft!.status.value).toBe("COMMITTED");
    expect(form.draft!.present.value).toBe(false);
    expect(form.draft!.peek()).toBeNull();
  });

  it("编辑 → 越过防抖 → autosave 落盘（status 保持 COMMITTED）", async () => {
    const form = create();
    form.reset();
    await settle();
    form.value.username = "typed-by-user";
    await tick();
    expect(form.draft!.status.value).toBe("COMMITTED");
    expect(form.draft!.present.value).toBe(false);
    expect(form.draft!.peek()).toEqual({ username: "typed-by-user" });
  });

  it("装载前（PENDING）不落盘", async () => {
    const form = create();
    expect(form.draft!.status.value).toBe("PENDING");
    form.value.username = "before-reset";
    await tick();
    expect(form.draft!.peek()).toBeNull();
  });

  it("标签页关闭(pagehide)同步冲刷在途编辑，不依赖防抖", async () => {
    const form = create();
    form.reset();
    await settle();
    form.value.username = "flush-on-hide";
    await nextTick(); // watch 已落定 pendingWrite，但仍处于 500ms 防抖窗口内
    window.dispatchEvent(new Event("pagehide"));
    expect(form.draft!.peek()).toEqual({ username: "flush-on-hide" });
  });

  it("检测旧稿：重开同槽 → DETECTED，表单不被改动", async () => {
    const a = create();
    a.reset();
    await settle();
    a.value.username = "typed-by-user";
    await tick();
    expect(a.draft!.peek()).toEqual({ username: "typed-by-user" });

    const b = create();
    b.reset();
    await settle();
    expect(b.draft!.status.value).toBe("DETECTED");
    expect(b.draft!.present.value).toBe(true);
    expect(b.value.username).toBe("");
  });

  it("恢复 apply(peek())：回填并归 COMMITTED", async () => {
    const a = create();
    a.reset();
    await settle();
    a.value.username = "typed-by-user";
    await tick();

    const b = create();
    b.reset();
    await settle();
    expect(b.draft!.present.value).toBe(true);

    const draft = b.draft!.peek();
    expect(draft).toEqual({ username: "typed-by-user" });
    b.draft!.apply(draft as { username: string });
    expect(b.value.username).toBe("typed-by-user");
    expect(b.draft!.status.value).toBe("DETECTED");
    expect(b.draft!.present.value).toBe(true);
    expect(b.draft!.peek()).toEqual({ username: "typed-by-user" });
  });

  it("commit：清稿 + 基线前移，peek 归 null", async () => {
    const a = create();
    a.reset();
    await settle();
    a.value.username = "typed-by-user";
    await tick();

    const b = create();
    b.reset();
    await settle();
    expect(b.draft!.present.value).toBe(true);
    b.draft!.commit();
    expect(b.draft!.peek()).toBeNull();
    expect(b.draft!.present.value).toBe(false);
    expect(b.draft!.status.value).toBe("COMMITTED");
    expect(b.dirty).toBe(false);
  });

  it("dETECTED 下用户编辑 → 当前编辑优先，旧稿被取代", async () => {
    const a = create();
    a.reset();
    await settle();
    a.value.username = "typed-by-user";
    await tick();

    const b = create();
    b.reset();
    await settle();
    expect(b.draft!.status.value).toBe("DETECTED");

    b.value.username = "fresh-edit";
    await tick();
    expect(b.draft!.status.value).toBe("COMMITTED");
    expect(b.draft!.present.value).toBe(false);
    expect(b.draft!.peek()).toEqual({ username: "fresh-edit" });
  });

  it("冗余草稿（== 装载值）检测时静默清", async () => {
    const a = create();
    a.reset();
    await settle();
    a.draft!.commit();
    a.value.username = "same";
    await tick();
    const b = create();
    b.reset({ username: "same" });
    await settle();
    expect(b.draft!.status.value).toBe("COMMITTED");
    expect(b.draft!.present.value).toBe(false);
  });

  it("装载相位吸收子区段派生改写：装载后补键不作文用户编辑、不作废检测", async () => {
    const nk = { featureKey: "norm-draft", id: "n:1" };
    const seed = useFormModel<Record<string, unknown>>({
      defaultValues: () => ({ name: "", cred: undefined }),
      draft: { ...nk, editable: () => true },
    });
    seed.reset();
    await settle();
    seed.value.name = "old-draft";
    await tick();
    expect(seed.draft!.peek()).toEqual({ name: "old-draft", cred: undefined });

    const editor = useFormModel<Record<string, unknown>>({
      defaultValues: () => ({ name: "", cred: undefined }),
      draft: { ...nk, editable: () => true },
    });
    editor.reset({ name: "" });
    editor.value.cred = { x: "" };
    await settle();
    expect(editor.draft!.status.value).toBe("DETECTED");
    expect(editor.draft!.present.value).toBe(true);
    expect(editor.dirty).toBe(false);
  });

  it("装载相位跨微任务续期：晚一拍的派生改写也不作文用户编辑", async () => {
    const lk = { featureKey: "late-norm", id: "l:1" };
    const seed = useFormModel<Record<string, unknown>>({
      defaultValues: () => ({ name: "", cred: undefined }),
      draft: { ...lk, editable: () => true },
    });
    seed.reset();
    await settle();
    seed.value.name = "old";
    await tick();
    expect(seed.draft!.peek()).toEqual({ name: "old", cred: undefined });

    const editor = useFormModel<Record<string, unknown>>({
      defaultValues: () => ({ name: "", cred: undefined }),
      draft: { ...lk, editable: () => true },
    });
    editor.reset({ name: "" });
    await nextTick();
    editor.value.cred = { x: "" };
    await settle();
    expect(editor.draft!.status.value).toBe("DETECTED");
    expect(editor.draft!.present.value).toBe(true);
    expect(editor.dirty).toBe(false);
  });

  it("值语义：装载后仅补 undefined 键（结构归一化）不算用户编辑、不覆盖旧稿", async () => {
    const uk = { featureKey: "undef-norm", id: "u:1" };
    const seed = useFormModel<Record<string, unknown>>({
      defaultValues: () => ({ name: "", extra: undefined }),
      draft: { ...uk, editable: () => true },
    });
    seed.reset();
    await settle();
    seed.value.name = "old";
    await tick();
    expect(seed.draft!.peek()).toEqual({ name: "old", extra: undefined });

    const editor = useFormModel<Record<string, unknown>>({
      defaultValues: () => ({ name: "", extra: undefined }),
      draft: { ...uk, editable: () => true },
    });
    editor.reset({ name: "" });
    await settle();
    expect(editor.draft!.status.value).toBe("DETECTED");

    editor.value.extra = undefined;
    await settle();
    expect(editor.draft!.status.value).toBe("DETECTED");
    expect(editor.draft!.present.value).toBe(true);
    expect(editor.draft!.peek()).toEqual({ name: "old", extra: undefined });
    expect(editor.dirty).toBe(false);
  });

  it("响应式 id：切换实体（A→B）结算在途稿时锁定 A 的槽，不串稿", async () => {
    const idRef = ref("A");
    const form = useFormModel<{ username: string }>({
      defaultValues: () => ({ username: "" }),
      draft: {
        featureKey: "project-repo",
        id: () => `repo:${idRef.value}`,
        editable: () => true,
      },
    });

    // Open A and edit so watch(form) captures the in-flight draft asynchronously, as in real usage.
    idRef.value = "A";
    form.reset();
    await settle();
    form.value.username = "edit-A";
    await nextTick();

    // Switching to B at once: settle must still write A's in-flight draft to repo:A.
    idRef.value = "B";
    form.reset();
    await settle();

    idRef.value = "A";
    expect(form.draft!.peek()).toEqual({ username: "edit-A" });
    idRef.value = "B";
    expect(form.draft!.peek()).toBeNull();
  });
});

// The draft is a whole-form snapshot: a per-field autosave page may clear it only once every field is persisted.
describe("useFormModel 逐字段保存与草稿提交", () => {
  beforeEach(() => {
    stubLocalStorage();
  });

  const key = { featureKey: "test-draft-fields", id: "repo:1" };

  interface Pair {
    a: string;
    b: string;
  }

  const createPair = () => useFormModel<Pair>({ defaultValues: () => ({ a: "", b: "" }), draft: key });
  const tick = () => new Promise(r => setTimeout(r, 700));
  const settle = async () => {
    await new Promise(r => setTimeout(r, 60));
    await new Promise(r => setTimeout(r, 60));
  };

  it("保存单个字段：草稿保留其它未保存编辑，重挂可恢复", async () => {
    const form = createPair();
    form.reset({ a: "srv-a", b: "srv-b" });
    await settle();

    form.value.a = "user-a";
    form.value.b = "saved-b";
    await tick();

    form.markFieldClean("b");
    expect(form.dirtyFields).toEqual(new Set(["a"]));
    expect(form.draft!.peek()).toEqual({ a: "user-a", b: "saved-b" });

    const reopened = createPair();
    reopened.reset({ a: "srv-a", b: "saved-b" });
    await settle();
    expect(reopened.draft!.present.value).toBe(true);
  });

  it("全部字段保存后：dirty 归零才 commit，重挂不提示", async () => {
    const form = createPair();
    form.reset({ a: "srv-a", b: "srv-b" });
    await settle();

    form.value.a = "saved-a";
    form.value.b = "saved-b";
    await tick();
    form.markFieldClean("a");
    form.markFieldClean("b");
    expect(form.dirty).toBe(false);

    form.draft!.commit();
    expect(form.draft!.peek()).toBeNull();

    const reopened = createPair();
    reopened.reset({ a: "saved-a", b: "saved-b" });
    await settle();
    expect(reopened.draft!.present.value).toBe(false);
  });

  it("服务端改写值（清空→默认值）：回填并推进基线后不产生重复恢复提示", async () => {
    const form = createPair();
    form.reset({ a: ".libci.yaml", b: "main" });
    await settle();

    form.value.a = "";
    await tick();

    // Saved: the backend stores the default, so the frontend backfills it.
    form.value.a = ".libci.yaml";
    form.markFieldClean("a");
    expect(form.dirty).toBe(false);
    form.draft!.commit();

    const reopened = createPair();
    reopened.reset({ a: ".libci.yaml", b: "main" });
    await settle();
    expect(reopened.draft!.present.value).toBe(false);
    expect(reopened.draft!.peek()).toBeNull();
  });
});
