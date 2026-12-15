/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ConstraintRule, FieldHints, FieldRule } from "./useFormModel";
import {
  emptyText,
  emptyTextToUndefined,
  injectFormValue,
  provideFormModel,
  topHint,
  useFormModel,
} from "./useFormModel";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { defineComponent, h, nextTick, ref } from "vue";

interface Sample {
  name: string;
  tags: string[];
  confirm?: string;
}

function createSample(): Sample {
  return { name: "", tags: [] };
}

/** Embeds ctx.label to prove the single label declaration reaches the rule. */
function requiredRule(): FieldRule {
  return {
    required: true,
    validate: (value, ctx) => (String(value ?? "").trim() ? undefined : `required:${ctx.label}`),
  };
}

const nameSchema = { name: [requiredRule()] };

describe("injectFormValue", () => {
  it("returns the form model provided by the host", () => {
    const form = useFormModel<Sample>({ defaultValues: createSample });
    let seen: Sample | undefined;
    const child = defineComponent({
      setup() {
        seen = injectFormValue<Sample>().value;
        return () => null;
      },
    });
    const host = defineComponent({
      setup() {
        provideFormModel(form);
        return () => h(child);
      },
    });

    mount(host);

    expect(seen).toBe(form.value);
  });

  it("throws without a host", () => {
    const orphan = defineComponent({
      setup() {
        injectFormValue<Sample>();
        return () => null;
      },
    });

    expect(() => mount(orphan)).toThrow(/LC_FORM_VALUE_KEY is not provided/);
  });
});

