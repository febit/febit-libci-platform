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
describe("useFormModel draft subsystem (form.draft)", () => {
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

  it("sensitiveKeys persist defaults, restored sensitive fields are empty", async () => {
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

  it("sensitiveKeys supports nested paths, deep sensitive fields persist defaults", async () => {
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

  it("reset(with plain snapshot) still persists initial defaults for sensitive keys", async () => {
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

  it("without draft config, form.draft is undefined and behavior is unchanged", async () => {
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

  it("initial PENDING after config; reset with no old draft -> COMMITTED", async () => {
    const form = create();
    expect(form.draft!.status.value).toBe("PENDING");
    form.reset();
    await settle();
    expect(form.draft!.status.value).toBe("COMMITTED");
    expect(form.draft!.present.value).toBe(false);
    expect(form.draft!.peek()).toBeNull();
  });

  it("edit -> past debounce -> autosave persists (status stays COMMITTED)", async () => {
    const form = create();
    form.reset();
    await settle();
    form.value.username = "typed-by-user";
    await tick();
    expect(form.draft!.status.value).toBe("COMMITTED");
    expect(form.draft!.present.value).toBe(false);
    expect(form.draft!.peek()).toEqual({ username: "typed-by-user" });
  });

  it("no persistence before load (PENDING)", async () => {
    const form = create();
    expect(form.draft!.status.value).toBe("PENDING");
    form.value.username = "before-reset";
    await tick();
    expect(form.draft!.peek()).toBeNull();
  });

  it("pagehide flushes in-flight edits synchronously, not relying on debounce", async () => {
    const form = create();
    form.reset();
    await settle();
    form.value.username = "flush-on-hide";
    await nextTick(); // watch 已落定 pendingWrite，但仍处于 500ms 防抖窗口内
    window.dispatchEvent(new Event("pagehide"));
    expect(form.draft!.peek()).toEqual({ username: "flush-on-hide" });
  });

  it("detect old draft: reopening same slot -> DETECTED, form untouched", async () => {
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

  it("restore apply(peek()): backfills and sets COMMITTED", async () => {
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

  it("commit: clears draft + advances baseline, peek becomes null", async () => {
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

  it("user edit under DETECTED -> current edit wins, old draft replaced", async () => {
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

  it("redundant draft (== loaded value) is silently cleared on detection", async () => {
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

  it("load phase absorbs derived writes: keys added after load are not user edits and do not void detection", async () => {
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

  it("load phase renews across microtasks: late derived writes are not user edits", async () => {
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

  it("value semantics: adding only undefined keys after load (normalization) is not a user edit and does not overwrite old draft", async () => {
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

  it("reactive id: switching entity (A->B) settles in-flight draft against A's slot, no cross-contamination", async () => {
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
describe("useFormModel per-field save and draft commit", () => {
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

  it("save one field: draft keeps other unsaved edits, remount restores them", async () => {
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

  it("after all fields saved: commit only when dirty is zero, remount shows no prompt", async () => {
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

  it("server-rewritten value (cleared->default): backfill and baseline advance produce no duplicate restore prompt", async () => {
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
