/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { ciVariableUpsertBody } from "./ci-variable";

describe("ciVariableUpsertBody", () => {
  it("new variable keeps empty value", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "" });
    expect(body.rawValue).toBe("");
  });

  it("editing plain variable keeps empty value", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "" }, { isMasked: false, isHidden: false });
    expect(body.rawValue).toBe("");
  });

  it("masked variable with empty input -> omits value", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "", masked: true }, { isMasked: true });
    expect("value" in body).toBe(false);
  });

  it("hidden variable with empty input -> omits value", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "", hidden: true }, { isHidden: true });
    expect("value" in body).toBe(false);
  });

  it("masked variable with new input -> submits new value", () => {
    const body = ciVariableUpsertBody({ key: "A", rawValue: "new", masked: true }, { isMasked: true });
    expect(body.rawValue).toBe("new");
  });

  it("keeps input form object unchanged", () => {
    const form = { key: "A", rawValue: "", masked: true };
    ciVariableUpsertBody(form, { isMasked: true });
    expect(form.rawValue).toBe("");
  });
});
