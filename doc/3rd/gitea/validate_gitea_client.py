#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Full consistency check between the Gitea client of libci-clients (API endpoints + Models) and the
official Swagger document.

Single source of truth: the Swagger YAML in the local docs (doc/3rd/gitea/api-v1.yaml,
Gitea 1.27.3). This script **never touches the network or external material**; every conclusion
comes from text parsing of that YAML and the Java sources.

Checked dimensions:
  API  : for each @*Exchange method, compare whether (method, path) exists in the document, the
         query/path parameter names, and the request body schema name.
  Model: for each Java record (mapped to #/definitions/X), compare field names
         (camelCase -> snake_case) with the document schema property names (both directions).

Verdict scale:
  ERROR   Java has something the document does not (hallucinated field / misspelled parameter /
          non-existent path) -> must fix.
  WARN    A parameter required by the document is not provided by Java (capability gap).
  INFO    Java is a subset of the document (the document has more fields/parameters, either
          deliberately trimmed or still to be added) -> informational only.

Usage:
  python3 doc/3rd/gitea/validate_gitea_client.py [yaml_path] [client_dir]
"""
import os
import re
import sys

import yaml

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../.."))
YAML_PATH = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "doc/3rd/gitea/api-v1.yaml")
CLIENT_DIR = sys.argv[2] if len(sys.argv) > 2 else os.path.join(
    ROOT, "libci-clients/src/main/java/org/febit/libci/platform/clients/gitea"
)

HTTP_METHODS = {"get", "post", "delete", "put", "patch"}

# Client-internal abstractions / enums: no matching document schema, skip field checks.
# Note: GiteaRepoFilter is no longer an internal type — it binds the query parameters of
# /repos/search, so it now belongs to FILTER_MODELS and is checked against the endpoint query
# parameters (see parse_filter_model).
INTERNAL_MODELS = {"GiteaSubject", "GiteaRepoSubject", "GiteaBaseSubject"}
# Alias from an individual class name -> document definition name
DEF_ALIASES = {
    "GiteaApiError": "Error",
    "GiteaRepositorySearchResult": "RepositorySearchResult",
}
# Filter model -> (method, path): field wire names are checked against that endpoint's query
# parameters.
# page/limit are injected by the framework Pagination and are not part of the filter, so they are
# excluded from the comparison.
# Note: a filter is a "partial subset" of the endpoint query parameters; the rest come from
# @RequestParam / Pagination, so we only verify that every filter field is a legal wire name in
# the document (extra -> ERROR); parameters the document has but the filter does not cover are
# not reported as INFO here (the API section checks the "joint parameter set" as a whole).
FILTER_MODELS = {
    "GiteaRepoFilter": ("get", "/repos/search"),
    "GiteaCommitFilter": ("get", "/repos/{owner}/{repo}/commits"),
    "GiteaPullRequestFilter": ("get", "/repos/{owner}/{repo}/pulls"),
}


# --------------------------------------------------------------------------- #
# Swagger parsing
# --------------------------------------------------------------------------- #
def load_spec(path):
    with open(path, encoding="utf-8") as fh:
        return yaml.safe_load(fh)


def resolve_ref(spec, ref):
    node = spec
    for part in ref.lstrip("#/").split("/"):
        node = node[part]
    return node


def schema_props(spec, schema):
    """Merge every property of one schema (resolving $ref and allOf composition)."""
    if not schema:
        return {}
    if "$ref" in schema:
        return schema_props(spec, resolve_ref(spec, schema["$ref"]))
    props = {}
    for sub in schema.get("allOf", []):
        props.update(schema_props(spec, sub))
    for name, val in schema.get("properties", {}).items():
        props[name] = val
    return props


def normalize_path(p):
    """Drop the /api/v1 prefix and normalize regex path variables ({filepath:.+}) to {filepath}."""
    if p.startswith("/api/v1"):
        p = p[len("/api/v1"):]
    return re.sub(r"\{(\w+):[^}]*\}", r"{\1}", p)


def build_ops(spec):
    ops = {}
    for path, item in spec.get("paths", {}).items():
        for method, op in item.items():
            if method not in HTTP_METHODS:
                continue
            ops[(method, normalize_path(path))] = op
    return ops


# --------------------------------------------------------------------------- #
# Java parsing helpers
# --------------------------------------------------------------------------- #
def camel_to_snake(name):
    s = re.sub(r"(.)([A-Z][a-z]+)", r"\1_\2", name)
    s = re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", s)
    return s.lower()


def split_top(s):
    """Split on top-level commas (ignoring anything inside < > ( ))."""
    parts, depth, buf = [], 0, ""
    for ch in s:
        if ch in "<([":
            depth += 1
        elif ch in ">)]":
            depth -= 1
        elif ch == "," and depth == 0:
            parts.append(buf)
            buf = ""
            continue
        buf += ch
    if buf.strip():
        parts.append(buf)
    return parts


def strip_annotations(text):
    """Remove Java annotations (including fully qualified names and nested parentheses), e.g.
    @com.foo.Bar(x(y))."""
    out = []
    i, n = 0, len(text)
    while i < n:
        if text[i] == "@":
            j = i + 1
            while j < n and (text[j].isalnum() or text[j] in "._"):
                j += 1
            if j < n and text[j] == "(":
                depth = 0
                k = j
                while k < n:
                    if text[k] == "(":
                        depth += 1
                    elif text[k] == ")":
                        depth -= 1
                        if depth == 0:
                            k += 1
                            break
                    k += 1
                i = k
            else:
                i = j
        else:
            out.append(text[i])
            i += 1
    return "".join(out)


def wire_name(component):
    """Return the effective JSON wire name of a field: @JsonProperty("x") if present, otherwise
    the snake_case of the Java name."""
    m = re.search(r'@JsonProperty\(\s*"([^"]+)"\s*\)', component)
    if m:
        return m.group(1)
    clean = strip_annotations(component)
    toks = clean.split()
    if not toks:
        return ""
    return camel_to_snake(toks[-1].rstrip(";,"))


def _balanced(text, open_idx):
    """open_idx points at '('; return the content before its matching ')' (parentheses are
    balanced, so a ')' inside an annotation does not interfere)."""
    depth = 0
    j = open_idx
    n = len(text)
    while j < n:
        if text[j] == "(":
            depth += 1
        elif text[j] == ")":
            depth -= 1
            if depth == 0:
                return text[open_idx + 1 : j]
        j += 1
    return None


def strip_comments(text):
    """Remove /* */ block comments and // line comments so punctuation in comments cannot
    disturb field parsing."""
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.DOTALL)
    text = re.sub(r"//[^\n]*", "", text)
    return text


def record_fields(model_dir, type_name):
    """Read the top-level record of that name under model_dir and return its component wire names;
    None when it is not a record."""
    path = os.path.join(model_dir, type_name + ".java")
    if not os.path.exists(path):
        return None
    text = open(path, encoding="utf-8").read()
    m = re.search(r"\brecord\s+" + re.escape(type_name) + r"\s*\(", text)
    if not m:
        return None
    body = _balanced(text, m.end() - 1)
    if body is None:
        return None
    body = strip_comments(body)
    return [wire_name(c) for c in split_top(body) if c.strip()]


# --------------------------------------------------------------------------- #
# API check
# --------------------------------------------------------------------------- #
def parse_api(spec, ops, api_file, model_dir):
    text = open(api_file, encoding="utf-8").read()
    m = re.search(r'@HttpExchange\(\s*value\s*=\s*"([^"]+)"', text)
    base = m.group(1) if m else ""

    results = []
    for ann in re.finditer(r"@(Get|Post|Delete|Put|Patch)Exchange\(([^)]*)\)", text):
        method = ann.group(1).lower()
        url = ""
        um = re.search(r'url\s*=\s*"([^"]*)"', ann.group(2))
        if um:
            url = um.group(1)
        full = base + url
        if base.endswith("/") and url.startswith("/"):
            full = base + url[1:]
        elif not base.endswith("/") and url and not url.startswith("/"):
            full = base + "/" + url
        norm = normalize_path(full)
        op = ops.get((method, norm))

        # Take the method signature parameter list (the first (...) after the annotation)
        rest = text[ann.end():]
        sm = re.search(r"([A-Za-z_]\w*)\s*\((.*?)\)\s*;", rest, re.DOTALL)
        jq, jp, jbody = set(), set(), None
        if sm:
            for param in split_top(sm.group(2)):
                p = param.strip()
                if not p:
                    continue
                if "@RequestParamForm" in p:
                    tm = re.search(r"@RequestParamForm\s+(\S+)\s+(\S+)\s*$", p)
                    if tm:
                        for f in record_fields(model_dir, tm.group(1)) or []:
                            jq.add(f)
                elif "@RequestParam" in p:
                    nm = re.search(r'name\s*=\s*"([^"]+)"', p)
                    jq.add(nm.group(1) if nm else re.search(r"(\w+)\s*$", p).group(1))
                elif "@PathVariable" in p:
                    nm = re.search(r'(?:name\s*=\s*"([^"]+)"|"([^"]+)")', p)
                    jp.add((nm.group(1) or nm.group(2)))
                elif "@RequestBody" in p:
                    tm = re.search(r"@RequestBody\s+(?:required\s*=\s*\w+\s+)?" + r"(\S+)\s+(\S+)\s*$", p)
                    if tm:
                        jbody = tm.group(1)
                elif "Pagination" in p:
                    jq.update(["page", "limit"])

        yq, yp, ybody, yq_required = set(), set(), None, set()
        if op:
            for prm in op.get("parameters", []):
                pin = prm.get("in")
                if pin == "query":
                    yq.add(prm["name"])
                    if prm.get("required"):
                        yq_required.add(prm["name"])
                elif pin == "path":
                    yp.add(prm["name"])
                elif pin == "body":
                    ref = prm.get("schema", {}).get("$ref")
                    if ref:
                        ybody = ref.split("/")[-1]

        api_name = os.path.basename(api_file)[:-5]
        method_name = sm.group(1) if sm else "?"
        errors, warns, infos = [], [], []

        if not op:
            errors.append(f"端点未出现在文档中：{method.upper()} {norm}")
        else:
            # owner/repo are injected by the GiteaSubject resolver and Java does not declare
            # @PathVariable for them, so exclude them from the comparison
            jp_java = jp - {"owner", "repo"}
            yp_doc = yp - {"owner", "repo"}
            extra_q = jq - yq
            miss_q = yq - jq
            extra_p = jp_java - yp_doc
            miss_p = yp_doc - jp_java
            if extra_q:
                errors.append(f"query 参数在文档中不存在：{sorted(extra_q)} （文档有：{sorted(yq)}）")
            if extra_p:
                errors.append(f"path 变量在文档中不存在：{sorted(extra_p)}")
            if miss_p:
                errors.append(f"文档的 path 变量缺失：{sorted(miss_p)}")
            if miss_q:
                req_missing = sorted(miss_q & yq_required)
                if req_missing:
                    warns.append(f"文档 required 的 query 参数未提供：{req_missing}")
                infos.append(f"文档有但 Java 未提供的 query 参数（子集/待补）：{sorted(miss_q)}")
            if ybody and jbody:
                jdef = jbody[5:] if jbody.startswith("Gitea") else jbody
                if jdef != ybody:
                    infos.append(f"request body：Java={jbody} -> '{jdef}'，文档 body schema='{ybody}'")

        results.append((api_name, method_name, method.upper(), norm, errors, warns, infos))
    return results


# --------------------------------------------------------------------------- #
# Model check
# --------------------------------------------------------------------------- #
def parse_filter_model(spec, ops, model_dir, name):
    """Filter model: field wire names are checked against the query parameters of the endpoint it
    maps to (both directions).

    extra (in Java, not a document query parameter) = hallucinated/misspelled wire name -> ERROR;
    missing (a document query parameter, not in Java) = subset/still to be added -> INFO.
    page/limit are injected by the framework Pagination and take no part in the comparison.
    """
    method, path = FILTER_MODELS[name]
    label = f"QUERY {method.upper()} {path}"
    op = ops.get((method, normalize_path(path)))
    fields = record_fields(model_dir, name) or []
    if not op:
        return (name, label, sorted(fields), [f"映射端点未在文档中找到：{method.upper()} {path}"], [], [])
    yaml_query = {
        prm["name"]
        for prm in op.get("parameters", [])
        if prm.get("in") == "query" and prm["name"] not in ("page", "limit")
    }
    java_set = set(fields)
    extra = java_set - yaml_query
    # A filter is a partial subset of the endpoint (the rest of the parameters come from
    # @RequestParam/Pagination), so no missing INFO is reported; only a wire name of the filter's
    # own fields that the document lacks (hallucinated/misspelled) is an ERROR.
    errors = [f"文档 query 参数中不存在（幻觉/拼错 wire 名）：{sorted(extra)}"] if extra else []
    return (name, label, sorted(fields), errors, [], [])


def parse_models(spec, ops, model_dir):
    results = []
    for fn in sorted(os.listdir(model_dir)):
        if not fn.endswith(".java"):
            continue
        name = fn[:-5]
        if name in INTERNAL_MODELS:
            continue
        if name in FILTER_MODELS:
            results.append(parse_filter_model(spec, ops, model_dir, name))
            continue
        defname = name[5:] if name.startswith("Gitea") else name
        defname = DEF_ALIASES.get(name, defname)
        if defname not in spec.get("definitions", {}):
            results.append((name, defname, None, [], [], ["文档 #/definitions 下无对应 schema（内部类型/枚举，跳过字段校验）"]))
            continue
        fields = record_fields(model_dir, name)
        if fields is None:
            results.append((name, defname, None, [], [], ["映射到文档 schema 但不是 record（enum/class），跳过字段校验"]))
            continue
        java_snake = {camel_to_snake(f) for f in fields}
        yprops = set(schema_props(spec, spec["definitions"][defname]).keys())
        extra = java_snake - yprops
        missing = yprops - java_snake
        errors = [f"文档中不存在的字段（幻觉/拼错）：{sorted(extra)}"] if extra else []
        infos = [f"文档有但 Java 未提供的字段（子集）：共 {len(missing)} 个"] if missing else []
        results.append((name, defname, sorted(fields), errors, [], infos))
    return results


# --------------------------------------------------------------------------- #
# Report
# --------------------------------------------------------------------------- #
def main():
    spec = load_spec(YAML_PATH)
    ops = build_ops(spec)
    model_dir = os.path.join(CLIENT_DIR, "model")

    n_err = n_warn = n_info = 0
    print(f"# Gitea 客户端 ↔ 官方文档校验")
    print(f"# 文档: {YAML_PATH}")
    print(f"# 版本: {spec.get('info', {}).get('version')}  (swagger {spec.get('swagger')})")
    print(f"# 客户端: {CLIENT_DIR}\n")

    print("## API 端点")
    api_files = sorted(
        f for f in os.listdir(CLIENT_DIR)
        if f.endswith("Api.java") and f != "GiteaClient.java"
    )
    for af in api_files:
        for api_name, method_name, verb, norm, errors, warns, infos in parse_api(
            spec, ops, os.path.join(CLIENT_DIR, af), model_dir
        ):
            status = "ERROR" if errors else ("WARN" if warns else "OK")
            n_err += len(errors)
            n_warn += len(warns)
            n_info += len(infos)
            print(f"[{status}] {api_name}.{method_name}  {verb} {norm}")
            for e in errors:
                print(f"    ✗ {e}")
            for w in warns:
                print(f"    ! {w}")
            for i in infos:
                print(f"    · {i}")

    print("\n## Model")
    for name, defname, fields, errors, warns, infos in parse_models(spec, ops, model_dir):
        status = "ERROR" if errors else ("WARN" if warns else "OK")
        n_err += len(errors)
        n_warn += len(warns)
        n_info += len(infos)
        fld = f" 字段={fields}" if fields else ""
        print(f"[{status}] {name} -> #{defname}{fld}")
        for e in errors:
            print(f"    ✗ {e}")
        for w in warns:
            print(f"    ! {w}")
        for i in infos:
            print(f"    · {i}")

    print(f"\n## 汇总: {n_err} error(s), {n_warn} warning(s), {n_info} info(s)")
    sys.exit(1 if n_err else 0)


if __name__ == "__main__":
    main()
