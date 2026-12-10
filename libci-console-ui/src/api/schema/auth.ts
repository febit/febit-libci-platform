/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountVO } from "./account";

export interface LoginForm {
  username: string;
  password: string;
}

export interface LoginVO {
  token?: string;
  expireAt?: string;
  account?: AccountVO;
  mfaRequired: boolean;
  mfaToken?: string;
}

export interface MfaLoginForm {
  mfaToken: string;
  code: string;
}

export interface MfaCodeForm {
  code: string;
}

export interface MfaEnrollVO {
  secret: string;
  otpauthUri: string;
}

export interface AuthTokenVO {
  token: string;
  expireAt: string;
}

export interface PasswordChangeForm {
  oldPassword: string;
  newPassword: string;
}
