/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AuthTokenVO, LoginForm, LoginVO, MfaLoginForm, PasswordChangeForm } from "@/api/schema";

import { defineApi, POST, typeOf } from "@/shared/http/dsl";

export const AuthApi = defineApi({
  login: POST({
    url: "/auth/login",
    returns: typeOf<LoginVO>(),
    body: typeOf<LoginForm>(),
  }),
  loginMfa: POST({
    url: "/auth/login/mfa",
    returns: typeOf<LoginVO>(),
    body: typeOf<MfaLoginForm>(),
  }),
  renewToken: POST({
    url: "/auth/renew",
    returns: typeOf<AuthTokenVO>(),
  }),
  changePassword: POST({
    url: "/auth/change-password",
    returns: typeOf<void>(),
    body: typeOf<PasswordChangeForm>(),
  }),
  logout(): Promise<void> {
    return Promise.resolve();
  },
});