describe("useFormModel", () => {
  it("initializes from defaultValues, reset creates a fresh object with no shared nested refs", () => {
    const form = useFormModel({ defaultValues: createSample });
    expect(form.value).toEqual({ name: "", tags: [] });

    const before = form.value.tags;
    form.value.tags.push("x");
    form.value.name = "dirty";
    form.reset();

    expect(form.value).toEqual({ name: "", tags: [] });
    expect(form.value.tags).not.toBe(before);
  });

  it("reset(values) loads data and updates defaults (reset and load are the same)", () => {
    const form = useFormModel({ defaultValues: createSample });
    form.reset({ name: "loaded", tags: ["a"] });
    expect(form.value.name).toBe("loaded");

    form.reset();
    expect(form.value.name).toBe("loaded");
  });

  it("dirty uses compare semantics: reverting to the original value returns to pristine", async () => {
    const form = useFormModel({ defaultValues: createSample });
    expect(form.dirty).toBe(false);

    form.value.name = "x";
    await nextTick();
    expect(form.dirty).toBe(true);
    expect(form.dirtyFields.has("name")).toBe(true);

    form.value.name = "";
    await nextTick();
    expect(form.dirty).toBe(false);
    expect(form.dirtyFields.size).toBe(0);
  });

  it("markClean sets the current value as baseline", async () => {
    const form = useFormModel({ defaultValues: createSample });
    form.value.name = "edited";
    await nextTick();
    expect(form.dirty).toBe(true);

    form.markClean();
    expect(form.dirty).toBe(false);
    expect(form.value.name).toBe("edited");
  });

  it("keepDirty: overwrites pristine fields, keeps dirty fields, dirty stays dirty", async () => {
    const form = useFormModel({ defaultValues: createSample });
    form.value.name = "user-edit";
    await nextTick();
    expect(form.dirtyFields.has("name")).toBe(true);

    form.reset({ name: "server", tags: ["kept"] }, { keepDirty: true });

    expect(form.value.name).toBe("user-edit");
    expect(form.value.tags).toEqual(["kept"]);
    expect(form.dirtyFields.has("name")).toBe(true);
    expect(form.dirtyFields.has("tags")).toBe(false);
  });

  it("validate produces all hints and determines valid from them", () => {
    const form = useFormModel({ defaultValues: createSample, validators: { change: nameSchema } });
    expect(form.validation.validate()).toBe(false);
    expect(form.validation.hints.name?.[0]?.severity).toBe("error");
    expect(form.validation.valid).toBe(false);

    form.value.name = "ok";
    expect(form.validation.validate()).toBe(true);
    expect(form.validation.valid).toBe(true);
  });

  it("schema shares rules between change / submit", () => {
    const viaSchema = useFormModel({ defaultValues: createSample, schema: nameSchema });
    const viaValidators = useFormModel({
      defaultValues: createSample,
      validators: { change: nameSchema, submit: nameSchema },
    });

    expect(viaSchema.validation.validate()).toBe(false);
    expect(viaSchema.validation.hints.name?.[0]?.severity).toBe("error");
    expect(viaValidators.validation.validate()).toBe(false);
    expect(viaValidators.validation.hints.name?.[0]?.severity).toBe("error");

    viaSchema.value.name = "ok";
    expect(viaSchema.validation.validate()).toBe(true);
  });

  it("schema also attaches early validation (same as change only)", async () => {
    vi.useFakeTimers();
    try {
      const form = useFormModel({ defaultValues: createSample, schema: nameSchema, debounce: 250 });
      form.value.name = "valid";
      await nextTick();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.name).toBeUndefined();

      form.value.name = "";
      await nextTick();
      expect(form.validation.hints.name).toBeUndefined();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.name?.[0]?.severity).toBe("error");
    } finally {
      vi.useRealTimers();
    }
  });

  it("dynamically added schema fields also attach early validation", async () => {
    vi.useFakeTimers();
    try {
      const schema = ref<Record<string, FieldRule[]>>({ name: [requiredRule()] });
      const form = useFormModel<Sample>({ defaultValues: createSample, schema, debounce: 250 });
      await nextTick();

      schema.value = { name: [requiredRule()], tags: [requiredRule()] };
      await nextTick();

      form.value.tags = ["ok"];
      await nextTick();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.tags).toBeUndefined();

      form.value.tags = [];
      await nextTick();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.tags?.[0]?.severity).toBe("error");
    } finally {
      vi.useRealTimers();
    }
  });

  it("after dynamic schema removes a field, stale schema errors no longer block submit", async () => {
    vi.useFakeTimers();
    try {
      const schema = ref<Record<string, FieldRule[]>>({
        name: [requiredRule()],
        tags: [requiredRule()],
      });
      const form = useFormModel<Sample>({ defaultValues: createSample, schema, debounce: 250 });
      await nextTick();

      form.value.name = "ok";
      form.value.tags = [];
      await nextTick();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.tags?.[0]?.severity).toBe("error");
      expect(form.validation.hints.name).toBeUndefined();
      expect(form.validation.valid).toBe(false);

      schema.value = { name: [requiredRule()] };
      await nextTick();
      expect(form.validation.hints.tags).toBeUndefined();
      expect(form.validation.valid).toBe(true);
    } finally {
      vi.useRealTimers();
    }
  });

  it("dynamic schema removal keeps backend-sourced errors", async () => {
    const schema = ref<Record<string, FieldRule[]>>({
      name: [requiredRule()],
      tags: [requiredRule()],
    });
    const form = useFormModel<Sample>({ defaultValues: createSample, schema });
    await nextTick();

    form.validation.fieldSink({ fieldErrors: { tags: "taken" } } as never);
    expect(form.validation.hints.tags?.[0]?.source).toBe("backend");

    schema.value = { name: [requiredRule()] };
    await nextTick();
    expect(form.validation.hints.tags).toEqual([{ severity: "error", message: "taken", source: "backend" }]);
    expect(form.validation.valid).toBe(false);
  });

  it("validators take precedence over schema: overridden submit uses override rules", () => {
    const lenient = { name: [{ required: false, validate: () => undefined }] };
    const viaSchemaOnly = useFormModel({ defaultValues: createSample, schema: nameSchema });
    const viaOverride = useFormModel({
      defaultValues: createSample,
      schema: nameSchema,
      validators: { submit: lenient },
    });

    expect(viaSchemaOnly.validation.validate()).toBe(false);
    expect(viaOverride.validation.validate()).toBe(true);
  });

  it("validation.reset discards validation output only, leaves data untouched", () => {
    const form = useFormModel({ defaultValues: createSample, validators: { change: nameSchema } });
    form.value.name = "keep-me";
    form.validation.validate();
    form.value.name = "";
    form.validation.validate();
    expect(form.validation.valid).toBe(false);

    form.validation.reset();
    expect(form.validation.hints.name).toBeUndefined();
    expect(form.value.name).toBe("");
  });

  it("reset clears validation", () => {
    const form = useFormModel({ defaultValues: createSample, validators: { change: nameSchema } });
    form.validation.validate();
    expect(form.validation.valid).toBe(false);

    form.reset();
    expect(form.validation.hints.name).toBeUndefined();
  });

  it("report overrides per field, unmentioned fields stay", () => {
    const form = useFormModel({ defaultValues: createSample });
    form.validation.report({ name: [{ severity: "error", message: "a", source: "manual" }] });
    form.validation.report({ tags: [{ severity: "warning", message: "b", source: "manual" }] });

    expect(form.validation.hints.name?.[0]?.message).toBe("a");
    expect(form.validation.hints.tags?.[0]?.message).toBe("b");

    form.validation.report({ name: [] });
    expect(form.validation.hints.name).toBeUndefined();
    expect(form.validation.hints.tags?.[0]?.message).toBe("b");
  });

  it("fieldSink turns backend field errors into backend-sourced hints", () => {
    const form = useFormModel({ defaultValues: createSample });
    form.validation.fieldSink({ fieldErrors: { name: "taken" } } as never);
    expect(form.validation.hints.name).toEqual([{ severity: "error", message: "taken", source: "backend" }]);
  });

  it("backend errors on constrained fields clear on input", async () => {
    const form = useFormModel({ defaultValues: createSample });
    form.validation.fieldSink({ fieldErrors: { confirm: "mismatch" } } as never);
    expect(form.validation.hints.confirm?.[0]?.message).toBe("mismatch");

    form.value.confirm = "ok";
    await nextTick();
    expect(form.validation.hints.confirm).toBeUndefined();
  });

  it("reportErrors clearing one source does not erase schema errors", () => {
    const form = useFormModel({ defaultValues: createSample, schema: nameSchema });
    expect(form.validation.validate()).toBe(false);
    expect(form.validation.hints.name?.[0]?.source).toBe("schema");

    form.validation.reportErrors({ name: undefined });
    expect(form.validation.hints.name?.[0]?.source).toBe("schema");
    expect(form.validation.valid).toBe(false);
  });

  it("constraints support cross-field rules (field rules see single values)", () => {
    const matchConfirm: ConstraintRule<Sample> = {
      id: "match",
      validate: (data): FieldHints =>
        data.name === data.confirm ? {} : { confirm: [{ severity: "error", message: "mismatch", source: "manual" }] },
    };
    const form = useFormModel({
      defaultValues: (): Sample => ({ name: "a", tags: [], confirm: "b" }),
      constraints: [matchConfirm],
    });

    expect(form.validation.validate()).toBe(false);
    expect(form.validation.hints.confirm?.[0]?.message).toBe("mismatch");

    form.value.confirm = "a";
    expect(form.validation.validate()).toBe(true);
  });

  it("mislabeled constraint source keeps the error on dynamic field removal", async () => {
    const schema = ref<Record<string, FieldRule[]>>({
      name: [requiredRule()],
      tags: [],
    });
    const legacyConstraint: ConstraintRule<Sample> = {
      id: "legacy",
      validate: (): FieldHints => ({ tags: [{ severity: "error", message: "legacy", source: "schema" }] }),
    };
    const form = useFormModel<Sample>({
      defaultValues: createSample,
      schema,
      constraints: [legacyConstraint],
    });
    await nextTick();
    form.validation.validate();
    expect(form.validation.hints.tags?.[0]?.source).toBe("manual");

    schema.value = { name: [requiredRule()] };
    await nextTick();
    expect(form.validation.hints.tags?.[0]?.message).toBe("legacy");
    expect(form.validation.valid).toBe(false);
  });

  it("single labels declaration: injects messages via ctx.label, falls back to field name", () => {
    const withLabels = useFormModel({
      defaultValues: createSample,
      validators: { change: nameSchema },
      labels: { name: "base.props.name" },
    });
    withLabels.validation.validate();
    expect(withLabels.validation.hints.name?.[0]?.message).toBe("required:base.props.name");

    const without = useFormModel({
      defaultValues: createSample,
      validators: { change: nameSchema },
    });
    without.validation.validate();
    expect(without.validation.hints.name?.[0]?.message).toBe("required:name");
  });

  it("early validation: clears errors on change, validates the field after debounce", async () => {
    vi.useFakeTimers();
    try {
      const form = useFormModel({
        defaultValues: createSample,
        validators: { change: nameSchema },
        debounce: 250,
      });
      form.value.name = "valid";
      await nextTick();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.name).toBeUndefined();

      form.value.name = "";
      await nextTick();
      expect(form.validation.hints.name).toBeUndefined();
      vi.advanceTimersByTime(300);
      expect(form.validation.hints.name?.[0]?.severity).toBe("error");
    } finally {
      vi.useRealTimers();
    }
  });

  it("submit only: no validation on input, validates on submit", async () => {
    const form = useFormModel({
      defaultValues: createSample,
      validators: { submit: nameSchema },
      debounce: 0,
    });
    form.value.name = "";
    await nextTick();
    vi.useFakeTimers();
    try {
      vi.advanceTimersByTime(10);
      expect(form.validation.hints.name).toBeUndefined();
    } finally {
      vi.useRealTimers();
    }
    expect(form.validation.validate()).toBe(false);
  });
});

