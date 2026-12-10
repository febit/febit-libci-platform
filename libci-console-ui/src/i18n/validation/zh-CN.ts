/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// validation namespace keys must stay identical to en-US.ts (guarded by test).
export default {
  consecutiveSpace: "名称不能包含连续空格",
  derivedSlug: "名称无法生成有效 Slug，请手动填写",
  duplicate: {
    variableName: "变量名重复，请只保留一个值",
  },
  edge: {
    namespaceName: "命名空间名称不能以空格开头或结尾",
  },
  hyphen: {
    namespaceName: "命名空间名称不能只由连字符组成",
  },
  max: {
    count: "{label}不能超过 {max} 个",
    default: "{label}不能超过 {max} 个字符",
    name: "名称不能超过 {max} 个字符",
    namespaceName: "命名空间名称不能超过 {max} 个字符",
  },
  min: "{label}至少 {min} 个字符",
  pattern: {
    name: "名称须以字母或数字开头和结尾，仅允许字母数字及常见符号与单个空格",
    namespaceName: "命名空间名称仅允许字母、数字、空格及符号 - _ / $ {'{'} {'}'}，不可使用其他字符",
  },
  protectedRef: {
    edgeSpace: "分支规则不能以空格开头或结尾",
  },
  ref: {
    commit: "此处只填分支或标签，请从 Ref 列表选择提交",
  },
  required: {
    multi: "请至少选择一个{label}",
    select: "请选择{label}",
    text: "请填写{label}",
    variableName: "请填写变量名",
  },
  slug: "路径仅允许小写字母、数字与连字符，且不能以连字符开头或结尾",
  repoPath: "路径仅允许小写字母、数字、连字符与斜杠；各段不能以连字符开头或结尾，且不能为空",
  whitespace: {
    name: "名称不能包含换行、Tab 或全角空格等空白符",
  },
};
