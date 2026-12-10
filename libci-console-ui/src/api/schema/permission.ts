/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountVO } from "./account";

export interface PermissionAuthorizeForm {
  permissions: string[];
}

export interface AccountPermissionFilter {
  accountId?: number;
  code?: string;
}

export interface AccountPermissionVO {
  id?: number;
  accountId?: number;
  code?: string;
  createdAt?: string;
  updatedAt?: string;
  createdBy?: string;
  updatedBy?: string;
  account?: AccountVO;
}