it("loading invalid existing values does not auto-flag errors (load is not user edit)", async () => {
  vi.useFakeTimers();
  try {
    const form = useFormModel({
      defaultValues: () => ({ name: "ok" }),
      validators: { change: nameSchema },
      debounce: 250,
    });
    form.reset({ name: "" });
    await nextTick();
    vi.advanceTimersByTime(300);
    expect(form.validation.hints.name).toBeUndefined();
  } finally {
    vi.useRealTimers();
  }
});

it("queued validation from before reset does not land (generation guard)", async () => {
  vi.useFakeTimers();
  try {
    const form = useFormModel({
      defaultValues: createSample,
      validators: { change: nameSchema },
      debounce: 250,
    });
    form.value.name = "";
    await nextTick();
    form.reset();

    vi.advanceTimersByTime(300);
    // A broken guard would paint the freshly restored defaults red here.
    expect(form.validation.hints.name).toBeUndefined();
  } finally {
    vi.useRealTimers();
  }
});

it("no residue after scope stops: queued debounced validation does not land", async () => {
  // useDebounceFn does not cancel pending timers on scope dispose: only the generation bump stops them.
  vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] });
  try {
    let calls = 0;
    const scope = effectScope();
    scope.run(() => {
      const f = useFormModel<Sample>({
        defaultValues: createSample,
        validators: {
          change: {
            name: [
              {
                required: true,
                validate: () => {
                  calls++;
                  return undefined;
                },
              },
            ],
          },
        },
        debounce: 250,
      });
      f.value.name = "x";
    });
    await nextTick();

    scope.stop();
    vi.advanceTimersByTime(5000);
    await nextTick();

    expect(calls).toBe(0);
  } finally {
    vi.useRealTimers();
  }
});

