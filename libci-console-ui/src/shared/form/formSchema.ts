/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import i18n from "@/shared/i18n";

export type HintSeverity = "error" | "warning" | "info";

export type HintSource = "schema" | "backend" | "manual";

export interface FieldHint {
  readonly severity: HintSeverity;
  readonly message: string;
  readonly source?: HintSource;
}

export type FieldHints = Readonly<Record<string, readonly FieldHint[]>>;

const SEVERITY_RANK: Record<HintSeverity, number> = { error: 0, warning: 1, info: 2 };

export function topHint(hints: readonly FieldHint[] | undefined): FieldHint | undefined {
  if (!hints?.length) {
    return undefined;
  }
  return hints.reduce((best, hint) => (SEVERITY_RANK[hint.severity] < SEVERITY_RANK[best.severity] ? hint : best));
}

export interface FieldRuleContext {
  readonly label: string;
}

export type FieldValidator = (value: unknown, ctx: FieldRuleContext) => string | undefined;

export interface FieldRule {
  required: boolean;
  validate: FieldValidator;
}

export type FormSchema = Record<string, FieldRule[]>;

export type LabelMap<T> = Partial<Record<keyof T & string, string>>;

export interface ConstraintRule<T> {
  id?: string;
  validate: (data: T) => FieldHints;
}

export interface SchemaAdapter<T, S> {
  fields: (schema: S) => readonly string[];
  requiredFields: (schema: S) => readonly string[];
  validateAll: (data: T, schema: S, labels: LabelMap<T>) => FieldHints;
  validateField: (field: string, data: T, schema: S, labels: LabelMap<T>) => FieldHints;
}

export type ValidationTrigger = "change" | "submit";

export function resolveLabel<T>(labels: LabelMap<T>, field: string): string {
  const key = labels[field as keyof T & string];
  return key ? i18n.global.t(key) : field;
}

function runRules<T>(rules: readonly FieldRule[], value: unknown, labels: LabelMap<T>, field: string): FieldHint[] {
  const ctx: FieldRuleContext = { label: resolveLabel(labels, field) };
  for (const rule of rules) {
    const message = rule.validate(value, ctx);
    if (message) {
      return [{ severity: "error", message, source: "schema" }];
    }
  }
  return [];
}

export const formSchemaAdapter: SchemaAdapter<Record<string, unknown>, FormSchema> = {
  fields: schema => Object.keys(schema),
  requiredFields: schema =>
    Object.entries(schema)
      .filter(([, rules]) => rules.some(rule => rule.required))
      .map(([field]) => field),
  validateAll(data, schema, labels) {
    const out: Record<string, FieldHint[]> = {};
    for (const [field, rules] of Object.entries(schema)) {
      if (!rules) {
        continue;
      }
      const found = runRules(rules, data[field], labels, field);
      if (found.length) {
        out[field] = found;
      }
    }
    return out;
  },
  validateField(field, data, schema, labels) {
    const rules = schema[field];
    if (!rules) {
      return {};
    }
    const found = runRules(rules, data[field], labels, field);
    return found.length ? { [field]: found } : {};
  },
};
