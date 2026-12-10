/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountUpdateForm, AccountVO, AvatarForm, MfaCodeForm, MfaEnrollVO } from "@/api/schema";
import { defineApi, DELETE, GET, POST, PUT, typeOf } from "@/shared/http/dsl";

export const UserApi = defineApi({
  me: GET({
    url: "/user",
    returns: typeOf<AccountVO>(),
  }),
  update: PUT({
    url: "/user",
    returns: typeOf<AccountVO>(),
    body: typeOf<AccountUpdateForm>(),
  }),
  permissions: GET({
    url: "/user/permissions",
    returns: typeOf<string[]>(),
  }),
});

export const UserAvatarApi = defineApi({
  set: PUT({
    url: "/user/avatar",
    returns: typeOf<AccountVO>(),
    body: typeOf<AvatarForm>(),
  }),
  delete: DELETE({
    url: "/user/avatar",
    returns: typeOf<void>(),
  }),
});

export const UserMfaApi = defineApi({
  enroll: POST({
    url: "/user/mfa/enroll",
    returns: typeOf<MfaEnrollVO>(),
  }),
  enable: POST({
    url: "/user/mfa/enable",
    returns: typeOf<void>(),
    body: typeOf<MfaCodeForm>(),
  }),
  disable: POST({
    url: "/user/mfa/disable",
    returns: typeOf<void>(),
    body: typeOf<MfaCodeForm>(),
  }),
});
