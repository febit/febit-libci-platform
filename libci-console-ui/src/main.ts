/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { createPinia } from "pinia";
import piniaPersist from "pinia-plugin-persistedstate";
import { createApp } from "vue";
import { validateEnv } from "@/config/env";

import { vCan } from "@/directives/v-can";
import i18n, { applyLocale } from "@/i18n";

import { purgeExpiredDrafts } from "@/shared/composables/useLocalDraft";
import { installGlobalErrorHandlers } from "@/shared/utils/globalErrorHandler";
import { bootstrapSession } from "@/stores/bootstrapSession";
import { usePreferencesStore } from "@/stores/preferences";
import { setSessionAdoptedHook } from "@/stores/session";

import App from "./App.vue";
import router from "./router";

import "@/api/client";

import "./styles/tokens.css";
import "./styles/global.css";
import "./styles/animations.css";

validateEnv();
purgeExpiredDrafts();

const app = createApp(App);
const pinia = createPinia();
pinia.use(piniaPersist);
app.use(pinia);
app.use(router);

app.use(i18n);

app.directive("can", vCan);
// Render errors and stray window errors otherwise only reach the browser console, i.e. nowhere once a report hook is installed.
installGlobalErrorHandlers(app);
applyLocale(usePreferencesStore().locale);
// Adopting another tab's session changes the account: reload permissions/profile instead of keeping the previous snapshot.
setSessionAdoptedHook(() => void bootstrapSession());
app.mount("#app");
