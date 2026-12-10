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
  it("返回宿主 provide 的表单模型", () => {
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

  it("宿主未 provide 时抛错，而非静默产出 undefined", () => {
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
  it("初始化来自 defaultValues，reset 产出全新对象且不共享嵌套引用", () => {
    const form = useFormModel({ defaultValues: createSample });
    expect(form.value).toEqual({ name: "", tags: [] });

    const before = form.value.tags;
    form.value.tags.push("x");
    form.value.name = "dirty";
    form.reset();

    expect(form.value).toEqual({ name: "", tags: [] });
    expect(form.value.tags).not.toBe(before);
  });

  it("reset(values) 装载数据并更新默认态（重置与装载是同一件事）", () => {
    const form = useFormModel({ defaultValues: createSample });
    form.reset({ name: "loaded", tags: ["a"] });
    expect(form.value.name).toBe("loaded");

    form.reset();
    expect(form.value.name).toBe("loaded");
  });

  it("dirty 为 compare 语义：改回原值即回到 pristine", async () => {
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

  it("markClean 把当前值设为基线", async () => {
    const form = useFormModel({ defaultValues: createSample });
    form.value.name = "edited";
    await nextTick();
    expect(form.dirty).toBe(true);

    form.markClean();
    expect(form.dirty).toBe(false);
    expect(form.value.name).toBe("edited");
  });

  it("keepDirty：覆盖 pristine 字段、保留脏字段，且脏字段仍为 dirty", async () => {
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

  it("validate 全量产出 hints，并据此判定 valid", () => {
    const form = useFormModel({ defaultValues: createSample, validators: { change: nameSchema } });
    expect(form.validation.validate()).toBe(false);
    expect(form.validation.hints.name?.[0]?.severity).toBe("error");
    expect(form.validation.valid).toBe(false);

    form.value.name = "ok";
    expect(form.validation.validate()).toBe(true);
    expect(form.validation.valid).toBe(true);
  });

  it("schema 等价于 change / submit 共用同一份规则", () => {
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

  it("schema 也会挂早期校验（等同只给 change）", async () => {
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

  it("动态 schema 新增字段后，新字段也挂早期校验", async () => {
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

  it("动态 schema 移除字段后，残留的 schema 错误不再挡住提交", async () => {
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

  it("动态 schema 移除字段时保留 backend 来源的错误", async () => {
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

  it("validators 优先于 schema：submit 被覆盖后按覆盖规则判定", () => {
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

  it("validation.reset 只丢弃校验产出，不动数据", () => {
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

  it("reset 使校验产出随数据一并失效（派生随源失效）", () => {
    const form = useFormModel({ defaultValues: createSample, validators: { change: nameSchema } });
    form.validation.validate();
    expect(form.validation.valid).toBe(false);

    form.reset();
    expect(form.validation.hints.name).toBeUndefined();
  });

  it("report 按字段覆盖，未提及字段保持", () => {
    const form = useFormModel({ defaultValues: createSample });
    form.validation.report({ name: [{ severity: "error", message: "a", source: "manual" }] });
    form.validation.report({ tags: [{ severity: "warning", message: "b", source: "manual" }] });

    expect(form.validation.hints.name?.[0]?.message).toBe("a");
    expect(form.validation.hints.tags?.[0]?.message).toBe("b");

    form.validation.report({ name: [] });
    expect(form.validation.hints.name).toBeUndefined();
    expect(form.validation.hints.tags?.[0]?.message).toBe("b");
  });

  it("fieldSink 把后端字段错误转为 backend 来源的提示", () => {
    const form = useFormModel({ defaultValues: createSample });
    form.validation.fieldSink({ fieldErrors: { name: "taken" } } as never);
    expect(form.validation.hints.name).toEqual([{ severity: "error", message: "taken", source: "backend" }]);
  });

  it("约束字段的后端错误在输入后自动清除", async () => {
    const form = useFormModel({ defaultValues: createSample });
    form.validation.fieldSink({ fieldErrors: { confirm: "mismatch" } } as never);
    expect(form.validation.hints.confirm?.[0]?.message).toBe("mismatch");

    form.value.confirm = "ok";
    await nextTick();
    expect(form.validation.hints.confirm).toBeUndefined();
  });

  it("reportErrors 清空某一来源时不抹掉 schema 错误", () => {
    const form = useFormModel({ defaultValues: createSample, schema: nameSchema });
    expect(form.validation.validate()).toBe(false);
    expect(form.validation.hints.name?.[0]?.source).toBe("schema");

    form.validation.reportErrors({ name: undefined });
    expect(form.validation.hints.name?.[0]?.source).toBe("schema");
    expect(form.validation.valid).toBe(false);
  });

  it("constraints 支持跨字段约束（字段规则只见单值）", () => {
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

  it("constraint 误标 schema 来源时，动态字段移除仍保留该错误", async () => {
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

  it("labels 单一声明：经 ctx.label 注入消息，未声明时回落字段名", () => {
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

  it("早期校验：字段变更先清错，防抖后再单字段校验", async () => {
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

  it("只给 submit 不给 change：输入时不校验，提交时才校验", async () => {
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

it("加载不满足校验的已有值时不自动报红（加载不是用户编辑）", async () => {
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

it("reset 之后上一次编辑排队的校验不会落地（代次守卫）", async () => {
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

it("作用域停止后无残留：排队中的防抖校验不落地", async () => {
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

it("reportErrors 声明扁平错误表：空值字段被清除，valid 随之变化", () => {
  const form = useFormModel<Sample>({ defaultValues: createSample });

  form.validation.reportErrors({ name: "必填", tags: "" });
  expect(form.validation.hints.name).toEqual([{ severity: "error", message: "必填", source: "manual" }]);
  expect(form.validation.hints.tags).toBeUndefined();
  expect(form.validation.valid).toBe(false);

  form.validation.reportErrors({ name: "" });
  expect(form.validation.hints.name).toBeUndefined();
  expect(form.validation.valid).toBe(true);
});

it("fieldSink 复用 reportErrors，来源标记为 backend", () => {
  const form = useFormModel<Sample>({ defaultValues: createSample });
  form.validation.fieldSink({ fieldErrors: { name: "已存在" } } as never);
  expect(form.validation.hints.name).toEqual([{ severity: "error", message: "已存在", source: "backend" }]);
});

describe("topHint", () => {
  it("按 error > warning > info 取最高优先级，同级取首条", () => {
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

describe("markFieldClean（逐字段保存推进基线）", () => {
  interface Pair {
    title: string;
    desc: string;
  }

  const createPair = () => useFormModel<Pair>({ defaultValues: () => ({ title: "", desc: "" }) });

  it("只把该字段并入基线，其它字段保持脏、值不变", async () => {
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

  it("同步重算 dirty：调用方紧接着就能据此判断能否清草稿", () => {
    const form = createPair();
    form.value.title = "t";
    form.markFieldClean("title");
    expect(form.dirty).toBe(false);
  });

  it("值未变时幂等，不制造脏标记", () => {
    const form = createPair();
    form.markFieldClean("title");
    expect(form.dirty).toBe(false);
    expect(form.dirtyFields.size).toBe(0);
  });

  it("基线存深拷贝：后续就地修改数组仍会被判脏", async () => {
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

describe("isDirty（字段路径变更检测）", () => {
  interface Nested {
    sourceAttrs: { homeUrl?: string; repoId?: number };
  }

  it("支持点路径：只点亮真正变更的嵌套字段", () => {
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

  it("markFieldClean 后对应路径恢复干净", () => {
    const form = useFormModel<Nested>({
      defaultValues: () => ({ sourceAttrs: { homeUrl: "https://old", repoId: 1 } }),
    });
    form.value.sourceAttrs.homeUrl = "https://new";
    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(true);

    form.markFieldClean("sourceAttrs");

    expect(form.isDirty("sourceAttrs.homeUrl")).toBe(false);
  });

  it("markFieldClean 支持嵌套路径，不误清同级字段", () => {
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

describe("normalize（字段值归一化）", () => {
  interface OptionalText {
    description?: string | null;
    keepEmpty?: string;
  }

  it("载入时归一：undefined / null / 空串都落到空串，且不产生脏标记", async () => {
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

  it("emptyTextToUndefined：PUT 语义字段归一到 undefined，由提交侧表达清空", async () => {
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

  it("未声明字段保持严格比较", async () => {
    const form = useFormModel<OptionalText>({
      defaultValues: () => ({ description: undefined, keepEmpty: undefined }),
      normalize: { description: emptyText },
    });

    form.value.keepEmpty = "";
    await nextTick();

    expect(form.value.keepEmpty).toBe("");
    expect(form.dirty).toBe(true);
  });

  it("嵌套字段声明：只归一声明的叶子", async () => {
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
