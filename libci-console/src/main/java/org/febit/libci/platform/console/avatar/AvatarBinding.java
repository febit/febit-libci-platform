/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import java.util.function.Consumer;

public record AvatarBinding(AvatarDao dao, Consumer<Long> onApply) {

    public void afterApply(Long id) {
        onApply.accept(id);
    }
}
