<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { MessageItem } from "@/stores/message";
import { useMessageStore } from "@/stores/message";
import type { NotifyItem } from "@/stores/notify";
import { useNotifyStore } from "@/stores/notify";
import { NButton, useDialog, useMessage, useNotification } from "naive-ui";
import { h, watch } from "vue";
import { NOTIFY_TITLE, registerFeedbackDialog } from "@/shared/composables/useFeedback";

registerFeedbackDialog(useDialog());
const notification = useNotification();
const messageApi = useMessage();

const notifyUi = useNotifyStore();
const messageUi = useMessageStore();

const shownNotifies = new Set<string>();
const shownMessages = new Set<string>();
/** Needed to close a toast as soon as its action navigates away, instead of leaving it on the next page. */
const notifyHandles = new Map<string, { destroy: () => void }>();

function renderNotify(item: NotifyItem) {
  if (shownNotifies.has(item.id)) {
    return;
  }
  shownNotifies.add(item.id);

  // No parallel timer: naive-ui owns `duration` (and pauses it on hover), and `onClose` performs the cleanup.
  const handle = notification.create({
    type: item.kind,
    title: NOTIFY_TITLE[item.kind],
    content: item.detail
      ? () =>
          h("div", null, [
            h("div", null, item.message),
            h(
              "div",
              {
                style: {
                  opacity: "0.65",
                  fontSize: "12px",
                  lineHeight: "18px",
                  marginTop: "4px",
                  overflowWrap: "anywhere",
                },
              },
              item.detail,
            ),
          ])
      : item.message,
    duration: item.ttl > 0 ? item.ttl : 0,
    keepAliveOnHover: true,
    action: item.action
      ? () =>
          h(
            NButton,
            {
              size: "small",
              type: "primary",
              onClick: () => {
                // A failing action must still close the toast, or the button stays as a dead end.
                try {
                  void Promise.resolve(item.action?.run()).catch(() => undefined);
                } finally {
                  cleanupNotify(item.id);
                }
              },
            },
            { default: () => item.action?.label },
          )
      : undefined,
    onClose: () => cleanupNotify(item.id),
  });

  notifyHandles.set(item.id, handle);
}

function cleanupNotify(id: string) {
  shownNotifies.delete(id);
  // destroy() re-enters through onClose; every step here is idempotent.
  notifyHandles.get(id)?.destroy();
  notifyHandles.delete(id);
  notifyUi.dismiss(id);
}

function renderMessage(item: MessageItem) {
  if (shownMessages.has(item.id)) {
    return;
  }
  shownMessages.add(item.id);

  messageApi.create(item.message, {
    type: item.kind,
    duration: item.ttl > 0 ? item.ttl : 0,
    keepAliveOnHover: true,
    onClose: () => cleanupMessage(item.id),
  });
}

function cleanupMessage(id: string) {
  shownMessages.delete(id);
  messageUi.dismiss(id);
}

watch(
  () => notifyUi.notifications.map(t => t.id),
  () => {
    for (const item of notifyUi.notifications) {
      renderNotify(item);
    }
  },
  { immediate: true },
);

watch(
  () => messageUi.messages.map(m => m.id),
  () => {
    for (const item of messageUi.messages) {
      renderMessage(item);
    }
  },
  { immediate: true },
);
</script>

<template>
  <span data-test="feedback-host" style="display: none" />
</template>
