/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import hljs from "highlight.js/lib/core";
import bashLang from "highlight.js/lib/languages/bash";
import iniLang from "highlight.js/lib/languages/ini";
import jsonLang from "highlight.js/lib/languages/json";
import yamlLang from "highlight.js/lib/languages/yaml";

hljs.registerLanguage("bash", bashLang);
// highlight.js ships TOML as the `ini` grammar; it registers `toml` as an alias.
hljs.registerLanguage("ini", iniLang);
hljs.registerLanguage("json", jsonLang);
hljs.registerLanguage("yaml", yamlLang);

/** Languages registered above; keeps `hljs.highlight` away from unknown-language errors. */
export type HighlightLanguage = "bash" | "ini" | "json" | "toml" | "yaml";

export default hljs;
