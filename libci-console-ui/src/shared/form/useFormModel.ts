/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { InjectionKey, MaybeRefOrGetter, Ref } from "vue";
import { inject, provide, ref, watch } from "vue";
import type { AppError } from "@/shared/contract";
import { clone, deepEqual } from "./equality";
import type {
  ConstraintRule,
  FieldHint,
  FieldHints,
  FormSchema,
  HintSource,
  LabelMap,
  SchemaAdapter,
  ValidationTrigger,
} from "./formSchema";
import { formSchemaAdapter, topHint } from "./formSchema";
import { createDirtyTracker } from "./formDirty";
import type { FormDraft, FormModelDraftOptions } from "./formDraft";
import { createDraftBinding } from "./formDraft";
import { createValidation } from "./formValidation";

export * from "./formSchema";
export type { FormDraft, FormModelDraftOptions } from "./formDraft";

export interface FormModelValidation {
  readonly hints: FieldHints;
  validate: () => boolean;
  validateField: (field: string) => boolean;
  reset: () => void;
  report: (hints: FieldHints) => void;
  reportErrors: (errors: Record<string, string | undefined>, source?: HintSource) => void;
  readonly fieldSink: (err: AppError) => void;

  readonly valid: boolean;
  hintOf: (field: string) => FieldHint | undefined;
  readonly required: readonly string[];
}

export interface FormModel<T> extends Ref<T> {
  reset: (values?: T, options?: { keepDirty?: boolean }) => void;

  readonly dirty: boolean;
  readonly dirtyFields: ReadonlySet<string>;
  isDirty: (path: string) => boolean;
  markClean: () => void;
  markFieldClean: (field: string) => void;
  readonly highlightChanged: boolean;

  readonly validation: FormModelValidation;

  readonly draft?: FormDraft<T>;
}

export type NormalizeFn<T> = (value: T) => T;

export type NormalizeSpec<T> = {
  [K in keyof T]?: NonNullable<T[K]> extends readonly unknown[]
    ? NormalizeFn<T[K]>
    : NonNullable<T[K]> extends object
      ? NormalizeFn<T[K]> | NormalizeSpec<NonNullable<T[K]>>
      : NormalizeFn<T[K]>;
};

export function emptyTextToUndefined(value: string | null | undefined): string | undefined {
  return value == null || value === "" ? undefined : value;
}

export function emptyText(value: string | null | undefined): string {
  return emptyTextToUndefined(value) ?? "";
}

function applyNormalize<T extends object>(values: T, spec: NormalizeSpec<T> | undefined): T {
  if (!spec) {
    return values;
  }
  const out: Record<string, unknown> = { ...(values as Record<string, unknown>) };
  for (const [key, entry] of Object.entries(spec)) {
    if (!(key in out)) {
      continue;
    }
    const current = out[key];
    if (typeof entry === "function") {
      out[key] = (entry as (value: unknown) => unknown)(current);
    } else if (current != null && typeof current === "object" && !Array.isArray(current)) {
      out[key] = applyNormalize(current as Record<string, unknown>, entry as NormalizeSpec<Record<string, unknown>>);
    }
  }
  return out as T;
}

export interface FormModelOptions<T, S = FormSchema> {
  defaultValues: T | (() => T);

  normalize?: NormalizeSpec<T>;
  adapter?: SchemaAdapter<T, S>;
  schema?: MaybeRefOrGetter<S>;
  validators?: Partial<Record<ValidationTrigger, S>>;
  constraints?: ConstraintRule<T>[];
  labels?: LabelMap<T>;
  visibility?: "live";
  preserveErrors?: boolean;
  debounce?: number;
  maxWait?: number;
  draft?: FormModelDraftOptions;
  highlightChanged?: boolean;
}

