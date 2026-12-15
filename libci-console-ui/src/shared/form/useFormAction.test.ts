/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { FieldRule } from "./useFormModel";
import { useFormModel } from "./useFormModel";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { effectScope } from "vue";
import { fakeAppError } from "@/test-utils/app-error";
import { setupPinia } from "@/test-utils/pinia";
import { stubLocalStorage } from "@/test/localStorage";
import { useFormAction } from "./useFormAction";

interface Sample {
  name: string;
}

function requiredRule(): FieldRule {
  return {
    required: true,
    validate: (value, ctx) => (String(value ?? "").trim() ? undefined : `required:${ctx.label}`),
  };
}

const nameSchema = { name: [requiredRule()] };

function withScope<T>(fn: () => T): T {
  const scope = effectScope();
  let result!: T;
  scope.run(() => {
    result = fn();
  });
  return result;
}

describe("useFormAction (form x write)", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("invalid: no write and returns false", async () => {
    const submit = vi.fn(async () => "ok");
    const { form, action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "" }), schema: nameSchema });
      return { form: f, action: useFormAction(f, { submit }) };
    });

    expect(await action.submit()).toBe(false);
    expect(submit).not.toHaveBeenCalled();
    expect(form.validation.hints.name?.[0]?.severity).toBe("error");
  });

  it("valid and write succeeds -> true", async () => {
    const submit = vi.fn(async (v: Sample) => v.name);
    const { action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "ok" }), schema: nameSchema });
      return { form: f, action: useFormAction(f, { submit }) };
    });

    expect(await action.submit()).toBe(true);
    expect(submit).toHaveBeenCalledWith({ name: "ok" });
  });

  it("write failure -> false (ActionButton does not flash success)", async () => {
    const submit = vi.fn(async () => {
      throw fakeAppError({ code: "BOOM", message: "boom", domain: "business" });
    });
    const { action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "ok" }), schema: nameSchema });
      return { form: f, action: useFormAction(f, { submit }) };
    });

    expect(await action.submit()).toBe(false);
    expect(action.error.value).toBeDefined();
  });

  it("resubmit while submitting -> no second write", async () => {
    let release!: (value: string) => void;
    const submit = vi.fn(
      () =>
        new Promise<string>(resolve => {
          release = resolve;
        }),
    );
    const { action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "ok" }), schema: nameSchema });
      return { action: useFormAction(f, { submit }) };
    });

    const first = action.submit();
    expect(await action.submit()).toBe(false);
    expect(submit).toHaveBeenCalledTimes(1);

    release("ok");
    expect(await first).toBe(true);
  });

  it("build custom payload construction", async () => {
    const submit = vi.fn(async (v: string) => v);
    const { action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "  spaced  " }), schema: nameSchema });
      return { form: f, action: useFormAction(f, { submit, build: d => d.name.trim() }) };
    });

    expect(await action.submit()).toBe(true);
    expect(submit).toHaveBeenCalledWith("spaced");
  });

  it("extraValidate errors count and block submission", async () => {
    const submit = vi.fn(async () => "ok");
    const { form, action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "bad" }), schema: {} });
      return {
        form: f,
        action: useFormAction(f, { submit, extraValidate: d => ({ name: d.name === "bad" ? "nope" : undefined }) }),
      };
    });

    expect(await action.submit()).toBe(false);
    expect(submit).not.toHaveBeenCalled();
    expect(form.validation.hintOf("name")?.message).toBe("nope");
  });

  it("backend field errors land in form automatically (built-in fieldSink wiring)", async () => {
    const submit = vi.fn(async () => {
      throw fakeAppError({ code: "INVALID", domain: "validation", fieldErrors: { name: "taken" } });
    });
    const { form, action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "ok" }), schema: nameSchema });
      return { form: f, action: useFormAction(f, { submit }) };
    });

    expect(await action.submit()).toBe(false);
    expect(form.validation.hints.name).toEqual([{ severity: "error", message: "taken", source: "backend" }]);
  });

  it("reset clears both form and write state", async () => {
    const submit = vi.fn(async () => {
      throw fakeAppError({ code: "BOOM", domain: "business" });
    });
    const { form, action } = withScope(() => {
      const f = useFormModel<Sample>({ defaultValues: () => ({ name: "" }), schema: {} });
      return { form: f, action: useFormAction(f, { submit }) };
    });

    form.value.name = "dirty";
    await action.submit();

    action.reset();
    expect(action.error.value).toBeUndefined();
    expect(form.value.name).toBe("");
    expect(form.dirty).toBe(false);
  });

  it("user input during submit is not cleared as saved by success callback", async () => {
    stubLocalStorage();
    let release!: (value: string) => void;
    const submit = vi.fn(() => new Promise<string>(r => (release = r)));
    const { form, action } = withScope(() => {
      const f = useFormModel<Sample>({
        defaultValues: () => ({ name: "a" }),
        schema: {},
        draft: { featureKey: "submit-race", id: "ent:1" },
      });
      return { form: f, action: useFormAction(f, { submit }) };
    });
    const commit = vi.spyOn(form.draft!, "commit");

    const pending = action.submit();
    form.value.name = "b";
    release("ok");
    await pending;

    expect(commit).not.toHaveBeenCalled();
  });
});
