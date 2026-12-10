/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter, Ref } from "vue";
import { computed, getCurrentScope, nextTick, onScopeDispose, reactive, toValue, watch } from "vue";
import type { AppError } from "@/shared/contract";
import { useDebounceFn } from "@vueuse/core";
import type {
  ConstraintRule,
  FieldHint,
  FieldHints,
  HintSource,
  LabelMap,
  SchemaAdapter,
  ValidationTrigger,
} from "./formSchema";

export interface ValidationOptions<T, S> {
  form: Ref<T>;
  adapter: SchemaAdapter<T, S>;
  schema?: MaybeRefOrGetter<S>;
  validators?: Partial<Record<ValidationTrigger, S>>;
  constraints?: ConstraintRule<T>[];
  labels?: LabelMap<T>;
  debounce: number;
  maxWait?: number;
  preserveErrors: boolean;
}

export interface ValidationCore {
  readonly hints: FieldHints;
  readonly valid: boolean;
  readonly required: readonly string[];
  validate: () => boolean;
  validateField: (field: string) => boolean;
  reset: () => void;
  report: (hints: FieldHints) => void;
  reportErrors: (errors: Record<string, string | undefined>, source?: HintSource) => void;
  fieldSink: (err: AppError) => void;
}

export function createValidation<T extends object, S>(options: ValidationOptions<T, S>): ValidationCore {
  const { form, adapter, schema, validators = {}, constraints = [], labels = {} } = options;

  const hints = reactive<Record<string, FieldHint[]>>({});
  // Generation instead of timer cancellation: a stale edit queued before reset must not paint errors.
  let generation = 0;
  // Loading values replaces the whole form: the field watchers fire too, but nothing should be validated yet.
  let suppressAutoValidate = false;

  function clearAll(): void {
    for (const key of Object.keys(hints)) {
      delete hints[key];
    }
    generation++;
    suppressAutoValidate = true;
    void nextTick(() => {
      suppressAutoValidate = false;
    });
  }

  const changeSchema = computed(() => toValue(validators.change) ?? toValue(schema));
  const submitSchema = computed(() => toValue(validators.submit) ?? changeSchema.value);

  function computeHints(only?: string): Record<string, FieldHint[]> {
    const targetSchema = only ? (changeSchema.value ?? submitSchema.value) : submitSchema.value;
    const out: Record<string, FieldHint[]> = {};
    if (targetSchema) {
      const got = only
        ? adapter.validateField(only, form.value, targetSchema, labels)
        : adapter.validateAll(form.value, targetSchema, labels);
      for (const [field, list] of Object.entries(got)) {
        if (list?.length) {
          out[field] = [...list];
        }
      }
    }
    for (const constraint of constraints) {
      for (const [field, list] of Object.entries(constraint.validate(form.value))) {
        if (!list?.length || (only && field !== only)) {
          continue;
        }
        out[field] = [
          ...(out[field] ?? []),
          ...list.map(hint => (hint.source === "schema" ? { ...hint, source: "manual" as const } : hint)),
        ];
      }
    }
    return out;
  }

  const valid = computed(() => !Object.values(hints).some(list => list.some(hint => hint.severity === "error")));

  function validate(): boolean {
    clearAll();
    Object.assign(hints, computeHints());
    registerFieldWatches();
    return valid.value;
  }

  function validateField(field: string): boolean {
    const out = computeHints(field);
    if (out[field]?.length) {
      hints[field] = out[field];
    } else {
      delete hints[field];
    }
    registerFieldWatches();
    return !out[field]?.some(hint => hint.severity === "error");
  }

  function report(next: FieldHints): void {
    for (const [field, list] of Object.entries(next)) {
      if (list?.length) {
        hints[field] = [...list];
      } else {
        delete hints[field];
      }
    }
    registerFieldWatches();
  }

  function reportErrors(map: Record<string, string | undefined>, source: HintSource = "manual"): void {
    const out: Record<string, FieldHint[]> = {};
    for (const [field, message] of Object.entries(map)) {
      // Clearing one source must not erase schema/constraint errors on the same field.
      const kept = (hints[field] ?? []).filter(hint => hint.source !== source);
      out[field] = message ? [...kept, { severity: "error", message, source }] : kept;
    }
    report(out);
  }

  function fieldSink(err: AppError): void {
    reportErrors(err.fieldErrors ?? {}, "backend");
  }

  // Per field, not a whole-form watch: the latter cannot locate the field and lights up untouched ones.
  let stopFieldWatches: (() => void)[] = [];
  let watchedFields: readonly string[] = [];

  function registerFieldWatches(): void {
    const schemaFields = changeSchema.value ? adapter.fields(changeSchema.value) : [];
    const fields = [...new Set([...schemaFields, ...Object.keys(hints)])];
    if (watchedFields.length === fields.length && watchedFields.every((field, i) => field === fields[i])) {
      return;
    }
    for (const stop of stopFieldWatches) {
      stop();
    }
    stopFieldWatches = [];
    generation++;
    // A field dropped from the schema must not keep a schema hint that blocks valid.
    const retained = new Set(fields);
    for (const field of watchedFields) {
      if (retained.has(field)) {
        continue;
      }
      const otherHints = hints[field]?.filter(hint => hint.source !== "schema") ?? [];
      if (otherHints.length) {
        hints[field] = otherHints;
      } else {
        delete hints[field];
      }
    }
    watchedFields = fields;

    for (const field of fields) {
      const run = useDebounceFn(
        (at: number) => {
          if (at !== generation) {
            return;
          }
          validateField(field);
        },
        options.debounce,
        options.maxWait === undefined ? {} : { maxWait: options.maxWait },
      );

      stopFieldWatches.push(
        watch(
          () => (form.value as Record<string, unknown>)[field],
          () => {
            if (options.preserveErrors) {
              delete hints[field];
            }
            if (suppressAutoValidate) {
              return;
            }
            run(generation);
          },
        ),
      );
    }
  }

  watch(
    changeSchema,
    schema => {
      // Only a schema change drops schema hints; submit-only schemas still need their errors after validate().
      const known = new Set(schema ? adapter.fields(schema) : []);
      for (const field of Object.keys(hints)) {
        if (known.has(field)) {
          continue;
        }
        const kept = hints[field]?.filter(hint => hint.source !== "schema") ?? [];
        if (kept.length) {
          hints[field] = kept;
        } else {
          delete hints[field];
        }
      }
      registerFieldWatches();
    },
    { immediate: true },
  );

  if (getCurrentScope()) {
    onScopeDispose(() => {
      // The bump is required: debounceFilter does not cancel pending timers on scope dispose.
      generation++;
      for (const stop of stopFieldWatches) {
        stop();
      }
      stopFieldWatches = [];
    });
  }

  return {
    get hints() {
      return hints;
    },
    get valid() {
      return valid.value;
    },
    get required() {
      return submitSchema.value ? adapter.requiredFields(submitSchema.value) : [];
    },
    validate,
    validateField,
    reset: clearAll,
    report,
    reportErrors,
    fieldSink,
  };
}
