/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ComputedRef } from "vue";
import type { FormModel } from "./useFormModel";
import type { MutationHandle } from "@/shared/composables/useMutation";
import { useMutation } from "@/shared/composables/useMutation";
import type { AppError } from "@/shared/contract";
import { clone, deepEqual } from "./equality";

export interface FormActionOptions<T, TVars, TData> {
  submit: (vars: TVars) => Promise<TData>;

  /** Must whitelist when the field set is a superset of the DTO: the backend rejects unknown props. */
  build?: (data: T) => TVars;

  extraValidate?: (data: T) => Record<string, string | undefined>;

  onSuccess?: (data: TData, vars: TVars) => void;

  errorsToCaller?: boolean;
}

export interface FormAction<T, TVars, TData> {
  readonly mutation: MutationHandle<TVars, TData>;
  readonly error: Readonly<ComputedRef<AppError | undefined>>;
  readonly loading: Readonly<ComputedRef<boolean>>;
  submit: () => Promise<boolean>;
  reset: (values?: T) => void;
}

export function useFormAction<T extends object, TVars = T, TData = unknown>(
  form: FormModel<T>,
  options: FormActionOptions<T, TVars, TData>,
): FormAction<T, TVars, TData> {
  let submitted: T | null = null;

  const mutation = useMutation<TVars, TData>(options.submit, {
    fieldSink: form.validation.fieldSink,
    errorsToCaller: options.errorsToCaller ?? true,
    onSuccess: (data, vars) => {
      // Edits made while the request was in flight are still unsaved: only commit a form that matches the snapshot.
      if (submitted != null && deepEqual(form.value, submitted)) {
        form.draft?.commit();
      }
      submitted = null;
      options.onSuccess?.(data, vars);
    },
  });

  async function submit(): Promise<boolean> {
    // Mutations queue now instead of deduping, so a second submit while the first is in flight would write twice.
    if (mutation.loading.value) {
      return false;
    }
    form.validation.validate();
    const extra = options.extraValidate?.(form.value);
    if (extra) {
      form.validation.reportErrors(extra);
    }
    if (!form.validation.valid) {
      return false;
    }
    const build = options.build ?? ((data: T): TVars => ({ ...data }) as unknown as TVars);
    submitted = clone(form.value);
    return (await mutation.run(build(form.value))).ok;
  }

  function reset(values?: T): void {
    submitted = null;
    form.reset(values);
    mutation.reset();
  }

  return {
    mutation,
    error: mutation.error,
    loading: mutation.loading,
    submit,
    reset,
  };
}
