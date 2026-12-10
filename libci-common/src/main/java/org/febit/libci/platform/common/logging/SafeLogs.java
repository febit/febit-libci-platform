/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.logging;

import org.febit.lang.jackson.JacksonCodec;
import org.febit.lang.jackson.JacksonCodecImpl;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.ValueSerializerModifier;
import tools.jackson.databind.ser.std.StdSerializer;

import org.febit.libci.platform.common.security.SensitiveValue;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class SafeLogs {

    private static final JacksonCodec CODEC = JacksonCodecImpl.ofStandard(
            JsonMapper.builder(),
            builder -> builder.addModule(new SensitiveValueModule())
    );

    public static String json(@Nullable Object value) {
        return CODEC.stringify(value);
    }

    private static final class SensitiveValueModule extends SimpleModule {

        @Override
        public void setupModule(JacksonModule.SetupContext context) {
            super.setupModule(context);
            context.addSerializerModifier(new ValueSerializerModifier() {
                @Override
                public ValueSerializer<?> modifySerializer(
                        SerializationConfig config,
                        BeanDescription.Supplier beanDesc,
                        ValueSerializer<?> serializer
                ) {
                    return SensitiveValue.class.isAssignableFrom(beanDesc.getBeanClass())
                            ? SensitiveValueSerializer.INSTANCE
                            : serializer;
                }
            });
        }
    }

    private static final class SensitiveValueSerializer extends StdSerializer<SensitiveValue> {

        private static final SensitiveValueSerializer INSTANCE = new SensitiveValueSerializer();

        private SensitiveValueSerializer() {
            super(SensitiveValue.class);
        }

        @Override
        public void serialize(SensitiveValue value, JsonGenerator gen, SerializationContext context)
                throws JacksonException {
            gen.writeString("<redacted>");
        }
    }
}