it("reportErrors with flat error map: empty fields cleared, valid updates accordingly", () => {
  const form = useFormModel<Sample>({ defaultValues: createSample });

  form.validation.reportErrors({ name: "必填", tags: "" });
  expect(form.validation.hints.name).toEqual([{ severity: "error", message: "必填", source: "manual" }]);
  expect(form.validation.hints.tags).toBeUndefined();
  expect(form.validation.valid).toBe(false);

  form.validation.reportErrors({ name: "" });
  expect(form.validation.hints.name).toBeUndefined();
  expect(form.validation.valid).toBe(true);
});

it("fieldSink reuses reportErrors, marks source as backend", () => {
  const form = useFormModel<Sample>({ defaultValues: createSample });
  form.validation.fieldSink({ fieldErrors: { name: "已存在" } } as never);
  expect(form.validation.hints.name).toEqual([{ severity: "error", message: "已存在", source: "backend" }]);
});

describe("topHint", () => {
  it("takes highest priority error > warning > info, first one on ties", () => {
    expect(topHint(undefined)).toBeUndefined();
    expect(topHint([])).toBeUndefined();
    expect(
      topHint([
        { severity: "info", message: "i" },
        { severity: "error", message: "e" },
        { severity: "warning", message: "w" },
      ])?.message,
    ).toBe("e");
    expect(
      topHint([
        { severity: "info", message: "i1" },
        { severity: "info", message: "i2" },
      ])?.message,
    ).toBe("i1");
  });
});

describe("markFieldClean (per-field save advances baseline)", () => {
  interface Pair {
    title: string;
    desc: string;
  }

  const createPair = () => useFormModel<Pair>({ defaultValues: () => ({ title: "", desc: "" }) });

  it("only merges that field into baseline, other fields stay dirty with unchanged values", async () => {
    const form = createPair();
    form.value.title = "t";
    form.value.desc = "d";
    await nextTick();
    expect(form.dirtyFields).toEqual(new Set(["title", "desc"]));

    form.markFieldClean("title");

    expect(form.value.title).toBe("t");
    expect(form.dirtyFields).toEqual(new Set(["desc"]));
    expect(form.dirty).toBe(true);
  });

  it("recomputes dirty synchronously: caller can immediately decide whether to clear the draft", () => {
    const form = createPair();
    form.value.title = "t";
    form.markFieldClean("title");
    expect(form.dirty).toBe(false);
  });

  it("idempotent when value unchanged, no dirty mark", () => {
    const form = createPair();
    form.markFieldClean("title");
    expect(form.dirty).toBe(false);
    expect(form.dirtyFields.size).toBe(0);
  });

  it("baseline stores deep copy: later in-place array edits are still detected as dirty", async () => {
    const form = useFormModel<{ tags: string[] }>({ defaultValues: () => ({ tags: [] }) });
    form.value.tags = ["a"];
    await nextTick();
    form.markFieldClean("tags");
    expect(form.dirty).toBe(false);

    form.value.tags.push("b");
    await nextTick();
    expect(form.dirty).toBe(true);
  });
});