export function useFormModel<T extends object, S = FormSchema>(options: FormModelOptions<T, S>): FormModel<T> {
  const {
    schema,
    validators,
    constraints,
    labels,
    normalize,
    debounce = 250,
    maxWait,
    preserveErrors = true,
    highlightChanged = false,
  } = options;
  const adapter = (options.adapter ?? formSchemaAdapter) as unknown as SchemaAdapter<T, S>;

  const initialDefaults: T | (() => T) = options.defaultValues;
  let defaults: T | (() => T) = initialDefaults;

  function makeDefault(): T {
    const values = typeof defaults === "function" ? (defaults as () => T)() : clone(defaults);
    return applyNormalize(values, normalize);
  }

  // reset(values) replaces defaults with a loaded snapshot that may hold plaintext credentials.
  function makeInitialDefault(): T {
    const values = typeof initialDefaults === "function" ? (initialDefaults as () => T)() : clone(initialDefaults);
    return applyNormalize(values, normalize);
  }

  const form = ref(makeDefault()) as Ref<T>;
  const dirty = createDirtyTracker(form, form.value);

  watch(
    form,
    () => {
      if (!normalize) {
        return;
      }
      const normalized = applyNormalize(form.value, normalize);
      if (!deepEqual(normalized, form.value)) {
        form.value = normalized;
      }
    },
    { deep: true, flush: "sync" },
  );

  function loadValues(values: T): void {
    const normalized = applyNormalize(values, normalize);
    form.value = clone(normalized);
    dirty.rebase(normalized);
    validation.reset();
  }

  const validation = createValidation<T, S>({
    form,
    adapter,
    schema,
    validators,
    constraints,
    labels,
    debounce,
    maxWait,
    preserveErrors,
  });

  const draft = createDraftBinding(options.draft, {
    form,
    isDirty: () => dirty.dirty,
    readBaseline: () => dirty.baseline,
    rebase: dirty.rebase,
    markClean: dirty.markClean,
    loadValues,
    makeInitialDefault,
  });

  function reset(values?: T, resetOptions?: { keepDirty?: boolean }): void {
    const next = values === undefined ? makeDefault() : applyNormalize(clone(values), normalize);
    if (values !== undefined) {
      defaults = (): T => clone(next);
    }

    let toApply = next;
    if (resetOptions?.keepDirty && dirty.dirtyFields.size > 0) {
      const current = form.value as Record<string, unknown>;
      const merged = { ...(next as Record<string, unknown>) };
      for (const field of dirty.dirtyFields) {
        merged[field] = current[field];
      }
      toApply = merged as T;
    }

    draft.settle();
    draft.invalidate();
    loadValues(toApply);
    // keepDirty: rebase on the load target, not the merge, so only kept dirty fields stay dirty.
    if (resetOptions?.keepDirty) {
      dirty.rebase(next);
    }
    draft.detect(!resetOptions?.keepDirty);
  }

  const validationView: FormModelValidation = {
    get hints() {
      return validation.hints;
    },
    validate: validation.validate,
    validateField: validation.validateField,
    reset: validation.reset,
    report: validation.report,
    reportErrors: validation.reportErrors,
    fieldSink: validation.fieldSink,
    get valid() {
      return validation.valid;
    },
    hintOf: field => topHint(validation.hints[field]),
    get required() {
      return validation.required;
    },
  };

  // Non-enumerable so reactive never walks/serializes the methods; templates auto-unwrap `form`, scripts must destructure.
  return Object.defineProperties(form, {
    reset: { value: reset, enumerable: false },
    dirty: { get: () => dirty.dirty, enumerable: false },
    dirtyFields: { get: () => dirty.dirtyFields, enumerable: false },
    isDirty: { value: dirty.isDirty, enumerable: false },
    markClean: { value: dirty.markClean, enumerable: false },
    markFieldClean: { value: dirty.markFieldClean, enumerable: false },
    highlightChanged: { value: highlightChanged, enumerable: false },
    validation: { value: validationView, enumerable: false },
    draft: { value: draft.handle, enumerable: false },
  }) as FormModel<T>;
}

export interface LcFormModelContext {
  readonly validation: Pick<FormModelValidation, "hints" | "required">;
  readonly isDirty?: (path: string) => boolean;
  readonly highlightChanged?: boolean;
}

export const LC_FORM_MODEL_KEY: InjectionKey<LcFormModelContext> = Symbol("lc-form-model");
export const LC_FORM_VALUE_KEY: InjectionKey<Ref<unknown>> = Symbol("lc-form-value");
export const LC_FORM_HIGHLIGHT_CHANGED_KEY: InjectionKey<boolean> = Symbol("lc-form-highlight-changed");

/** Provide both views under distinct keys: a validation-only host must never satisfy an injectFormValue caller. */
export function provideFormModel<T extends object>(model: FormModel<T>): void {
  provide(LC_FORM_MODEL_KEY, model);
  provide(LC_FORM_VALUE_KEY, model);
}

export function injectFormValue<T>(): Ref<T> {
  const model = inject(LC_FORM_VALUE_KEY);
  if (!model) {
    throw new Error("[form] LC_FORM_VALUE_KEY is not provided");
  }
  return model as Ref<T>;
}