describe("isDirty (field path change detection)", () => {
  interface Nested {
    sourceAttrs: { homeUrl?: string; repoId?: number };
  }

  it("supports dot paths: only genuinely changed nested fields are marked", () => {
    const form = useFormModel<Nested>({
      defaultValues: () => ({ sourceAttrs: { homeUrl: "https://old", repoId: 1 } }),
      highlightChanged: true,
    });
    expect(form.highlightChanged).toBe(true);
    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(false);

    form.value.sourceAttrs.homeUrl = "https://new";

    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(true);
    expect(form.isDirty("sourceAttrs.repoId")).toBe(false);
  });

  it("markFieldClean cleans the corresponding path", () => {
    const form = useFormModel<Nested>({
      defaultValues: () => ({ sourceAttrs: { homeUrl: "https://old", repoId: 1 } }),
    });
    form.value.sourceAttrs.homeUrl = "https://new";
    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(true);

    form.markFieldClean("sourceAttrs");

    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(false);
  });

  it("markFieldClean supports nested paths, does not clear sibling fields", () => {
    const form = useFormModel<Nested>({
      defaultValues: () => ({ sourceAttrs: { homeUrl: "https://old", repoId: 1 } }),
    });
    form.value.sourceAttrs.homeUrl = "https://new";
    form.value.sourceAttrs.repoId = 2;

    form.markFieldClean("sourceAttrs.homeUrl");

    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(false);
    expect(form.isDirty("sourceAttrs.repoId")).toBe(true);
  });
});

describe("normalize (field value normalization)", () => {
  interface OptionalText {
    description?: string | null;
    keepEmpty?: string;
  }

  it("normalizes on load: undefined / null / empty string all become empty string, no dirty mark", async () => {
    const form = useFormModel<OptionalText>({
      defaultValues: () => ({ description: undefined }),
      normalize: { description: emptyText },
    });

    form.reset({ description: null });
    expect(form.value.description).toBe("");
    expect(form.dirty).toBe(false);

    form.value.description = undefined;
    await nextTick();
    expect(form.value.description).toBe("");
    expect(form.dirty).toBe(false);
  });

  it("emptyTextToUndefined: PUT-semantic fields normalize to undefined, clearing expressed on submit", async () => {
    const form = useFormModel<OptionalText>({
      defaultValues: () => ({ description: undefined }),
      normalize: { description: emptyTextToUndefined },
    });

    form.reset({ description: "" });
    expect(form.value.description).toBeUndefined();
    expect(form.dirty).toBe(false);

    form.value.description = null;
    await nextTick();
    expect(form.value.description).toBeUndefined();
    expect(form.dirty).toBe(false);
  });

  it("undeclared fields use strict comparison", async () => {
    const form = useFormModel<OptionalText>({
      defaultValues: () => ({ description: undefined, keepEmpty: undefined }),
      normalize: { description: emptyText },
    });

    form.value.keepEmpty = "";
    await nextTick();

    expect(form.value.keepEmpty).toBe("");
    expect(form.dirty).toBe(true);
  });

  it("nested field declaration: normalizes only declared leaves", async () => {
    interface Nested {
      sourceAttrs: { homeUrl?: string | null; repoId?: number };
    }

    const form = useFormModel<Nested>({
      defaultValues: () => ({ sourceAttrs: { homeUrl: undefined, repoId: 1 } }),
      normalize: { sourceAttrs: { homeUrl: emptyText } },
    });

    form.value.sourceAttrs.homeUrl = undefined;
    await nextTick();
    expect(form.value.sourceAttrs.homeUrl).toBe("");
    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(false);

    form.value.sourceAttrs.repoId = 2;
    expect(form.isDirty("sourceAttrs.repoId")).toBe(true);
  });
});
